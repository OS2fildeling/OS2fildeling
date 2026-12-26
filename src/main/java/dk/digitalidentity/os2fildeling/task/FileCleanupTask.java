package dk.digitalidentity.os2fildeling.task;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.file.FileMetadata;
import dk.digitalidentity.os2fildeling.dao.file.FileService;
import dk.digitalidentity.os2fildeling.dao.folder.FolderService;
import dk.digitalidentity.os2fildeling.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class FileCleanupTask {

    private final FildelingConfiguration configuration;
    private final FileService fileService;
    private final AuditLogService auditLogService;
    private final FolderService folderService;

    @Scheduled(cron = "${fildeling.file-cleanup-cron:0 0 2 * * *}") // Default: 2 AM daily
    public void cleanupExpiredFiles() {
        if (!configuration.isScheduledEnabled()) {
            return;
        }

        int retentionDays = configuration.getFileRetentionDays();
        log.info("Starting file cleanup task. Deleting files older than {} days.", retentionDays);

        List<FileMetadata> expiredFiles = fileService.findExpiredFiles(retentionDays);

        if (expiredFiles.isEmpty()) {
            log.info("No expired files found.");
            return;
        }

        log.info("Found {} expired files to delete.", expiredFiles.size());

        int deletedCount = 0;
        int failedCount = 0;

        // folders we deleted files from (id -> name) - candidates for auto-delete afterwards
        Map<Long, String> affectedFolders = new LinkedHashMap<>();

        for (FileMetadata file : expiredFiles) {
            try {
                fileService.deleteWithoutAudit(file.getId());
                auditLogService.logFileAutoDeleted(file);
                affectedFolders.put(file.getFolder().getId(), file.getFolder().getName());
                deletedCount++;
                log.debug("Deleted expired file: {} (id: {}, uploaded: {})", file.getOriginalName(), file.getId(), file.getUploadedAt());
            }
            catch (Exception ex) {
                failedCount++;
                log.warn("Failed to delete expired file: {} (id: {}) in folder '{}' (municipality {})",
                        file.getOriginalName(), file.getId(), file.getFolder().getName(), file.getFolder().getMunicipalityCvr(), ex);
            }
        }

        log.info("File cleanup completed. Deleted: {}, Failed: {}", deletedCount, failedCount);

        deleteEmptiedFolders(affectedFolders);
    }

    /**
     * Folders with auto-delete turned on are deleted when this job deletes their last file.
     * This is the only trigger: a folder emptied by a user, or one that never had files, is kept.
     */
    private void deleteEmptiedFolders(Map<Long, String> affectedFolders) {
        int deletedFolders = 0;

        for (Map.Entry<Long, String> folder : affectedFolders.entrySet()) {
            try {
                if (folderService.deleteIfEmptyAndAutoDelete(folder.getKey())) {
                    deletedFolders++;
                    log.info("Auto-deleted folder '{}' (id: {}) after its last file expired", folder.getValue(), folder.getKey());
                }
            }
            catch (Exception ex) {
                log.warn("Failed to auto-delete folder '{}' (id: {})", folder.getValue(), folder.getKey(), ex);
            }
        }

        if (deletedFolders > 0) {
            log.info("Auto-deleted {} emptied folders", deletedFolders);
        }
    }
}
