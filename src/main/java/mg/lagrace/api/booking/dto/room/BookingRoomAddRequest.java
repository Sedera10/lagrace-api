package mg.lagrace.api.booking.dto.room;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Ajout d'une chambre à un dossier existant (ex. dossier salle de réunion ou espace). */
public record BookingRoomAddRequest(
        @NotNull Long roomId,
        @NotNull LocalDate checkIn,
        @NotNull LocalDate checkOut,
        Integer version,
        BigDecimal expectedNewTotal) {}
