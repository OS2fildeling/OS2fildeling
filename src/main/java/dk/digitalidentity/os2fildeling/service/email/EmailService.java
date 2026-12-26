package dk.digitalidentity.os2fildeling.service.email;

import java.util.List;
import java.util.Properties;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.util.CprUtil;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.internet.PreencodedMimeBodyPart;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {
	private final FildelingConfiguration configuration;

	public boolean sendMessage(String email, String senderName, String subject, String message) {
		return sendMessage(email, senderName, subject, message, null, null);
	}

	public boolean sendMessage(String email, String senderName, String subject, String message, String cpr) {
		return sendMessage(email, senderName, subject, message, null, cpr);
	}

	private boolean sendMessage(String email, String senderName, String subject, String message, List<InlineImageDTO> inlineImages, String cpr) {
		if (!configuration.getEmail().isEnabled()) {
			log.warn("Email server is not configured - not sending email to {}", email);
			return false;
		}

		if (StringUtils.hasText(cpr) && !CprUtil.isOver18(cpr)) {
			log.info("Not sending email to person with CPR = {}. Age is under 18", CprUtil.mask(cpr));
			return true;
		}

		Transport transport = null;

		log.info("Sending email: '{}' to {}", subject, email);

		try {
			Properties props = System.getProperties();
			props.put("mail.transport.protocol", "smtps");
			props.put("mail.smtp.port", 465);
			props.put("mail.smtp.auth", "true");
			props.put("mail.smtp.starttls.enable", "true");
			props.put("mail.smtp.starttls.required", "true");
			Session session = Session.getDefaultInstance(props);

			MimeMessage msg = new MimeMessage(session);
			msg.setFrom(new InternetAddress(configuration.getEmail().getFrom(), senderName));

			for (String singleEmail : email.split(";")) {
				String trimmedEmail = singleEmail.trim();
				if (StringUtils.hasLength(trimmedEmail)) {
					msg.addRecipient(Message.RecipientType.TO, new InternetAddress(trimmedEmail));
				}
			}

			msg.setSubject(subject, "UTF-8");
			msg.setHeader("Content-Type", "text/html; charset=UTF-8");

			MimeBodyPart messageBodyPart = new MimeBodyPart();
			messageBodyPart.setContent(message, "text/html; charset=UTF-8");

			Multipart multipart = new MimeMultipart();
			multipart.addBodyPart(messageBodyPart);

			// adds inline image attachments
			if (inlineImages != null && !inlineImages.isEmpty()) {
				for (InlineImageDTO inlineImageDTO : inlineImages) {
					if (inlineImageDTO.isBase64()) {
						MimeBodyPart imagePart = new PreencodedMimeBodyPart("base64");
						String src = inlineImageDTO.getSrc();
						String dataType = extractDataType(src);
						String base64EncodedFileContent = src.replaceFirst("data:.*;base64,", "");

						imagePart.setContent(base64EncodedFileContent, dataType);
						imagePart.setFileName(inlineImageDTO.getCid());
						imagePart.setHeader("Content-ID", "<" + inlineImageDTO.getCid() + ">");
						imagePart.setDisposition(MimeBodyPart.INLINE);
						imagePart.setDisposition("attachment");

						multipart.addBodyPart(imagePart);
					}
				}
			}

			msg.setContent(multipart);

			transport = session.getTransport();
			transport.connect(configuration.getEmail().getHost(), configuration.getEmail().getUsername(), configuration.getEmail().getPassword());
			transport.addTransportListener(new TransportErrorHandler());
			transport.sendMessage(msg, msg.getAllRecipients());
		}
		catch (Exception ex) {
			log.error("Failed to send email", ex);
			return false;
		}
		finally {
			try {
				if (transport != null) {
					transport.close();
				}
			}
			catch (Exception ex) {
				log.warn("Error occurred while trying to terminate connection", ex);
			}
		}

		return true;
	}

	private String extractDataType(String src) {
		int startIdx = src.indexOf("data:");
		int endIdx = src.indexOf(";base64,");
		
		if (startIdx >= 0 && endIdx > startIdx) {
			return src.substring(startIdx + 5, endIdx);
		}
		
		return "application/octet-stream";
	}
}
