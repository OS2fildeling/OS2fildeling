package dk.digitalidentity.os2fildeling.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dk.digitalidentity.os2fildeling.dao.queue.MessageQueue;
import dk.digitalidentity.os2fildeling.dao.queue.MessageQueueDao;
import dk.digitalidentity.os2fildeling.util.CprUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessageQueueService {

	private final MessageQueueDao messageQueueDao;

	public List<MessageQueue> findTop10ByDeliveryTtsBeforeAndCprNotNull(LocalDateTime tts) {
		return messageQueueDao.findTop10ByDeliveryTtsBeforeAndCprNotNull(tts);
	}

	public List<MessageQueue> findTop10ByDeliveryTtsBeforeAndEmailNotNull(LocalDateTime tts) {
		return messageQueueDao.findTop10ByDeliveryTtsBeforeAndEmailNotNull(tts);
	}

	@Transactional
	public void delete(MessageQueue messageQueue) {
		messageQueueDao.delete(messageQueue);
	}

	public void queueEboks(String cpr, String subject, String message) {
		queueEboks(cpr, subject, message, 0);
	}

	public void queueEboks(String cpr, String subject, String message, long delayMinutes) {
		MessageQueue messageQueue = new MessageQueue();
		messageQueue.setCpr(cpr);
		messageQueue.setMessage(message);
		messageQueue.setSubject(subject);
		messageQueue.setDeliveryTts(getDeliveryTts(delayMinutes));

		messageQueueDao.save(messageQueue);
		log.info("Queued e-boks message for CPR {} with subject: {}", CprUtil.mask(cpr), subject);
	}

	public void queueEmail(String email, String subject, String message) {
		queueEmail(email, subject, message, 0);
	}

	public void queueEmail(String email, String subject, String message, long delayMinutes) {
		MessageQueue messageQueue = new MessageQueue();
		messageQueue.setEmail(email);
		messageQueue.setMessage(message);
		messageQueue.setSubject(subject);
		messageQueue.setDeliveryTts(getDeliveryTts(delayMinutes));

		messageQueueDao.save(messageQueue);
		log.info("Queued email message for {} with subject: {}", email, subject);
	}

	private LocalDateTime getDeliveryTts(long delay) {
		return LocalDateTime.now().plusMinutes(delay);
	}
}
