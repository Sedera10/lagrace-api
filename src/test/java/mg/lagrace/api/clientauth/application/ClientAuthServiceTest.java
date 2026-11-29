package mg.lagrace.api.clientauth.application;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import mg.lagrace.api.clientauth.persistence.ClientAuthChallengeRepository;
import mg.lagrace.api.clientauth.persistence.ClientWebSessionRepository;
import mg.lagrace.api.customer.persistence.CustomerRepository;
import mg.lagrace.api.mail.application.MailDispatcher;
import mg.lagrace.api.mail.application.MailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class ClientAuthServiceTest {
    @Mock private ClientAuthChallengeRepository challenges;
    @Mock private ClientWebSessionRepository sessions;
    @Mock private CustomerRepository customers;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private MailService mail;
    @Mock private MailDispatcher mailDispatcher;
    @Mock private JdbcTemplate jdbc;

    private ClientAuthService service;

    @BeforeEach
    void setUp() {
        service = new ClientAuthService(challenges, sessions, customers, passwordEncoder, mail,
                mailDispatcher, jdbc, Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC),
                Duration.ofMinutes(10), 5, Duration.ofSeconds(60), Duration.ofHours(1),
                5, 20, Duration.ofHours(24), "test-secret");
    }

    @Test
    void requestCodeRejectsEmailWithoutAnEligibleCustomerReservation() {
        when(customers.findClientAuthCandidates("new@example.com")).thenReturn(List.of());

        assertFalse(service.requestCode(" New@Example.com ", "127.0.0.1"));

        verify(challenges, never()).saveAndFlush(any());
        verify(mailDispatcher, never()).dispatchAfterCommit(any());
    }
}