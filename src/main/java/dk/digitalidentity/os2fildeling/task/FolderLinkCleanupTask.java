package dk.digitalidentity.os2fildeling.task;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.folderlink.FolderLinkService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class FolderLinkCleanupTask {

    private final FildelingConfiguration configuration;
    private final FolderLinkService folderLinkService;

    // property name kept from the old per-file download tokens, so existing deployments keep their schedule
    @Scheduled(cron = "${fildeling.download-token-cleanup-cron:0 30 2 * * *}") // Default: 2:30 AM daily
    public void cleanupOldLinks() {
        if (!configuration.isScheduledEnabled()) {
            return;
        }

        int retentionDays = configuration.getFileRetentionDays();

        try {
            int deleted = folderLinkService.cleanup(retentionDays);
            log.info("One-time link cleanup completed: deleted {} links used or expired more than {} days ago", deleted, retentionDays);
        } catch (Exception e) {
            log.warn("One-time link cleanup failed (retention {} days)", retentionDays, e);
        }
    }
}
