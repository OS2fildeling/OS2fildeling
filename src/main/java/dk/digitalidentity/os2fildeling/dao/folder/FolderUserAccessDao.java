package dk.digitalidentity.os2fildeling.dao.folder;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

interface FolderUserAccessDao extends JpaRepository<FolderUserAccess, Long> {

    List<FolderUserAccess> findByFolderId(Long folderId);

    Page<FolderUserAccess> findByFolderId(Long folderId, Pageable pageable);

    @Query("SELECT a FROM FolderUserAccess a WHERE a.folder.id = :folderId " +
           "AND (LOWER(a.userName) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(a.userId) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<FolderUserAccess> searchByFolderId(@Param("folderId") Long folderId,
                                             @Param("search") String search,
                                             Pageable pageable);

    Optional<FolderUserAccess> findByFolderIdAndUserId(Long folderId, String userId);

    void deleteByFolderIdAndUserId(Long folderId, String userId);

    boolean existsByFolderIdAndUserId(Long folderId, String userId);

    boolean existsByFolderIdAndUserIdAndAccessLevel(Long folderId, String userId, AccessLevel accessLevel);

    long countByFolderId(Long folderId);
}
