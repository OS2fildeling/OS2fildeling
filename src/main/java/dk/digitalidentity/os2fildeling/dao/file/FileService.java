package dk.digitalidentity.os2fildeling.dao.file;

import dk.digitalidentity.os2fildeling.dao.audit.AuditLogUserType;
import dk.digitalidentity.os2fildeling.dao.folder.Folder;
import dk.digitalidentity.os2fildeling.dao.folder.FolderService;
import dk.digitalidentity.os2fildeling.service.AuditLogService;
import dk.digitalidentity.os2fildeling.service.S3StorageService;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
public class FileService {

    private final FileMetadataDao fileMetadataDao;
    private final FolderService folderService;
    private final S3StorageService s3StorageService;
    private final AuditLogService auditLogService;

    public List<FileMetadata> findByFolderId(Long folderId) {
        return fileMetadataDao.findByFolderIdOrderByOriginalNameAsc(folderId);
    }

    public Optional<FileMetadata> findById(Long id) {
        return fileMetadataDao.findById(id);
    }

    public Optional<FileMetadata> findByIdWithFolder(Long id) {
        return fileMetadataDao.findByIdWithFolder(id);
    }

    public long getFolderSize(Long folderId) {
        return fileMetadataDao.sumFileSizeByFolderId(folderId);
    }

    /**
     * @param auditDetails extra text for the FILE_UPLOADED audit log entry, may be null
     */
    @Transactional
    public FileMetadata upload(Long folderId, InputStream inputStream, long size,
            String contentType, String originalName, String uploadedBy, String uploadedByName,
            String performedByUserId, String performedByCvr, AuditLogUserType performedByUserType, String ipAddress,
            String auditDetails, Consumer<Integer> progressCallback) throws IOException {
        Folder folder = folderService.findById(folderId)
                .orElseThrow(() -> new IllegalArgumentException("Folder not found: " + folderId));

        String fileName = generateUniqueFileName(originalName);
        String s3Key = folder.getMunicipalityCvr() + "/" + folder.getS3Prefix() + "/" + fileName;

        s3StorageService.upload(s3Key, inputStream, size, contentType, progressCallback);

        FileMetadata metadata = new FileMetadata();
        metadata.setFolder(folder);
        metadata.setFileName(fileName);
        metadata.setOriginalName(originalName != null ? originalName : "unknown");
        metadata.setContentType(contentType);
        metadata.setFileSize(size);
        metadata.setS3Key(s3Key);
        metadata.setUploadedBy(uploadedBy);

        metadata = fileMetadataDao.save(metadata);
        auditLogService.logFileUploaded(metadata, performedByUserId, uploadedByName, performedByCvr, performedByUserType, ipAddress, auditDetails);
        return metadata;
    }

    public InputStream download(Long fileId) {
        FileMetadata metadata = fileMetadataDao.findById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("File not found: " + fileId));
        return s3StorageService.download(metadata.getS3Key());
    }

    @Transactional
    public void delete(Long fileId) {
        FileMetadata metadata = fileMetadataDao.findById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("File not found: " + fileId));

        auditLogService.logFileDeleted(metadata);
        s3StorageService.delete(metadata.getS3Key());
        fileMetadataDao.delete(metadata);
    }

    @Transactional
    public void deleteWithoutAudit(Long fileId) {
        FileMetadata metadata = fileMetadataDao.findById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("File not found: " + fileId));

        s3StorageService.delete(metadata.getS3Key());
        fileMetadataDao.delete(metadata);
    }

    @Transactional
    public void deleteAllInFolder(Long folderId) {
        List<FileMetadata> files = fileMetadataDao.findByFolderIdOrderByOriginalNameAsc(folderId);
        for (FileMetadata file : files) {
            s3StorageService.delete(file.getS3Key());
        }
        fileMetadataDao.deleteByFolderId(folderId);
    }

    @Transactional
    public List<FileMetadata> findExpiredFiles(int retentionDays) {
        LocalDateTime cutoffDate = LocalDateTime.now().minusDays(retentionDays);
        List<FileMetadata> files = fileMetadataDao.findByUploadedAtBefore(cutoffDate);
        
        // ensure we have the foldername for logging
        files.forEach(f -> f.getFolder().getName());
        
        return files;
    }

    // TODO we may want to make our own way of generating unique names or drop this idea
    private String generateUniqueFileName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return UUID.randomUUID().toString();
        }
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        int dotIndex = originalName.lastIndexOf('.');
        if (dotIndex > 0) {
            String name = originalName.substring(0, dotIndex);
            String ext = originalName.substring(dotIndex);
            return name + "-" + uuid + ext;
        }
        return originalName + "-" + uuid;
    }
}
