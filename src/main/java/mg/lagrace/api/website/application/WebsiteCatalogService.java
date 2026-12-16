package mg.lagrace.api.website.application;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import mg.lagrace.api.catalog.additionalservice.AdditionalService;
import mg.lagrace.api.catalog.additionalservice.application.ServiceConfigService;
import mg.lagrace.api.catalog.meetingroom.MeetingRoom;
import mg.lagrace.api.catalog.meetingroom.MeetingRoomService;
import mg.lagrace.api.catalog.meetingroom.application.MeetingRoomManagementService;
import mg.lagrace.api.catalog.meetingroom.dto.meeting.MeetingRoomRateResponse;
import mg.lagrace.api.catalog.pool.Pool;
import mg.lagrace.api.catalog.pool.application.PoolManagmentService;
import mg.lagrace.api.catalog.pool.dto.pool.PoolRateResponse;
import mg.lagrace.api.catalog.pool.dto.pool.PoolAvailabilityResponse;
import mg.lagrace.api.catalog.room.RoomType;
import mg.lagrace.api.catalog.room.persistence.RoomRateRepository.ApplicableNightRate;
import mg.lagrace.api.catalog.room.application.RoomService;
import mg.lagrace.api.catalog.room.application.RoomTypeService;
import mg.lagrace.api.catalog.room.dto.room.RoomDetailResponse;
import mg.lagrace.api.catalog.room.dto.room.equipment.RoomTypeEquipmentResponse;
import mg.lagrace.api.catalog.room.dto.room.rate.RoomRateResponse;
import mg.lagrace.api.catalog.room.persistence.RoomTypeRepository;
import mg.lagrace.api.catalog.space.Space;
import mg.lagrace.api.catalog.space.SpaceEvent;
import mg.lagrace.api.catalog.space.application.BanquetService;
import mg.lagrace.api.catalog.space.application.SpaceService;
import mg.lagrace.api.catalog.space.dto.banquet.BanquetRateResponse;
import mg.lagrace.api.catalog.space.dto.space.SpaceRateResponse;
import mg.lagrace.api.catalog.restaurant.application.MenuItemService;
import mg.lagrace.api.catalog.restaurant.MenuCategory;
import mg.lagrace.api.catalog.restaurant.dto.menu.MenuItemResponse;
import mg.lagrace.api.media.PhotoItemType;
import mg.lagrace.api.media.application.PhotoService;
import mg.lagrace.api.media.dto.photo.PhotoResponse;
import mg.lagrace.api.reference.HotelSettings;
import mg.lagrace.api.reference.ServiceScope;
import mg.lagrace.api.reference.system.application.HotelSettingsService;
import mg.lagrace.api.website.dto.WebsiteOptionsResponse;
import mg.lagrace.api.website.dto.WebsiteRoomTypeResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class WebsiteCatalogService {
    private final HotelSettingsService hotelSettings;
    private final RoomTypeRepository roomTypes;
    private final RoomTypeService roomTypeService;
    private final RoomService rooms;
    private final PoolManagmentService pools;
    private final SpaceService spaces;
    private final MeetingRoomManagementService meetingRooms;
    private final ServiceConfigService options;
    private final BanquetService banquets;
    private final MenuItemService menu;
    private final PhotoService photos;

    public WebsiteCatalogService(HotelSettingsService hotelSettings, RoomTypeRepository roomTypes,
            RoomTypeService roomTypeService, RoomService rooms, PoolManagmentService pools,
            SpaceService spaces, MeetingRoomManagementService meetingRooms,
            ServiceConfigService options, BanquetService banquets, MenuItemService menu,
            PhotoService photos) {
        this.hotelSettings = hotelSettings;
        this.roomTypes = roomTypes;
        this.roomTypeService = roomTypeService;
        this.rooms = rooms;
        this.pools = pools;
        this.spaces = spaces;
        this.meetingRooms = meetingRooms;
        this.options = options;
        this.banquets = banquets;
        this.menu = menu;
        this.photos = photos;
    }

    public HotelSettings hotelSettings() { return hotelSettings.get(); }
    public List<WebsiteRoomTypeResponse> roomTypes(LocalDate date) {
        List<RoomType> types = roomTypes.findAll();
        List<Long> typeIds = types.stream().map(RoomType::getIdType).toList();
        Map<Long, ApplicableNightRate> rates = roomTypeService.getApplicableNightRates(typeIds, date);
        Map<Long, PhotoResponse> covers = photos.listAll(PhotoItemType.ROOM_TYPE).stream()
                .filter(PhotoResponse::cover)
                .collect(Collectors.toMap(PhotoResponse::itemId, Function.identity(),
                        (first, ignored) -> first));

        return types.stream().map(type -> {
            PhotoResponse cover = covers.get(type.getIdType());
            ApplicableNightRate rate = rates.get(type.getIdType());
            return WebsiteRoomTypeResponse.from(type,
                    cover == null ? null : cover.url(), cover == null ? null : cover.altText(),
                    rate == null ? null : rate.getAmount(), rate == null ? null : rate.getUnitName());
        }).toList();
    }
    public List<RoomDetailResponse> rooms(LocalDate date) { return rooms.getRooms(date); }
    public List<Long> availableRooms(LocalDate from, LocalDate to) {
        return rooms.getAvailableRoomIds(from, to);
    }
    public List<RoomTypeEquipmentResponse> roomTypeEquipment(Long typeId) {
        return roomTypeService.getEquipmentsByType(typeId).stream()
                .map(RoomTypeEquipmentResponse::from).toList();
    }
    public List<RoomRateResponse> roomRates(Long typeId, LocalDate date) {
        return roomTypeService.listTarifs(typeId, date);
    }
    public List<PhotoResponse> roomTypePhotos(Long typeId) {
        return photos.listByItem(PhotoItemType.ROOM_TYPE, typeId);
    }
    public List<PhotoResponse> roomPhotos(Long roomId) {
        return photos.listByItem(PhotoItemType.ROOM, roomId);
    }
    public List<Pool> pools() { return pools.getPools(); }
    public List<mg.lagrace.api.catalog.pool.PoolService> poolServices() { return options.getPoolServices(); }
    public List<MenuCategory> menuCategories() { return options.getMenuCategories(); }
    public List<MenuItemResponse> menuItems(LocalDate date) {
        return menu.getMenuItemsWithPrices(date).stream()
                .filter(item -> Boolean.TRUE.equals(item.active()))
                .toList();
    }
    public List<PoolRateResponse> poolRates(Long poolId, Long serviceId, LocalDate date) {
        LocalDate effectiveDate = date != null ? date : LocalDate.now(ZoneId.of("Indian/Antananarivo"));
        return pools.applicableRates(poolId, serviceId, effectiveDate);
    }
    public boolean poolAvailable(Long poolId, OffsetDateTime from, OffsetDateTime to) {
        List<PoolAvailabilityResponse> conflicts = pools.availability(poolId, from, to, null);
        return conflicts.isEmpty();
    }
    public List<PhotoResponse> poolPhotos(Long poolId) {
        return photos.listByItem(PhotoItemType.POOL, poolId);
    }
    public List<Space> spaces() { return spaces.getSpaces(); }
    public List<SpaceEvent> spaceEvents() { return options.getSpaceEvents(); }
    public List<MeetingRoomService> meetingRoomServices() { return options.getMeetingRoomServices(); }
    public List<ServiceScope> serviceScopes() { return options.getScopes(); }
    public boolean spaceAvailable(Long spaceId, LocalDate date) { return spaces.isAvailable(spaceId, date); }
    public List<SpaceRateResponse> spaceRates(Long spaceId, LocalDate date) {
        LocalDate effectiveDate = date != null ? date : LocalDate.now(ZoneId.of("Indian/Antananarivo"));
        return spaces.currentRates(spaceId, effectiveDate);
    }
    public List<PhotoResponse> spacePhotos(Long spaceId) {
        return photos.listByItem(PhotoItemType.SPACE, spaceId);
    }
    public List<MeetingRoom> meetingRooms() { return meetingRooms.listRooms(); }
    public List<MeetingRoom> availableMeetingRooms(LocalDate date) {
        return meetingRooms.availableRooms(date, null);
    }
    public List<MeetingRoomRateResponse> meetingRoomRates(Long serviceId, LocalDate date) {
        if (serviceId == null) return meetingRooms.currentRates(date);
        if (date == null) return meetingRooms.listRates();
        return meetingRooms.currentRates(serviceId, date);
    }
    public List<PhotoResponse> allPhotos(PhotoItemType type) { return photos.listAll(type); }
    public List<PhotoResponse> galleryPhotos() {
        return List.of(PhotoItemType.ROOM, PhotoItemType.ROOM_TYPE, PhotoItemType.POOL, PhotoItemType.SPACE)
                .stream()
                .flatMap(type -> photos.listAll(type).stream())
                .toList();
    }
    public WebsiteOptionsResponse options(LocalDate date) {
        List<AdditionalService> activeAdditional = options.getAdditionalServices().stream()
                .filter(AdditionalService::isActive).toList();
        List<MenuItemResponse> items = menu.getMenuItemsWithPrices(date);
        return new WebsiteOptionsResponse(activeAdditional, options.getPoolServices(),
                options.getMeetingRoomServices(), options.getSpaceEvents(), banquets.getMenuTypes(),
                items);
    }
    public List<BanquetRateResponse> banquetRates(LocalDate date) {
        LocalDate effectiveDate = date != null ? date : LocalDate.now(ZoneId.of("Indian/Antananarivo"));
        return banquets.getCurrentRates(effectiveDate);
    }
}
