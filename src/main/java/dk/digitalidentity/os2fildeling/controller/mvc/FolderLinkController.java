package dk.digitalidentity.os2fildeling.controller.mvc;

import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.file.FileMetadata;
import dk.digitalidentity.os2fildeling.dao.file.FileService;
import dk.digitalidentity.os2fildeling.dao.folder.Folder;
import dk.digitalidentity.os2fildeling.dao.folderlink.FolderLink;
import dk.digitalidentity.os2fildeling.dao.folderlink.FolderLinkService;
import dk.digitalidentity.os2fildeling.security.RequireAnyRole;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.service.AuditLogService;
import dk.digitalidentity.os2fildeling.service.FileUploadStreamer;
import dk.digitalidentity.os2fildeling.service.FolderNotificationService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * One-time folder links. Opening the link shows a confirmation page; confirming claims the link
 * for the current user and browser session. For the rest of that visit the user can download
 * (read links) and/or upload (upload links) files in the folder. Nobody can use the link afterwards.
 */
@Slf4j
@Controller
@RequireAnyRole
@RequiredArgsConstructor
@RequestMapping("/link")
public class FolderLinkController {

    private final FolderLinkService folderLinkService;
    private final FileService fileService;
    private final FileUploadStreamer fileUploadStreamer;
    private final FolderNotificationService folderNotificationService;
    private final AuditLogService auditLogService;
    private final SecurityUtil securityUtil;
    private final FildelingConfiguration configuration;

    @GetMapping("/{token}")
    public String confirm(@PathVariable String token, HttpSession session, Model model) {
        FolderLink link = folderLinkService.findByToken(token).orElse(null);
        if (link == null) {
            return error(model, "Ugyldigt link.");
        }

        if (folderLinkService.isClaimedInSession(link, session)) {
            return "redirect:/link/" + token + "/folder";
        }

        if (!folderLinkService.isClaimable(link)) {
            return error(model, link.isUsed() ? "Dette link er allerede brugt." : "Dette link er udløbet.");
        }

        model.addAttribute("link", link);
        model.addAttribute("folder", link.getFolder());
        return "link/confirm";
    }

    @PostMapping("/{token}")
    public String claim(@PathVariable String token, HttpSession session, Model model) {
        FolderLink link = folderLinkService.findByToken(token).orElse(null);
        if (link == null) {
            return error(model, "Ugyldigt link.");
        }

        if (!folderLinkService.isClaimedInSession(link, session)) {
            if (!folderLinkService.isClaimable(link) || !folderLinkService.claim(link, session)) {
                return error(model, "Dette link er ugyldigt, allerede brugt eller udløbet.");
            }
        }

        return "redirect:/link/" + token + "/folder";
    }

    @GetMapping("/{token}/folder")
    public String viewFolder(@PathVariable String token, HttpSession session, Model model) {
        FolderLink link = folderLinkService.findByToken(token).orElse(null);
        if (link == null || !folderLinkService.isClaimedInSession(link, session)) {
            return error(model, "Linket er ikke længere gyldigt. Et 1-gangs link kan kun bruges under ét besøg.");
        }

        Folder folder = link.getFolder();
        List<FileMetadata> files = link.isCanRead() ? fileService.findByFolderId(folder.getId()) : List.of();

        model.addAttribute("link", link);
        model.addAttribute("folder", folder);
        model.addAttribute("files", files);
        model.addAttribute("maxFileSize", configuration.getMaxFileSize());
        model.addAttribute("dropzone", link.isCanUpload());

        return "link/folder";
    }

    @GetMapping("/{token}/download/{fileId}")
    public ResponseEntity<Resource> download(@PathVariable String token, @PathVariable Long fileId, HttpSession session) {
        FolderLink link = requireClaimedLink(token, session);
        if (!link.isCanRead()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Linket giver ikke adgang til at downloade filer");
        }

        FileMetadata file = fileService.findByIdWithFolder(fileId)
                .filter(f -> f.getFolder().getId() == link.getFolder().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Filen findes ikke i mappen"));

        auditLogService.logFileDownloaded(file, "Via 1-gangs link");
        log.info("'{}' downloaded from folder '{}' (id {}, municipality {}) via one-time link {} by {}",
                file.getOriginalName(), link.getFolder().getName(), link.getFolder().getId(), link.getFolder().getMunicipalityCvr(), link.getId(), securityUtil.getName());

        InputStream inputStream = fileService.download(fileId);
        String encodedFileName = URLEncoder.encode(file.getOriginalName(), StandardCharsets.UTF_8).replace("+", "%20");
        String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedFileName)
                .contentType(MediaType.parseMediaType(contentType))
                .contentLength(file.getFileSize())
                .body(new InputStreamResource(inputStream) {
                    @Override
                    public InputStream getInputStream() {
                        return inputStream; // Already open, don't reopen
                    }
                });
    }

    @PostMapping("/{token}/upload")
    public SseEmitter upload(@PathVariable String token, @RequestParam MultipartFile file, HttpSession session) {
        FolderLink link = requireClaimedLink(token, session);
        if (!link.isCanUpload()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Linket giver ikke adgang til at uploade filer");
        }

        Folder folder = link.getFolder();
        if (file.getSize() > configuration.getMaxFileSize()) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE,
                    String.format("Filen er for stor. Maksimum: %d MB", configuration.getMaxFileSize() / (1024 * 1024)));
        }

        if (fileService.getFolderSize(folder.getId()) + file.getSize() > configuration.getMaxFolderSize()) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Ikke nok plads i mappen");
        }

        // captured here - the notification runs on the upload thread, outside this request and transaction
        long folderId = folder.getId();
        String folderName = folder.getName();
        String ownerUuid = folder.getCreatedByUserId();
        String municipalityCvr = folder.getMunicipalityCvr();
        FileUploadStreamer.Uploader uploader = FileUploadStreamer.Uploader.current(securityUtil);

        return fileUploadStreamer.upload(folderId, file, uploader, "Via 1-gangs link",
                metadata -> folderNotificationService.sendFileUploadedViaLinkNotification(
                        folderId, folderName, ownerUuid, municipalityCvr, metadata.getOriginalName(), uploader.userName()));
    }

    private FolderLink requireClaimedLink(String token, HttpSession session) {
        FolderLink link = folderLinkService.findByToken(token).orElse(null);
        if (link == null || !folderLinkService.isClaimedInSession(link, session)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Linket er ikke længere gyldigt");
        }
        return link;
    }

    private String error(Model model, String message) {
        model.addAttribute("message", message);
        return "link/error";
    }
}
