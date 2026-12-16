package mg.lagrace.api.contact.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import mg.lagrace.api.contact.dto.ContactFieldError;
import mg.lagrace.api.contact.dto.ContactMessageInput;
import mg.lagrace.api.contact.model.ContactSubject;
import org.springframework.stereotype.Component;

/**
 * Validation stricte du corps JSON reçu de Next.js : champs connus uniquement, chaînes uniquement,
 * longueurs maximales, format d'e-mail et sujet issu de la liste fixe.
 */
@Component
public class ContactInputValidator {
    public static final int FULL_NAME_MAX = 120;
    public static final int EMAIL_MAX = 255;
    public static final int PHONE_MAX = 30;
    public static final int MESSAGE_MIN = 10;
    public static final int MESSAGE_MAX = 5000;

    private static final Set<String> ALLOWED_FIELDS = Set.of("fullName", "email", "phone", "subject", "message");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9 ().-]{6,30}$");

    public ContactMessageInput validateContactInput(Map<String, Object> body) {
        if (body == null) throw new ContactValidationException(List.of(new ContactFieldError("body", "Corps de requête manquant.")));
        List<ContactFieldError> errors = new ArrayList<>();
        rejectUnknownFields(body, errors);
        String fullName = requiredText(body, "fullName", FULL_NAME_MAX, errors);
        String email = requiredText(body, "email", EMAIL_MAX, errors);
        String phone = optionalText(body, "phone", PHONE_MAX, errors);
        String subject = requiredText(body, "subject", 20, errors);
        String message = requiredText(body, "message", MESSAGE_MAX, errors);
        checkFormats(email, phone, message, errors);
        ContactSubject parsedSubject = parseSubject(subject, errors);
        if (!errors.isEmpty()) throw new ContactValidationException(errors);
        return new ContactMessageInput(fullName, email.toLowerCase(java.util.Locale.ROOT), phone, parsedSubject, message);
    }

    private static void rejectUnknownFields(Map<String, Object> body, List<ContactFieldError> errors) {
        body.keySet().stream()
                .filter(field -> !ALLOWED_FIELDS.contains(field))
                .forEach(field -> errors.add(new ContactFieldError(field, "Champ non autorisé.")));
    }

    private static String requiredText(Map<String, Object> body, String field, int max, List<ContactFieldError> errors) {
        String value = optionalText(body, field, max, errors);
        if (value == null && errors.stream().noneMatch(error -> error.field().equals(field))) {
            errors.add(new ContactFieldError(field, "Ce champ est obligatoire."));
        }
        return value;
    }

    private static String optionalText(Map<String, Object> body, String field, int max, List<ContactFieldError> errors) {
        Object raw = body.get(field);
        if (raw == null) return null;
        if (!(raw instanceof String text)) {
            errors.add(new ContactFieldError(field, "Ce champ doit être un texte."));
            return null;
        }
        String cleaned = field.equals("message") ? text.strip() : text.strip().replaceAll("\\s+", " ");
        if (cleaned.length() > max) errors.add(new ContactFieldError(field, "Maximum " + max + " caractères."));
        return cleaned.isEmpty() ? null : cleaned;
    }

    private static void checkFormats(String email, String phone, String message, List<ContactFieldError> errors) {
        if (email != null && !EMAIL.matcher(email).matches()) errors.add(new ContactFieldError("email", "Adresse e-mail invalide."));
        if (phone != null && !PHONE.matcher(phone).matches()) errors.add(new ContactFieldError("phone", "Numéro de téléphone invalide."));
        if (message != null && message.length() < MESSAGE_MIN) {
            errors.add(new ContactFieldError("message", "Minimum " + MESSAGE_MIN + " caractères."));
        }
    }

    private static ContactSubject parseSubject(String subject, List<ContactFieldError> errors) {
        if (subject == null) return null;
        try {
            return ContactSubject.valueOf(subject);
        } catch (IllegalArgumentException unknownSubject) {
            errors.add(new ContactFieldError("subject", "Sujet inconnu."));
            return null;
        }
    }
}
