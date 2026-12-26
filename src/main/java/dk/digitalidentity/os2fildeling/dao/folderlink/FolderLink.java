package dk.digitalidentity.os2fildeling.dao.folderlink;

import dk.digitalidentity.os2fildeling.dao.folder.Folder;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * One-time link to a folder. The first user who opens the link claims it for their
 * browser session; during that visit they may download (canRead) and/or upload (canUpload)
 * any number of files. Afterwards the link cannot be used again.
 */
@Getter
@Setter
@Entity
@Table(name = "folder_link")
public class FolderLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(nullable = false, length = 36, unique = true)
    private String token;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "folder_id", nullable = false)
    private Folder folder;

    @Column(name = "can_read", nullable = false)
    private boolean canRead;

    @Column(name = "can_upload", nullable = false)
    private boolean canUpload;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "created_by_name")
    private String createdByName;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private boolean used;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    @Column(name = "used_by")
    private String usedBy;

    @Column(name = "used_by_name")
    private String usedByName;

    @Column(name = "used_by_cvr", length = 8)
    private String usedByCvr;

    @Column(name = "used_by_cpr", length = 10)
    private String usedByCpr;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public boolean isExpired() {
        return expiresAt.isBefore(LocalDateTime.now());
    }

    public String getPermissionsDisplayName() {
        if (canRead && canUpload) {
            return "Læse og upload";
        }
        return canUpload ? "Upload" : "Læse";
    }
}
