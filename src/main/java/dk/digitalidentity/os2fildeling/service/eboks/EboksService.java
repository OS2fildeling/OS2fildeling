package dk.digitalidentity.os2fildeling.service.eboks;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.xhtmlrenderer.pdf.ITextRenderer;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.queue.MessageQueue;
import dk.digitalidentity.os2fildeling.service.AuditLogService;
import dk.digitalidentity.os2fildeling.service.MessageQueueService;
import dk.digitalidentity.os2fildeling.util.CprUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class EboksService {

	private final SpringTemplateEngine templateEngine;
	private final MessageQueueService messageQueueService;
	private final AuditLogService auditLogService;
	private final FildelingConfiguration configuration;
	private final RestClient restClient;

	public EboksService(SpringTemplateEngine templateEngine, MessageQueueService messageQueueService,
			AuditLogService auditLogService, FildelingConfiguration configuration) {
		this.templateEngine = templateEngine;
		this.messageQueueService = messageQueueService;
		this.auditLogService = auditLogService;
		this.configuration = configuration;
		this.restClient = RestClient.builder()
				.defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
				.build();
	}

	public enum SendStatus {
		SENT,
		TECHNICAL_ERROR,
		INVALID_RECIPIENT,
		RECIPIENT_NOT_SUBSCRIBED,
		DISABLED
	}

	public SendStatus sendMessage(String cpr, String cvr, String senderName, String subject, String message) {
		if (!configuration.getEboks().isEnabled()) {
			log.warn("E-boks is not enabled - not sending digital post");
			return SendStatus.DISABLED;
		}

		if (!CprUtil.isValid(cpr)) {
			log.warn("Not a valid CPR: {}", CprUtil.mask(cpr));
			return SendStatus.INVALID_RECIPIENT;
		}

		if (!CprUtil.isOver18(cpr)) {
			log.info("Not sending e-boks to CPR {} - age is under 18", CprUtil.mask(cpr));
			return SendStatus.INVALID_RECIPIENT;
		}

		if (!StringUtils.hasLength(configuration.getEboks().getUrl())) {
			log.error("Bad configuration: missing URL");
			return SendStatus.TECHNICAL_ERROR;
		}

		log.info("Sending e-boks message: '{}' to {} from {}", subject, CprUtil.mask(cpr), cvr);

		try {
			byte[] pdfContent = generatePDF(subject, message);
			if (pdfContent == null) {
				log.error("Failed to generate PDF for e-boks message");
				return SendStatus.TECHNICAL_ERROR;
			}

			EboksMessage eboksMessage = new EboksMessage();
			eboksMessage.setCpr(cpr);
			eboksMessage.setCvr(cvr);
			eboksMessage.setSubject(subject);
			eboksMessage.setContent(Base64.getEncoder().encodeToString(pdfContent));
			eboksMessage.setMunicipalityName(senderName);

			restClient.post()
					.uri(configuration.getEboks().getUrl())
					.body(eboksMessage)
					.retrieve()
					.onStatus(status -> status == HttpStatus.CONFLICT, (_, _) -> {
						throw new EboksNotSubscribedException();
					})
					.toBodilessEntity();

			auditLogService.logEboksSent(cpr, cvr, subject);
			log.info("Successfully sent e-boks message to {}", CprUtil.mask(cpr));
			return SendStatus.SENT;

		} catch (EboksNotSubscribedException _) {
			log.warn("E-boks not subscribed: {}", CprUtil.mask(cpr));
			return SendStatus.RECIPIENT_NOT_SUBSCRIBED;
		} catch (Exception e) {
			log.error("Failed to send e-boks message to: {}", CprUtil.mask(cpr), e);
			return SendStatus.TECHNICAL_ERROR;
		}
	}

	public void sendPendingEboksMessages() {
		if (!configuration.getEboks().isEnabled()) {
			return;
		}

		List<MessageQueue> messages = messageQueueService.findTop10ByDeliveryTtsBeforeAndCprNotNull(LocalDateTime.now());

		if (!messages.isEmpty()) {
			log.info("Found {} pending e-boks messages", messages.size());
		}

		for (MessageQueue message : messages) {
			if (!StringUtils.hasLength(message.getCpr())) {
				log.error("Cannot send message with id '{}' due to missing CPR", message.getId());
				messageQueueService.delete(message);
				continue;
			}

			SendStatus status = sendMessage(message.getCpr(), message.getCvr(), message.getSenderName(), message.getSubject(), message.getMessage());

			switch (status) {
				case TECHNICAL_ERROR:
					// retry later - don't delete from queue
					break;
				case SENT:
				case DISABLED:
				case INVALID_RECIPIENT:
				case RECIPIENT_NOT_SUBSCRIBED:
					// delete from queue
					messageQueueService.delete(message);
					break;
			}
		}
	}

	private byte[] generatePDF(String subject, String message) {		
		Context ctx = new Context();
		ctx.setVariable("subject", subject);
		ctx.setVariable("message", message);

		String htmlContent = templateEngine.process("pdf/template", ctx);

		// use jsoup to convert to valid xhtml
		Document jSoupDocument = Jsoup.parse(htmlContent);
		jSoupDocument.outputSettings().syntax(Document.OutputSettings.Syntax.xml);
		htmlContent = jSoupDocument.html();

		htmlContent = htmlContent.replace("&nbsp;", "&#160;");

		// Create PDF document and return as byte[]
		try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
			ITextRenderer renderer = new ITextRenderer();
			renderer.setDocumentFromString(htmlContent);
			renderer.layout();
			renderer.createPDF(outputStream);

			return outputStream.toByteArray();
		}
		catch (Exception ex) {
			log.error("Failed to generate pdf", ex);
			return null;
		}
	}
}
