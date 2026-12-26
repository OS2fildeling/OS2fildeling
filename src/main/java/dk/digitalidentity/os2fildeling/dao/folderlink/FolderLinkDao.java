package dk.digitalidentity.os2fildeling.dao.folderlink;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

interface FolderLinkDao extends JpaRepository<FolderLink, Long> {

    @Query("SELECT fl FROM FolderLink fl JOIN FETCH fl.folder WHERE fl.token = :token")
    Optional<FolderLink> findByTokenWithFolder(String token);

    @Query("SELECT fl FROM FolderLink fl JOIN FETCH fl.folder WHERE fl.id = :id")
    Optional<FolderLink> findByIdWithFolder(long id);

    /** Marks the link as used only if nobody else did first. Returns 1 if this call claimed it, 0 otherwise. */
    @Modifying
    @Query("UPDATE FolderLink fl SET fl.used = true, fl.usedAt = :usedAt, fl.usedBy = :usedBy, fl.usedByName = :usedByName, "
            + "fl.usedByCvr = :usedByCvr, fl.usedByCpr = :usedByCpr WHERE fl.id = :id AND fl.used = false AND fl.expiresAt > :usedAt")
    int claimIfUnused(long id, LocalDateTime usedAt, String usedBy, String usedByName, String usedByCvr, String usedByCpr);

    List<FolderLink> findByFolderIdAndExpiresAtAfterOrderByCreatedAtDesc(long folderId, LocalDateTime now);

    List<FolderLink> findByUsedTrueAndUsedAtBefore(LocalDateTime cutoff);

    List<FolderLink> findByUsedFalseAndExpiresAtBefore(LocalDateTime cutoff);
}
