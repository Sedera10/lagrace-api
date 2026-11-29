package mg.lagrace.api.contact.model;

/** Sujets proposés par le formulaire de contact du site (liste fixe, aussi contrôlée en base). */
public enum ContactSubject {
    RESERVATION("Réservation / Disponibilités"),
    ROOMS("Information sur les chambres"),
    EVENT("Événement / Devis salle"),
    POOL("Piscine"),
    RESTAURANT("Restaurant"),
    COMPLAINT("Réclamation"),
    OTHER("Autre");

    private final String label;

    ContactSubject(String label) { this.label = label; }

    public String label() { return label; }
}
