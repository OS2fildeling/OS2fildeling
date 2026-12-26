package dk.digitalidentity.os2fildeling.dao.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AuditLogDao extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findAllByOrderByTimestampDesc(Pageable pageable);

    Page<AuditLog> findByFolderIdOrderByTimestampDesc(Long folderId, Pageable pageable);

    List<AuditLog> findByFolderIdOrderByTimestampDesc(Long folderId);

    @Query("SELECT a FROM AuditLog a WHERE " +
           "(:municipalityCvr IS NULL OR a.municipalityCvr = :municipalityCvr) AND " +
           "(:operation IS NULL OR a.operation = :operation) AND " +
           "(:folderId IS NULL OR a.folderId = :folderId) AND " +
           "(:search IS NULL OR :search = '' OR " +
           "  LOWER(a.fileName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "  LOWER(a.folderName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "  LOWER(a.performedByUserName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "  LOWER(a.performedByCvr) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "  LOWER(a.targetCvr) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "  LOWER(a.targetCvrName) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY a.timestamp DESC")
    Page<AuditLog> search(
            @Param("municipalityCvr") String municipalityCvr,
            @Param("operation") AuditLogOperation operation,
            @Param("folderId") Long folderId,
            @Param("search") String search,
            Pageable pageable);
}
