package mg.lagrace.api.auth.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import mg.lagrace.api.auth.User;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
	Optional<User> findByUsername(String username);
	Optional<User> findByEmail(String email);
	boolean existsByUsername(String username);
	boolean existsByEmail(String email);

	@Query(value = "SELECT DISTINCT rp.permission_code FROM users u " +
			"JOIN user_role ur ON ur.user_id=u.id_user AND ur.is_active " +
			"JOIN role_permission rp ON rp.role_id=ur.role_id AND rp.is_active " +
			"WHERE u.username=:username AND u.is_active ORDER BY rp.permission_code", nativeQuery = true)
	List<String> findActivePermissionCodesByUsername(@Param("username") String username);

}
