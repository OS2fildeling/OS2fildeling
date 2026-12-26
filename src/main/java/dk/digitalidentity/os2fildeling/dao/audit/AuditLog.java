package dk.digitalidentity.os2fildeling.dao.audit;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@NoArgsConstructor
@Table(name = "audit_log")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private AuditLogOperation operation;

    @Column(name = "performed_by_user_id")
    private String performedByUserId;

    @Column(name = "performed_by_user_name")
    private String performedByUserName;

    @Column(name = "performed_by_cvr", length = 8)
    private String performedByCvr;

    @Column(name = "performed_by_user_type", length = 20)
    @Enumerated(EnumType.STRING)
    private AuditLogUserType performedByUserType;

    /** CVR of the municipality this audit log entry belongs to (for filtering) */
    @Column(name = "municipality_cvr", nullable = false, length = 8)
    private String municipalityCvr;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "folder_id")
    private Long folderId;

    @Column(name = "folder_name")
    private String folderName;

    @Column(name = "file_id")
    private Long fileId;

    @Column(name = "file_name")
    private String fileName;

    @Column(name = "target_cvr", length = 8)
    private String targetCvr;

    @Column(name = "target_cvr_name")
    private String targetCvrName;

    @Column(name = "target_cpr", length = 10)
    private String targetCpr;

    @Column(name = "target_cpr_name")
    private String targetCprName;

    @Column(length = 1000)
    private String details;

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() {
        timestamp = LocalDateTime.now();
    }

    public AuditLog(AuditLogOperation operation) {
        this.operation = operation;
    }
}
