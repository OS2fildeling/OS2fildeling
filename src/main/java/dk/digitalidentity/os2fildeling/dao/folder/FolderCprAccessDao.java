package dk.digitalidentity.os2fildeling.dao.folder;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

interface FolderCprAccessDao extends JpaRepository<FolderCprAccess, Long> {

    List<FolderCprAccess> findByFolderId(Long folderId);

    Page<FolderCprAccess> findByFolderId(Long folderId, Pageable pageable);

    @Query("SELECT a FROM FolderCprAccess a WHERE a.folder.id = :folderId " +
           "AND (a.cpr LIKE %:search% OR LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<FolderCprAccess> searchByFolderId(@Param("folderId") Long folderId,
                                            @Param("search") String search,
                                            Pageable pageable);

    Optional<FolderCprAccess> findByFolderIdAndCpr(Long folderId, String cpr);

    void deleteByFolderIdAndCpr(Long folderId, String cpr);

    boolean existsByFolderIdAndCpr(Long folderId, String cpr);

    long countByFolderId(Long folderId);
}
