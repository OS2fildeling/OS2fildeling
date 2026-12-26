package dk.digitalidentity.os2fildeling.dao.user;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserService {
	private final UserDao userDao;

	public List<User> searchByCvrAndName(String cvr, String name) {
		return userDao.findByCvrAndNameContainingIgnoreCase(cvr, name);
	}
	
	public List<User> findByCvr(String cvr) {
		return userDao.findByCvr(cvr);
	}

	public Optional<User> findByUuidAndCvr(String uuid, String cvr) {
		return userDao.findByUuidAndCvr(uuid, cvr);
	}
	
	public User save(User user) {
		return userDao.save(user);
	}
	
	public void delete(User user) {
		userDao.delete(user);
	}
}
