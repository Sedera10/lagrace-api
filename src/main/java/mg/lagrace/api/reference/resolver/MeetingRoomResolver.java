package mg.lagrace.api.reference.resolver;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import mg.lagrace.api.catalog.meetingroom.MeetingRoom;
import mg.lagrace.api.catalog.meetingroom.persistence.MeetingRoomRepository;
import mg.lagrace.api.media.PhotoItemType;

@Component
@RequiredArgsConstructor
class MeetingRoomResolver implements ItemResolver {
    private final MeetingRoomRepository repo;

    @Override
    public PhotoItemType supports() {
        return PhotoItemType.MEETING_ROOM;
    }

    @Override
    public boolean exists(Long id) {
        return repo.existsById(id);
    }

    @Override
    public Map<Long, String> getNames(Collection<Long> ids) {
        return repo.findAllById(ids).stream()
                .collect(Collectors.toMap(MeetingRoom::getIdMeetingRoom, MeetingRoom::getName));
    }
}
