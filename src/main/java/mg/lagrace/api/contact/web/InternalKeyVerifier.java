package mg.lagrace.api.contact.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Vérifie la clé partagée entre le serveur Next.js et l'API. Sans clé configurée, tout est refusé.
 * Les deux valeurs sont hachées avant MessageDigest.isEqual : comparaison en temps constant,
 * indépendante de la longueur de la valeur reçue.
 */
@Component
public class InternalKeyVerifier {
    public static final String HEADER = "X-Internal-Key";

    private final byte[] expectedDigest;

    public InternalKeyVerifier(@Value("${app.internal.contact-api-key:}") String configuredKey) {
        this.expectedDigest = configuredKey == null || configuredKey.isBlank() ? null : sha256(configuredKey.trim());
    }

    public void assertInternalKey(String providedKey) {
        if (!isValidInternalKey(providedKey)) throw new InternalKeyException();
    }

    public boolean isValidInternalKey(String providedKey) {
        if (expectedDigest == null || providedKey == null || providedKey.isBlank()) return false;
        return MessageDigest.isEqual(expectedDigest, sha256(providedKey.trim()));
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 indisponible.", exception);
        }
    }

    public static class InternalKeyException extends RuntimeException {
        public InternalKeyException() { super("Clé interne absente ou invalide."); }
    }
}
