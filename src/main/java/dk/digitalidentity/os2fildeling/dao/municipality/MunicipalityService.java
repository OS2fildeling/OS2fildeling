package dk.digitalidentity.os2fildeling.dao.municipality;

import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

@Service
@EnableCaching
@RequiredArgsConstructor
public class MunicipalityService {
	private final MunicipalityDao municipalityDao;

	@Cacheable(value = "municipalities")
	public Municipality findByCvr(String cvr) {
		return municipalityDao.findByCvr(cvr);
	}

	public List<Municipality> findAll() {
		return municipalityDao.findAll();
	}

	@CacheEvict(value = "municipalities", allEntries = true)
	public void cacheEvict() {
		;
	}

	public void save(Municipality municipality) {
		municipalityDao.save(municipality);
	}
}
