package dk.digitalidentity.os2fildeling.controller.rest;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.file.FileMetadata;
import dk.digitalidentity.os2fildeling.dao.file.FileService;
import dk.digitalidentity.os2fildeling.dao.folder.FolderService;
import dk.digitalidentity.os2fildeling.security.RequireAnyRole;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.service.FileUploadStreamer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;


@Slf4j
@RestController
@RequireAnyRole
@RequiredArgsConstructor
@RequestMapping("/rest/folders")
public class FolderRestController {

    private final SecurityUtil securityUtil;
    private final FolderService folderService;
    private final FileService fileService;
    private final FildelingConfiguration configuration;
    private final FileUploadStreamer fileUploadStreamer;

    @PostMapping("/upload/{folderId}")
    public SseEmitter uploadFile(@PathVariable Long folderId, @RequestParam MultipartFile file) {
        if (file.getSize() > configuration.getMaxFileSize()) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, String.format("Filen er for stor. Maksimum: %d MB", configuration.getMaxFileSize()));
        }

        String cvr = securityUtil.getCvr();
        String pNummer = securityUtil.getPNummer();

        // Check for write access (admin always has write access)
        boolean canUpload = securityUtil.isAdmin() || folderService.hasWriteAccess(folderId, cvr, pNummer);
        if (!canUpload) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Du har kun læseadgang til denne mappe");
        }

        long currentFolderSize = fileService.getFolderSize(folderId);
        if (currentFolderSize + file.getSize() > configuration.getMaxFolderSize()) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Ikke nok plads i mappen. Maksimum: 50 GB");
        }

        return fileUploadStreamer.upload(folderId, file, FileUploadStreamer.Uploader.current(securityUtil));
    }

    @DeleteMapping("/files/{fileId}")
    public ResponseEntity<?> deleteFile(@PathVariable Long fileId) {
        // Only admins can delete files
        if (!securityUtil.isAdmin()) {
            return ResponseEntity.status(403).body("Kun administratorer kan slette filer");
        }

        FileMetadata file = fileService.findById(fileId).orElse(null);
        if (file == null) {
            return ResponseEntity.notFound().build();
        }

        try {
            fileService.delete(fileId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("File deletion failed", e);
            return ResponseEntity.internalServerError().body("Delete failed: " + e.getMessage());
        }
    }
}
