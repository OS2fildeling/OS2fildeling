package dk.digitalidentity.os2fildeling.dao.queue;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageQueueDao extends JpaRepository<MessageQueue, Long> {
	List<MessageQueue> findTop10ByDeliveryTtsBeforeAndEmailNotNull(LocalDateTime tts);
	List<MessageQueue> findTop10ByDeliveryTtsBeforeAndCprNotNull(LocalDateTime tts);

	// no indexes on these, so behave when calling
	List<MessageQueue> findByCpr(String cpr);
	List<MessageQueue> findByEmail(String email);
}
