package dk.digitalidentity.os2fildeling.task;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.service.eboks.EboksService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class EboksTask {

    private final FildelingConfiguration configuration;
    private final EboksService eboksService;

    @Scheduled(fixedDelay = 60000) // Every minute
    public void sendPendingMessages() {
        if (!configuration.isScheduledEnabled()) {
            return;
        }

        eboksService.sendPendingEboksMessages();
    }
}
