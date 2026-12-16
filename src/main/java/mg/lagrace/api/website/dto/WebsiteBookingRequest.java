package mg.lagrace.api.website.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;

public record WebsiteBookingRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 255) @Email String email,
        @Size(max = 30) String phone,
        @Size(max = 255) String address,
        @Size(max = 2000) String notes,
        List<@Valid @NotNull RoomItem> rooms,
        List<@Valid @NotNull PoolItem> pools,
        List<@Valid @NotNull SpaceItem> spaces,
        List<@Valid @NotNull MeetingRoomItem> meetingRooms,
        List<@Valid @NotNull ExtraItem> extras) {

    public WebsiteBookingRequest {
        if (email != null) email = email.trim().toLowerCase(Locale.ROOT);
    }

    @JsonIgnore
    @AssertTrue(message = "Sélectionnez au moins une prestation.")
    public boolean hasAtLeastOneService() {
        return nonEmpty(rooms) || nonEmpty(pools) || nonEmpty(spaces) || nonEmpty(meetingRooms);
    }

    public record RoomItem(@NotNull Long roomId, @NotNull LocalDate checkIn,
            @NotNull LocalDate checkOut) { }

    public record PoolItem(@NotNull Long poolId, @NotNull Long serviceId,
            @NotNull OffsetDateTime startsAt, OffsetDateTime endsAt,
            @Min(1) Integer guestsCount, @NotEmpty List<@Valid @NotNull PoolRateItem> rates) { }

    public record PoolRateItem(@NotNull Long rateId, @NotNull @Min(1) Integer quantity) { }

    public record SpaceItem(@NotNull Long spaceId, Long eventTypeId, @NotNull LocalDate eventDate,
            @NotNull @Positive Integer guestsCount, @NotNull Boolean withCaterer,
            List<@Valid @NotNull BanquetItem> banquet) { }

    public record BanquetItem(@NotNull Long menuTypeId, @NotNull @Positive Integer persons) { }

    public record MeetingRoomItem(@NotNull Long roomId, @NotNull Long serviceId,
            @NotNull LocalDate date, @Positive Integer guestsCount) { }

    public record ExtraItem(Long additionalServiceId, Long menuItemId,
            @NotNull @Min(1) Integer quantity) {
        @JsonIgnore
        @AssertTrue(message = "Indiquez soit additionalServiceId, soit menuItemId.")
        public boolean hasSingleSource() {
            return (additionalServiceId != null) ^ (menuItemId != null);
        }
    }

    private static boolean nonEmpty(List<?> values) { return values != null && !values.isEmpty(); }
}
