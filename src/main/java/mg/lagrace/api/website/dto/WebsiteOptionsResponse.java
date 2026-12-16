package mg.lagrace.api.website.dto;

import java.util.List;
import mg.lagrace.api.catalog.additionalservice.AdditionalService;
import mg.lagrace.api.catalog.meetingroom.MeetingRoomService;
import mg.lagrace.api.catalog.pool.PoolService;
import mg.lagrace.api.catalog.restaurant.dto.menu.MenuItemResponse;
import mg.lagrace.api.catalog.space.BanquetMenuType;
import mg.lagrace.api.catalog.space.SpaceEvent;

public record WebsiteOptionsResponse(
        List<AdditionalService> additionalServices,
        List<PoolService> poolServices,
        List<MeetingRoomService> meetingRoomServices,
        List<SpaceEvent> spaceEvents,
        List<BanquetMenuType> banquetMenus,
        List<MenuItemResponse> restaurantMenu) { }
