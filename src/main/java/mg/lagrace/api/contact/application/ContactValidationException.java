package mg.lagrace.api.contact.application;

import java.util.List;
import mg.lagrace.api.contact.dto.ContactFieldError;

/** Saisie du formulaire de contact refusée ; porte la liste complète des champs fautifs. */
public class ContactValidationException extends RuntimeException {
    private final transient List<ContactFieldError> errors;

    public ContactValidationException(List<ContactFieldError> errors) {
        super("Le message de contact est invalide.");
        this.errors = List.copyOf(errors);
    }

    public List<ContactFieldError> getErrors() { return errors; }
}
