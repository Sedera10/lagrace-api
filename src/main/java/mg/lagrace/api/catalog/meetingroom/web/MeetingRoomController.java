package mg.lagrace.api.catalog.meetingroom.web;

import java.io.IOException;
import java.util.List;
import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import mg.lagrace.api.catalog.meetingroom.MeetingRoom;
import mg.lagrace.api.media.PhotoItemType;
import mg.lagrace.api.media.application.PhotoService;
import mg.lagrace.api.media.dto.photo.PhotoResponse;
import mg.lagrace.api.media.dto.photo.UpdatePhotoRequest;
import mg.lagrace.api.shared.api.ApiResponse;
import mg.lagrace.api.catalog.meetingroom.dto.meeting.MeetingRoomRateRequest;
import mg.lagrace.api.catalog.meetingroom.dto.meeting.MeetingRoomRateResponse;
import mg.lagrace.api.catalog.meetingroom.dto.meeting.MeetingRoomRequest;
import mg.lagrace.api.catalog.meetingroom.application.MeetingRoomManagementService;

@RestController
@RequestMapping("/meeting-rooms")
public class MeetingRoomController {
    private final MeetingRoomManagementService service;
    private final PhotoService photoService;

    public MeetingRoomController(MeetingRoomManagementService service, PhotoService photoService) {
        this.service = service;
        this.photoService = photoService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<MeetingRoom>>> listRooms(
            @RequestParam(required = false, defaultValue = "true") boolean active) {
        return ResponseEntity.ok(ApiResponse.success(service.listRooms())); 
    }

    @GetMapping("/availability")
    public ResponseEntity<ApiResponse<List<MeetingRoom>>> availability(@RequestParam LocalDate date,
            @RequestParam(required = false) Long excludeBookingMeetingRoomId) {
        return ResponseEntity.ok(ApiResponse.success(service.availableRooms(date, excludeBookingMeetingRoomId)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<MeetingRoom>> createRoom(
        @RequestBody MeetingRoomRequest request) { 
            return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.createRoom(request))); 
        }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<MeetingRoom>> updateRoom(@PathVariable Long id, @RequestBody MeetingRoomRequest request) { return ResponseEntity.ok(ApiResponse.success(service.updateRoom(id, request))); }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRoom(@PathVariable Long id) { service.deleteRoom(id); return ResponseEntity.ok(ApiResponse.success(null)); }

    @GetMapping("/rates")
    public ResponseEntity<ApiResponse<List<MeetingRoomRateResponse>>> listRates(
            @RequestParam(required = false) Long serviceId, @RequestParam(required = false) LocalDate date) {
        if ((serviceId == null) != (date == null)) {
            throw new mg.lagrace.api.exceptions.ValidationException("La formule et la date doivent être renseignées ensemble.");
        }
        return ResponseEntity.ok(ApiResponse.success(date == null
                ? service.listRates() : service.currentRates(serviceId, date)));
    }

    @GetMapping("/rates/current")
    public ResponseEntity<ApiResponse<List<MeetingRoomRateResponse>>> currentRates(
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(service.currentRates(date)));
    }

    @GetMapping("/rates/others")
    public ResponseEntity<ApiResponse<List<MeetingRoomRateResponse>>> otherRates(
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(service.otherRates(date)));
    }

    @PostMapping("/rates")
    public ResponseEntity<ApiResponse<MeetingRoomRateResponse>> createRate(@RequestBody MeetingRoomRateRequest request) { return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.createRate(request))); }

    @PutMapping("/rates/{id}")
    public ResponseEntity<ApiResponse<MeetingRoomRateResponse>> updateRate(@PathVariable Long id, @RequestBody MeetingRoomRateRequest request) { return ResponseEntity.ok(ApiResponse.success(service.updateRate(id, request))); }

    @DeleteMapping("/rates/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRate(@PathVariable Long id) { service.deleteRate(id); return ResponseEntity.ok(ApiResponse.success(null)); }

    // ================ PHOTOS ================= //

    @GetMapping("/{idMeetingRoom}/photos")
    public ResponseEntity<ApiResponse<List<PhotoResponse>>> getPhotos(@PathVariable Long idMeetingRoom) {
        return ResponseEntity.ok(ApiResponse.success(
                photoService.listByItem(PhotoItemType.MEETING_ROOM, idMeetingRoom),
                "Photos de la salle de réunion récupérées avec succès."));
    }

    @PostMapping(value = "/{idMeetingRoom}/photos", consumes = "multipart/form-data")
    public ResponseEntity<ApiResponse<PhotoResponse>> uploadPhoto(
            @PathVariable Long idMeetingRoom,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String caption,
            @RequestParam(required = false) String altText,
            @RequestParam(defaultValue = "false") boolean isCover) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                photoService.upload(PhotoItemType.MEETING_ROOM, idMeetingRoom, file, caption, altText, isCover),
                "Photo de la salle de réunion ajoutée avec succès."));
    }

    @PutMapping("/photos/{photoId}")
    public ResponseEntity<ApiResponse<PhotoResponse>> updatePhoto(
            @PathVariable Long photoId, @RequestBody UpdatePhotoRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                photoService.update(photoId, request), "Photo modifiée avec succès."));
    }

    @DeleteMapping("/photos/{photoId}")
    public ResponseEntity<ApiResponse<Void>> deletePhoto(@PathVariable Long photoId) throws IOException {
        photoService.delete(photoId);
        return ResponseEntity.ok(ApiResponse.success(null, "Photo supprimée avec succès."));
    }

    @PatchMapping("/{idMeetingRoom}/photos/{photoId}/cover")
    public ResponseEntity<ApiResponse<Void>> setCoverPhoto(
            @PathVariable Long idMeetingRoom, @PathVariable Long photoId) {
        photoService.assertBelongsTo(photoId, PhotoItemType.MEETING_ROOM, idMeetingRoom);
        photoService.setCover(photoId);
        return ResponseEntity.ok(ApiResponse.success(null, "Photo définie comme couverture."));
    }
}
