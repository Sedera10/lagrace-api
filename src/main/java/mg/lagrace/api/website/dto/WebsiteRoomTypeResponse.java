package mg.lagrace.api.website.dto;

import mg.lagrace.api.catalog.room.RoomType;
import java.math.BigDecimal;
import java.util.List;

public record WebsiteRoomTypeResponse(Long id, String name, String description,
        Boolean airConditioned, Integer capacity, Long categoryId, String category,
        String coverPhotoUrl, String coverPhotoAlt, BigDecimal price, String priceUnit,
        List<EquipmentResponse> equipments) {
    public record EquipmentResponse(Long id, String name, String description, Integer quantity) {}

    public static WebsiteRoomTypeResponse from(RoomType type, String coverPhotoUrl,
            String coverPhotoAlt, BigDecimal price, String priceUnit) {
        return new WebsiteRoomTypeResponse(type.getIdType(), type.getName(), type.getDescription(),
                type.getIsAirConditioned(), type.getDefaultCapacity(),
                type.getCategory() == null ? null : type.getCategory().getIdCategory(),
                type.getCategory() == null ? null : type.getCategory().getName(),
                coverPhotoUrl, coverPhotoAlt, price, priceUnit,
                type.getEquipments().stream()
                        .map(link -> new EquipmentResponse(link.getEquipment().getIdEquipment(),
                                link.getEquipment().getName(), link.getEquipment().getDescription(),
                                link.getQuantity()))
                        .toList());
    }
}
