package mg.lagrace.api.clientauth.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.PreparedStatement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import mg.lagrace.api.clientauth.dto.ClientSessionResponse;
import mg.lagrace.api.clientauth.model.ClientAuthChallenge;
import mg.lagrace.api.clientauth.model.ClientWebSession;
import mg.lagrace.api.clientauth.persistence.ClientAuthChallengeRepository;
import mg.lagrace.api.clientauth.persistence.ClientWebSessionRepository;
import mg.lagrace.api.customer.Customer;
import mg.lagrace.api.customer.persistence.CustomerRepository;
import mg.lagrace.api.mail.application.MailDispatcher;
import mg.lagrace.api.mail.application.MailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientAuthService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final System.Logger LOGGER = System.getLogger(ClientAuthService.class.getName());

    public enum VerifyStatus { AUTHENTICATED, INVALID_CODE, CONTACT_RECEPTION }

    public record Verification(VerifyStatus status, String rawSessionToken,
            Instant expiresAt, ClientSessionResponse client) { }

    private final ClientAuthChallengeRepository challenges;
    private final ClientWebSessionRepository sessions;
    private final CustomerRepository customers;
    private final PasswordEncoder passwordEncoder;
    private final MailService mail;
    private final MailDispatcher mailDispatcher;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Duration challengeExpiration;
    private final Duration resendDelay;
    private final Duration rateWindow;
    private final Duration sessionLifetime;
    private final int maxAttempts;
    private final int emailLimit;
    private final int ipLimit;
    private final String ipHmacSecret;

    public ClientAuthService(ClientAuthChallengeRepository challenges,
            ClientWebSessionRepository sessions, CustomerRepository customers,
            PasswordEncoder passwordEncoder, MailService mail, MailDispatcher mailDispatcher,
            JdbcTemplate jdbc, Clock clock,
            @Value("${app.client-auth.challenge-expiration:PT10M}") Duration challengeExpiration,
            @Value("${app.client-auth.max-attempts:5}") int maxAttempts,
            @Value("${app.client-auth.resend-delay:PT60S}") Duration resendDelay,
            @Value("${app.client-auth.rate-window:PT1H}") Duration rateWindow,
            @Value("${app.client-auth.email-limit:5}") int emailLimit,
            @Value("${app.client-auth.ip-limit:20}") int ipLimit,
            @Value("${app.client-auth.session-lifetime:PT24H}") Duration sessionLifetime,
            @Value("${app.client-auth.ip-hmac-secret:${jwt.secret}}") String ipHmacSecret) {
        this.challenges = challenges;
        this.sessions = sessions;
        this.customers = customers;
        this.passwordEncoder = passwordEncoder;
        this.mail = mail;
        this.mailDispatcher = mailDispatcher;
        this.jdbc = jdbc;
        this.clock = clock;
        this.challengeExpiration = challengeExpiration;
        this.maxAttempts = maxAttempts;
        this.resendDelay = resendDelay;
        this.rateWindow = rateWindow;
        this.emailLimit = emailLimit;
        this.ipLimit = ipLimit;
        this.sessionLifetime = sessionLifetime;
        this.ipHmacSecret = ipHmacSecret;
    }

    @Transactional
    public boolean requestCode(String submittedEmail, String remoteAddress) {
        String email = normalizeEmail(submittedEmail);
        String ipHash = hmac(remoteAddress == null || remoteAddress.isBlank() ? "unknown" : remoteAddress.trim());
        Instant now = clock.instant();
        lockRequestLimits(email, ipHash);

        if (challenges.countByEmailNormalizedAndCreatedAtAfter(email, now.minus(rateWindow)) >= emailLimit
                || challenges.countByIpHashAndCreatedAtAfter(ipHash, now.minus(rateWindow)) >= ipLimit) return true;

            List<Customer> candidates = customers.findClientAuthCandidates(email);
            if (candidates.isEmpty()) return false;

        Optional<ClientAuthChallenge> latest = challenges
                .findFirstByEmailNormalizedOrderByCreatedAtDesc(email);
            if (latest.isPresent() && latest.get().getCreatedAt().plus(resendDelay).isAfter(now)) return true;

        String code = newCode();
        challenges.invalidateActive(email, now);

        ClientAuthChallenge challenge = new ClientAuthChallenge();
        challenge.setEmailNormalized(email);
        challenge.setCodeHash(passwordEncoder.encode(code));
        challenge.setIpHash(ipHash);
        challenge.setAttempts(0);
        challenge.setExpiresAt(now.plus(challengeExpiration));
        challenge = challenges.saveAndFlush(challenge);

        // Envoi en arrière-plan après commit : la réponse HTTP n'attend pas le serveur SMTP
        // et les verrous de la base sont relâchés immédiatement.
        Long challengeId = challenge.getId();
        mailDispatcher.dispatchAfterCommit(() -> deliverLoginCode(email, code, challengeId));
        return true;
    }

    private void deliverLoginCode(String email, String code, Long challengeId) {
        try {
            mail.sendClientLoginCode(email, code, challengeExpiration);
        } catch (MailException | IllegalStateException exception) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Client login code delivery failed (cause={0}).", failureCause(exception));
            try {
                challenges.findById(challengeId).ifPresent(failed -> {
                    if (failed.getConsumedAt() == null && failed.getInvalidatedAt() == null) {
                        failed.setInvalidatedAt(clock.instant());
                        challenges.saveAndFlush(failed);
                    }
                });
            } catch (RuntimeException persistenceFailure) {
                LOGGER.log(System.Logger.Level.WARNING, "Could not invalidate undelivered challenge {0}.",
                        challengeId);
            }
        }
    }

    @Transactional
    public Verification verifyCode(String submittedEmail, String code) {
        String email = normalizeEmail(submittedEmail);
        lockEmail(email);
        Instant now = clock.instant();
        List<ClientAuthChallenge> latest = challenges.findActiveForUpdate(email, PageRequest.of(0, 1));
        if (latest.isEmpty()) return invalid();

        ClientAuthChallenge challenge = latest.get(0);
        if (!challenge.getExpiresAt().isAfter(now) || challenge.getAttempts() >= maxAttempts) {
            challenge.setInvalidatedAt(now);
            challenges.saveAndFlush(challenge);
            return invalid();
        }

        if (!passwordEncoder.matches(code, challenge.getCodeHash())) {
            challenge.setAttempts(challenge.getAttempts() + 1);
            if (challenge.getAttempts() >= maxAttempts) challenge.setInvalidatedAt(now);
            challenges.saveAndFlush(challenge);
            return invalid();
        }

        challenge.setConsumedAt(now);
        challenges.saveAndFlush(challenge);

        List<Customer> candidates = customers.findClientAuthCandidates(email);
        if (candidates.size() != 1) {
            return new Verification(VerifyStatus.CONTACT_RECEPTION, null, null, null);
        }

        Customer customer = candidates.get(0);
        String rawToken = newSessionToken();
        Instant expiresAt = now.plus(sessionLifetime);
        ClientWebSession session = new ClientWebSession();
        session.setTokenHash(sha256(rawToken));
        session.setCustomer(customer);
        session.setExpiresAt(expiresAt);
        sessions.saveAndFlush(session);

        return new Verification(VerifyStatus.AUTHENTICATED, rawToken, expiresAt,
                toResponse(customer));
    }

    @Transactional(readOnly = true)
    public Optional<ClientSessionResponse> currentSession(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return Optional.empty();
        return sessions.findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(sha256(rawToken), clock.instant())
                .map(ClientWebSession::getCustomer)
                .filter(this::admissible)
                .map(ClientAuthService::toResponse);
    }

    @Transactional(readOnly = true)
    public Optional<Long> resolveCustomerId(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return Optional.empty();
        return sessions.findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(sha256(rawToken), clock.instant())
                .map(ClientWebSession::getCustomer)
                .filter(this::admissible)
                .map(Customer::getIdCustomer);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return;
        sessions.revoke(sha256(rawToken), clock.instant());
    }

    public Duration sessionLifetime() { return sessionLifetime; }

    @Scheduled(cron = "0 17 * * * *")
    @Transactional
    public void purgeExpiredAuthState() {
        Instant retentionCutoff = clock.instant().minus(rateWindow).minus(challengeExpiration);
        challenges.deleteByCreatedAtBefore(retentionCutoff);
        sessions.deleteByExpiresAtBefore(clock.instant());
    }

    private void lockRequestLimits(String email, String ipHash) {
        List<Long> lockIds = jdbc.query(
                "SELECT hashtextextended(?, 0) UNION SELECT hashtextextended(?, 0)",
                (result, row) -> result.getLong(1), "client-auth-email:" + email, "client-auth-ip:" + ipHash)
                .stream().sorted().toList();
        for (Long lockId : lockIds) {
            jdbc.execute((ConnectionCallback<Void>) connection -> {
                try (PreparedStatement statement = connection.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
                    statement.setLong(1, lockId);
                    statement.execute();
                }
                return null;
            });
        }
    }

    private void lockEmail(String email) {
        Long lockId = jdbc.queryForObject("SELECT hashtextextended(?, 0)", Long.class, "client-auth-email:" + email);
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
                statement.setLong(1, lockId);
                statement.execute();
            }
            return null;
        });
    }

    private String hmac(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(ipHmacSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Impossible de protéger l'adresse IP.", exception);
        }
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 indisponible.", exception);
        }
    }

    private static String newCode() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    private static String newSessionToken() {
        byte[] token = new byte[32];
        RANDOM.nextBytes(token);
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(token);
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private boolean admissible(Customer customer) {
        return Boolean.TRUE.equals(customer.getActive()) && customer.getMergedInto() == null;
    }

    private static ClientSessionResponse toResponse(Customer customer) {
        return new ClientSessionResponse(customer.getIdCustomer(), customer.getFirstName(),
                customer.getLastName(), customer.getEmail());
    }

    private static Verification invalid() {
        return new Verification(VerifyStatus.INVALID_CODE, null, null, null);
    }

    private static String failureCause(Throwable exception) {
        Throwable root = exception;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        String message = root.getMessage();
        if (message == null || message.isBlank()) return root.getClass().getSimpleName();
        String oneLine = message.replaceAll("\\s+", " ").trim();
        return root.getClass().getSimpleName() + ": " + (oneLine.length() > 200 ? oneLine.substring(0, 200) : oneLine);
    }
}
