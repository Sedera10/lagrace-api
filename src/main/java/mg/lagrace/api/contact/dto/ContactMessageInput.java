package mg.lagrace.api.contact.dto;

import mg.lagrace.api.contact.model.ContactSubject;

/** Message déjà validé et nettoyé, prêt à être enregistré. */
public record ContactMessageInput(String fullName, String email, String phone, ContactSubject subject,
        String message) { }
