package dk.digitalidentity.os2fildeling.service;

import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import dk.digitalidentity.os2fildeling.dao.audit.AuditLogUserType;
import dk.digitalidentity.os2fildeling.dao.file.FileMetadata;
import dk.digitalidentity.os2fildeling.dao.file.FileService;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * Runs a file upload on the upload thread pool and reports progress to the browser as server-sent events
 * ("progress", "complete", "error"). Validation (access, file and folder size) is the caller's job.
 */
@Slf4j
@Service
public class FileUploadStreamer {

    private final FileService fileService;
    private final Executor uploadExecutor;

    public FileUploadStreamer(FileService fileService, @Qualifier("uploadExecutor") Executor uploadExecutor) {
        this.fileService = fileService;
        this.uploadExecutor = uploadExecutor;
    }

    /**
     * The acting user, captured on the request thread - the upload thread has no security context.
     */
    public record Uploader(String userId, String userName, String auditUserId, String cvr, AuditLogUserType userType, String ipAddress) {

        public static Uploader current(SecurityUtil securityUtil) {
            AuditLogUserType userType = securityUtil.isCitizen() ? AuditLogUserType.BORGER
                    : securityUtil.isCompany() ? AuditLogUserType.VIRKSOMHED
                    : AuditLogUserType.MYNDIGHED;

            return new Uploader(securityUtil.getUserId(), securityUtil.getName(), securityUtil.getAuditUserId(),
                    securityUtil.getCvr(), userType, securityUtil.getUserIP());
        }
    }

    public SseEmitter upload(long folderId, MultipartFile file, Uploader uploader) {
        return upload(folderId, file, uploader, null, null);
    }

    /**
     * @param auditDetails extra text for the FILE_UPLOADED audit log entry, may be null
     * @param onUploaded   called on the upload thread after the file is stored, may be null
     */
    public SseEmitter upload(long folderId, MultipartFile file, Uploader uploader, String auditDetails, Consumer<FileMetadata> onUploaded) {
        String originalName = file.getOriginalFilename();
        String contentType = file.getContentType();
        long size = file.getSize();

        // 10 minute timeout for large files
        SseEmitter emitter = new SseEmitter(600_000L);

        // Track if client is still connected
        final boolean[] clientConnected = {true};
        emitter.onCompletion(() -> clientConnected[0] = false);
        emitter.onTimeout(() -> clientConnected[0] = false);
        emitter.onError(_ -> clientConnected[0] = false);

        uploadExecutor.execute(() -> {
            try (InputStream inputStream = file.getInputStream()) {
                FileMetadata metadata = fileService.upload(folderId, inputStream, size, contentType, originalName,
                        uploader.userId(), uploader.userName(), uploader.auditUserId(), uploader.cvr(), uploader.userType(), uploader.ipAddress(),
                        auditDetails,
                        progress -> {
                            if (!clientConnected[0]) return;
                            try {
                                emitter.send(SseEmitter.event()
                                        .name("progress")
                                        .data(Map.of("progress", progress, "fileName", originalName)));
                            } catch (Exception _) {
                                // Client disconnected, continue upload silently
                                clientConnected[0] = false;
                            }
                        });

                if (onUploaded != null) {
                    try {
                        onUploaded.accept(metadata);
                    } catch (Exception e) {
                        // the file is stored - a failing follow-up (e.g. notification) must not report the upload as failed
                        log.warn("Post-upload action failed for '{}' in folder {} uploaded by {}", originalName, folderId, uploader.userName(), e);
                    }
                }

                if (clientConnected[0]) {
                    try {
                        emitter.send(SseEmitter.event()
                                .name("complete")
                                .data(Map.of("fileId", metadata.getId(), "fileName", originalName, "status", "completed")));
                        emitter.complete();
                    } catch (Exception _) {
                        // Client disconnected, upload still succeeded
                        log.debug("Client disconnected before completion notification for file: {}", originalName);
                    }
                }
            } catch (Exception e) {
                log.warn("Upload failed for '{}' in folder {} by {}", originalName, folderId, uploader.userName(), e);
                if (clientConnected[0]) {
                    try {
                        emitter.send(SseEmitter.event()
                                .name("error")
                                .data(Map.of("error", e.getMessage(), "fileName", originalName)));
                        emitter.completeWithError(e);
                    } catch (Exception _) {
                        // Client already disconnected
                    }
                }
            }
        });

        return emitter;
    }
}
