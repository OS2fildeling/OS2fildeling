package dk.digitalidentity.os2fildeling.dao.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface UserDao extends JpaRepository<User, Long> {
	List<User> findByCvrAndNameContainingIgnoreCase(String cvr, String name);
	List<User> findByCvr(String cvr);
	Optional<User> findByUuidAndCvr(String uuid, String cvr);
}
