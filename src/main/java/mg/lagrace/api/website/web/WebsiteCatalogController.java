package mg.lagrace.api.website.web;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import jakarta.validation.Valid;
import mg.lagrace.api.booking.application.WebsiteBookingService;
import mg.lagrace.api.catalog.meetingroom.MeetingRoom;
import mg.lagrace.api.catalog.meetingroom.MeetingRoomService;
import mg.lagrace.api.catalog.meetingroom.dto.meeting.MeetingRoomRateResponse;
import mg.lagrace.api.catalog.pool.Pool;
import mg.lagrace.api.catalog.pool.PoolService;
import mg.lagrace.api.catalog.pool.dto.pool.PoolRateResponse;
import mg.lagrace.api.catalog.restaurant.MenuCategory;
import mg.lagrace.api.catalog.restaurant.dto.menu.MenuItemResponse;
import mg.lagrace.api.catalog.room.dto.room.RoomDetailResponse;
import mg.lagrace.api.catalog.room.dto.room.equipment.RoomTypeEquipmentResponse;
import mg.lagrace.api.catalog.room.dto.room.rate.RoomRateResponse;
import mg.lagrace.api.catalog.space.Space;
import mg.lagrace.api.catalog.space.SpaceEvent;
import mg.lagrace.api.catalog.space.dto.banquet.BanquetRateResponse;
import mg.lagrace.api.catalog.space.dto.space.SpaceRateResponse;
import mg.lagrace.api.media.PhotoItemType;
import mg.lagrace.api.media.dto.photo.PhotoResponse;
import mg.lagrace.api.reference.HotelSettings;
import mg.lagrace.api.reference.ServiceScope;
import mg.lagrace.api.shared.api.ApiResponse;
import mg.lagrace.api.website.application.WebsiteCatalogService;
import mg.lagrace.api.website.dto.WebsiteBookingRequest;
import mg.lagrace.api.website.dto.WebsiteBookingResponse;
import mg.lagrace.api.website.dto.WebsiteOptionsResponse;
import mg.lagrace.api.website.dto.WebsiteRoomTypeResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/public")
public class WebsiteCatalogController {
    private final WebsiteCatalogService website;
    private final WebsiteBookingService bookings;

    public WebsiteCatalogController(WebsiteCatalogService website, WebsiteBookingService bookings) {
        this.website = website;
        this.bookings = bookings;
    }

    @GetMapping("/hotel-settings")
    public ResponseEntity<ApiResponse<HotelSettings>> hotelSettings() {
        return ResponseEntity.ok(ApiResponse.success(website.hotelSettings()));
    }

    @GetMapping("/room-types")
    public ResponseEntity<ApiResponse<List<WebsiteRoomTypeResponse>>> roomTypes(
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.roomTypes(date)));
    }

    @GetMapping("/rooms")
    public ResponseEntity<ApiResponse<List<RoomDetailResponse>>> rooms(
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.rooms(date)));
    }

    @GetMapping("/rooms/availability")
    public ResponseEntity<ApiResponse<List<Long>>> roomAvailability(
            @RequestParam LocalDate checkIn, @RequestParam LocalDate checkOut) {
        return ResponseEntity.ok(ApiResponse.success(website.availableRooms(checkIn, checkOut)));
    }

    @GetMapping("/room-types/{typeId}/equipments")
    public ResponseEntity<ApiResponse<List<RoomTypeEquipmentResponse>>> roomTypeEquipment(
            @PathVariable Long typeId) {
        return ResponseEntity.ok(ApiResponse.success(website.roomTypeEquipment(typeId)));
    }

    @GetMapping("/room-types/{typeId}/rates")
    public ResponseEntity<ApiResponse<List<RoomRateResponse>>> roomRates(
            @PathVariable Long typeId, @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.roomRates(typeId, date)));
    }

    @GetMapping("/room-types/{typeId}/photos")
    public ResponseEntity<ApiResponse<List<PhotoResponse>>> roomTypePhotos(@PathVariable Long typeId) {
        return ResponseEntity.ok(ApiResponse.success(website.roomTypePhotos(typeId)));
    }

    @GetMapping("/rooms/{roomId}/photos")
    public ResponseEntity<ApiResponse<List<PhotoResponse>>> roomPhotos(@PathVariable Long roomId) {
        return ResponseEntity.ok(ApiResponse.success(website.roomPhotos(roomId)));
    }

    @GetMapping("/pools")
    public ResponseEntity<ApiResponse<List<Pool>>> pools() {
        return ResponseEntity.ok(ApiResponse.success(website.pools()));
    }

    @GetMapping("/pool-services")
    public ResponseEntity<ApiResponse<List<PoolService>>> poolServices() {
        return ResponseEntity.ok(ApiResponse.success(website.poolServices()));
    }

    @GetMapping("/menu-categories")
    public ResponseEntity<ApiResponse<List<MenuCategory>>> menuCategories() {
        return ResponseEntity.ok(ApiResponse.success(website.menuCategories()));
    }

    @GetMapping("/menu-items")
    public ResponseEntity<ApiResponse<List<MenuItemResponse>>> menuItems(
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.menuItems(date)));
    }

    @GetMapping("/pools/{poolId}/rates")
    public ResponseEntity<ApiResponse<List<PoolRateResponse>>> poolRates(
            @PathVariable Long poolId, @RequestParam(required = false) Long serviceId,
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.poolRates(poolId, serviceId, date)));
    }

    @GetMapping("/pools/{poolId}/availability")
    public ResponseEntity<ApiResponse<Boolean>> poolAvailability(@PathVariable Long poolId,
            @RequestParam OffsetDateTime from, @RequestParam OffsetDateTime to) {
        return ResponseEntity.ok(ApiResponse.success(website.poolAvailable(poolId, from, to)));
    }

    @GetMapping("/pools/{poolId}/photos")
    public ResponseEntity<ApiResponse<List<PhotoResponse>>> poolPhotos(@PathVariable Long poolId) {
        return ResponseEntity.ok(ApiResponse.success(website.poolPhotos(poolId)));
    }

    @GetMapping("/spaces")
    public ResponseEntity<ApiResponse<List<Space>>> spaces() {
        return ResponseEntity.ok(ApiResponse.success(website.spaces()));
    }

    @GetMapping("/space-events")
    public ResponseEntity<ApiResponse<List<SpaceEvent>>> spaceEvents() {
        return ResponseEntity.ok(ApiResponse.success(website.spaceEvents()));
    }

    @GetMapping("/meeting-room-services")
    public ResponseEntity<ApiResponse<List<MeetingRoomService>>> meetingRoomServices() {
        return ResponseEntity.ok(ApiResponse.success(website.meetingRoomServices()));
    }

    @GetMapping("/service-scopes")
    public ResponseEntity<ApiResponse<List<ServiceScope>>> serviceScopes() {
        return ResponseEntity.ok(ApiResponse.success(website.serviceScopes()));
    }

    @GetMapping("/spaces/{spaceId}/availability")
    public ResponseEntity<ApiResponse<Boolean>> spaceAvailability(@PathVariable Long spaceId,
            @RequestParam LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.spaceAvailable(spaceId, date)));
    }

    @GetMapping("/spaces/{spaceId}/rates")
    public ResponseEntity<ApiResponse<List<SpaceRateResponse>>> spaceRates(@PathVariable Long spaceId,
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.spaceRates(spaceId, date)));
    }

    @GetMapping("/spaces/{spaceId}/photos")
    public ResponseEntity<ApiResponse<List<PhotoResponse>>> spacePhotos(@PathVariable Long spaceId) {
        return ResponseEntity.ok(ApiResponse.success(website.spacePhotos(spaceId)));
    }

    @GetMapping("/meeting-rooms")
    public ResponseEntity<ApiResponse<List<MeetingRoom>>> meetingRooms() {
        return ResponseEntity.ok(ApiResponse.success(website.meetingRooms()));
    }

    @GetMapping("/meeting-rooms/availability")
    public ResponseEntity<ApiResponse<List<MeetingRoom>>> meetingRoomAvailability(
            @RequestParam LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.availableMeetingRooms(date)));
    }

    @GetMapping("/meeting-rooms/rates")
    public ResponseEntity<ApiResponse<List<MeetingRoomRateResponse>>> meetingRoomRates(
            @RequestParam(required = false) Long serviceId,
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.meetingRoomRates(serviceId, date)));
    }

    @GetMapping("/reservation/options")
    public ResponseEntity<ApiResponse<WebsiteOptionsResponse>> reservationOptions(
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.options(date)));
    }

    @GetMapping("/reservation/banquet-rates")
    public ResponseEntity<ApiResponse<List<BanquetRateResponse>>> banquetRates(
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(website.banquetRates(date)));
    }

    @GetMapping("/photos")
    public ResponseEntity<ApiResponse<List<PhotoResponse>>> photos(
            @RequestParam(required = false) PhotoItemType type) {
        return ResponseEntity.ok(ApiResponse.success(website.allPhotos(type)));
    }

    @GetMapping("/gallery-photos")
    public ResponseEntity<ApiResponse<List<PhotoResponse>>> galleryPhotos() {
        return ResponseEntity.ok(ApiResponse.success(website.galleryPhotos()));
    }

    @PostMapping("/bookings")
    public ResponseEntity<ApiResponse<WebsiteBookingResponse>> createBooking(
            @Valid @RequestBody WebsiteBookingRequest request) {
        return ResponseEntity.status(201).body(ApiResponse.success(bookings.create(request),
                "Votre demande de réservation a été enregistrée en attente de confirmation."));
    }
}
