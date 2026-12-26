package dk.digitalidentity.os2fildeling.dao.queue;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "message_queue")
public class MessageQueue {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private long id;

	@Column(nullable = false)
	private String subject;

	@Column(nullable = false)
	private String message;

	@Column
	private String cpr;

	@Column
	private String cvr;
	
	@Column
	private String senderName;
	
	@Column
	private String email;

	@Column(nullable = false)
	private LocalDateTime deliveryTts;

	@Column
	private boolean operatorApproved;
}
