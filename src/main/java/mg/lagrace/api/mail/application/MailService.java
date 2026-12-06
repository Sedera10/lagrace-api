package mg.lagrace.api.mail.application;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Year;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
public class MailService {
    private static final Pattern SIX_DIGITS = Pattern.compile("\\d{6}");
    private static final String LOGO_CID = "lagraceLogo";
    // Logo et template chargés une seule fois en mémoire.
    private static final ByteArrayResource LOGO = new ByteArrayResource(loadBytes("mail/logo.png"));
    private static final String CODE_TEMPLATE = new String(loadBytes("mail/code-email.html"), StandardCharsets.UTF_8);

    private final ObjectProvider<JavaMailSender> mailSenders;
    private final String senderAddress;
    private final String senderName;
    private final String activationSubject;
    private final String clientAuthSubject;
    private final String logoUrl;

    public MailService(ObjectProvider<JavaMailSender> mailSenders,
            @Value("${app.mail.from}") String senderAddress,
            @Value("${app.mail.from-name}") String senderName,
            @Value("${app.mail.activation-subject}") String activationSubject,
            @Value("${app.mail.client-auth-subject}") String clientAuthSubject,
            @Value("${app.mail.logo-url:}") String logoUrl) {
        this.mailSenders = mailSenders;
        this.senderAddress = senderAddress;
        this.senderName = fixEncoding(senderName).trim();
        this.activationSubject = fixEncoding(activationSubject);
        this.clientAuthSubject = fixEncoding(clientAuthSubject);
        this.logoUrl = logoUrl == null ? "" : logoUrl.trim();
    }

    /**
     * Spring Boot lit application.properties (et .env) en ISO-8859-1 : un fichier enregistré en UTF-8
     * transforme « Grâce » en « GrÃ¢ce ». Si la valeur est en réalité de l'UTF-8 mal décodé, on la
     * redécode ; sinon (ASCII, ou accents écrits en \\uXXXX) elle est renvoyée telle quelle.
     */
    static String fixEncoding(String value) {
        if (value == null || value.chars().allMatch(c -> c < 0x80)) return value;
        if (value.chars().anyMatch(c -> c > 0xFF)) return value;
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(value.getBytes(StandardCharsets.ISO_8859_1)))
                    .toString();
        } catch (CharacterCodingException notMisdecoded) {
            return value;
        }
    }

    /** Envoi d'un message texte brut. */
    public void send(String recipient, String subject, String content) {
        validate(recipient, subject, content);
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(senderAddress);
        message.setTo(recipient.trim());
        message.setSubject(subject.trim());
        message.setText(content);
        sender().send(message);
    }

    /** Alerte interne : un visiteur a écrit via le formulaire de contact. « Répondre » écrit au visiteur. */
    public void sendContactNotification(String recipient, String subject, String content, String replyTo) {
        validate(recipient, subject, content);
        JavaMailSender sender = sender();
        MimeMessage message = sender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(senderAddress, senderName);
            helper.setTo(recipient.trim());
            if (replyTo != null && !replyTo.isBlank()) helper.setReplyTo(replyTo.trim());
            helper.setSubject(subject.trim());
            helper.setText(content, false);
        } catch (MessagingException | IOException exception) {
            throw new MailPreparationException("Impossible de préparer l'e-mail.", exception);
        }
        sender.send(message);
    }

    public void sendActivationCode(String recipient, String code) {
        requireSixDigits(code, "Le code d'activation doit contenir exactement six chiffres.");
        String intro = "Bienvenue ! Pour finaliser l'activation de votre compte La Grâce, "
                + "saisissez le code ci-dessous sur la page d'activation.";
        String validity = "Ce code est personnel et ne peut être utilisé qu'une seule fois.";
        sendCodeEmail(recipient, activationSubject, "Activez votre compte", intro, code, validity);
    }

    public void sendClientLoginCode(String recipient, String code, Duration validity) {
        requireSixDigits(code, "Le code de connexion doit contenir exactement six chiffres.");
        long minutes = Math.max(1, validity.toMinutes());
        String intro = "Vous avez demandé à vous connecter à votre espace client de l'Hôtel & Espace La Grâce. "
                + "Saisissez le code ci-dessous sur la page de vérification pour continuer.";
        String validityText = "Ce code est valable <strong>" + minutes + " minute" + (minutes > 1 ? "s" : "")
                + "</strong> et ne peut être utilisé qu'une seule fois.";
        sendCodeEmail(recipient, clientAuthSubject, "Votre code de connexion", intro, code, validityText);
    }

    private void sendCodeEmail(String recipient, String subject, String title, String intro, String code,
            String validityHtml) {
        validate(recipient, subject, code);
        // Logo distant si une URL publique est configurée : aucune pièce jointe, donc pas de badge « inline »
        // dans Gmail. Sinon (développement local), le logo est incorporé au message (cid:).
        boolean remoteLogo = !logoUrl.isEmpty();
        String html = render(Map.of(
                "LOGO_SRC", HtmlUtils.htmlEscape(remoteLogo ? logoUrl : "cid:" + LOGO_CID),
                "TITLE", HtmlUtils.htmlEscape(title),
                "PREHEADER", HtmlUtils.htmlEscape("Votre code : " + code),
                "INTRO", HtmlUtils.htmlEscape(intro),
                "CODE", code,
                "VALIDITY", validityHtml,
                "YEAR", Year.now().toString()));
        String text = title + "\n\nBonjour,\n\n" + intro + "\n\nVotre code : " + code + "\n\n"
                + validityHtml.replaceAll("<[^>]+>", "")
                + "\n\nSi vous n'êtes pas à l'origine de cette demande, ignorez ce message."
                + "\n\nL'équipe de l'Hôtel & Espace La Grâce";

        JavaMailSender sender = sender();
        MimeMessage message = sender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(senderAddress, senderName);
            helper.setTo(recipient.trim());
            helper.setSubject(subject.trim());
            helper.setText(text, html);
            if (!remoteLogo) helper.addInline(LOGO_CID, LOGO, "image/png");
        } catch (MessagingException | IOException exception) {
            throw new MailPreparationException("Impossible de préparer l'e-mail.", exception);
        }
        sender.send(message);
    }

    private static String render(Map<String, String> values) {
        String html = CODE_TEMPLATE;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            html = html.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return html;
    }

    private JavaMailSender sender() {
        JavaMailSender sender = mailSenders.getIfAvailable();
        if (sender == null) throw new IllegalStateException("La configuration SMTP n'est pas disponible.");
        return sender;
    }

    private static void validate(String recipient, String subject, String content) {
        if (recipient == null || recipient.isBlank()) throw new IllegalArgumentException("Le destinataire est obligatoire.");
        if (subject == null || subject.isBlank()) throw new IllegalArgumentException("Le sujet du message est obligatoire.");
        if (content == null || content.isBlank()) throw new IllegalArgumentException("Le contenu du message est obligatoire.");
    }

    private static void requireSixDigits(String code, String message) {
        if (code == null || !SIX_DIGITS.matcher(code).matches()) throw new IllegalArgumentException(message);
    }

    private static byte[] loadBytes(String path) {
        try {
            return new ClassPathResource(path).getContentAsByteArray();
        } catch (IOException exception) {
            throw new UncheckedIOException("Ressource e-mail introuvable : " + path, exception);
        }
    }
}
