package dk.digitalidentity.os2fildeling.dao.file;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

interface FileMetadataDao extends JpaRepository<FileMetadata, Long> {

    List<FileMetadata> findByFolderIdOrderByOriginalNameAsc(Long folderId);

    void deleteByFolderId(Long folderId);

    @Query("SELECT COALESCE(SUM(f.fileSize), 0) FROM FileMetadata f WHERE f.folder.id = :folderId")
    long sumFileSizeByFolderId(Long folderId);

    List<FileMetadata> findByUploadedAtBefore(LocalDateTime dateTime);

    @Query("SELECT f FROM FileMetadata f JOIN FETCH f.folder WHERE f.id = :id")
    Optional<FileMetadata> findByIdWithFolder(Long id);
}
