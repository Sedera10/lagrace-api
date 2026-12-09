package mg.lagrace.api.notification.dto;

/** Compteurs affichés en badge dans l'admin (en-tête et barre latérale). */
public record AdminCountersResponse(long unreadNotifications, long pendingBookings) { }
