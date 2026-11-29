package mg.lagrace.api.catalog.room.persistence;

import mg.lagrace.api.catalog.room.Room;

import org.springframework.data.jpa.repository.JpaRepository;

import mg.lagrace.api.catalog.room.RoomType;

import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;

public interface RoomTypeRepository extends JpaRepository<RoomType, Long> {
    @Override
    @EntityGraph(attributePaths = {"category", "equipments", "equipments.equipment"})
    List<RoomType> findAll();

    boolean existsByName(String name);
}
