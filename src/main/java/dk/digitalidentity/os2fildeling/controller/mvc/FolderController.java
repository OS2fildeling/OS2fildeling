package dk.digitalidentity.os2fildeling.controller.mvc;

import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.file.FileMetadata;
import dk.digitalidentity.os2fildeling.dao.file.FileService;
import dk.digitalidentity.os2fildeling.dao.folder.AccessLevel;
import dk.digitalidentity.os2fildeling.dao.folder.Folder;
import dk.digitalidentity.os2fildeling.dao.folder.FolderService;
import dk.digitalidentity.os2fildeling.security.RequireAnyRole;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.service.AuditLogService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequireAnyRole
@RequiredArgsConstructor
@RequestMapping("/folders")
public class FolderController {

    private final SecurityUtil securityUtil;
    private final FolderService folderService;
    private final FileService fileService;
    private final AuditLogService auditLogService;
	private final FildelingConfiguration configuration;

    @GetMapping
    public String listFolders(Model model) {
        System.out.println("CVR:" + securityUtil.getCvr());
        System.out.println("CPR:" + securityUtil.getCpr());
        System.out.println("UserID:" + securityUtil.getUserId());
        System.out.println("Name:" + securityUtil.getName());
        System.out.println("IP:" + securityUtil.getUserIP());
        System.out.println("UUID:" + securityUtil.getKombitUuid());
        System.out.println("PNumber:" + securityUtil.getPNummer());
        System.out.println("IsAuthority:" + (securityUtil.isAuthority() ? "Yes" : "No"));
        System.out.println("Role:" + (securityUtil.isCompany() ? "Company Type" : (securityUtil.isCitizen() ? "Citizen Type" : "NO TYPE!")));
        
        List<Folder> folders = getAccessibleFolders();

        model.addAttribute("folders", folders);
        model.addAttribute("datatables", true);
        model.addAttribute("paging", true);
        model.addAttribute("autoLoad", true);

        return "folders/index";
    }

    private List<Folder> getAccessibleFolders() {
        Set<Long> seenIds = new HashSet<>();
        List<Folder> folders = new ArrayList<>();

        // Add folders accessible by CVR (considering P-nummer restriction)
        String cvr = securityUtil.getCvr();
        String pNummer = securityUtil.getPNummer();
        if (cvr != null) {
            for (Folder folder : folderService.findAccessibleFoldersByCvr(cvr, pNummer)) {
                if (seenIds.add(folder.getId())) {
                    folders.add(folder);
                }
            }
        }

        // Add folders accessible by CPR
        String cpr = securityUtil.getCpr();
        if (cpr != null) {
            for (Folder folder : folderService.findAccessibleFoldersByCpr(cpr)) {
                if (seenIds.add(folder.getId())) {
                    folders.add(folder);
                }
            }
        }

        // TODO we might want to sort the folders by creation date
        folders.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return folders;
    }

    private boolean hasAnyAccess(Long folderId) {
        String cvr = securityUtil.getCvr();
        String pNummer = securityUtil.getPNummer();
        String cpr = securityUtil.getCpr();
        return (cvr != null && folderService.hasAccess(folderId, cvr, pNummer))
                || (cpr != null && folderService.hasCprAccess(folderId, cpr));
    }

    @GetMapping("/{folderId}")
    public String viewFolder(@PathVariable Long folderId, Model model) {
        if (!hasAnyAccess(folderId)) {
            return "redirect:/folders?error=access_denied";
        }

        Folder folder = folderService.findById(folderId)
                .orElseThrow(() -> new IllegalArgumentException("Folder not found"));

        List<FileMetadata> files = fileService.findByFolderId(folderId);
        List<Folder> folders = getAccessibleFolders();
        long folderSize = fileService.getFolderSize(folderId);

        // Determine permissions based on access level and admin status
        // CPR access is always READ-only
        boolean isAdmin = securityUtil.isAdmin();
        String cvr = securityUtil.getCvr();
        String pNummer = securityUtil.getPNummer();

        boolean hasCvrAccess = cvr != null && folderService.hasAccess(folderId, cvr, pNummer);

        // CPR users always have READ-only access
        AccessLevel accessLevel = null;
        if (hasCvrAccess) {
            accessLevel = folderService.getAccessLevel(folderId, cvr, pNummer);
        }

        // Can upload if admin OR has CVR WRITE access (CPR users cannot upload)
        boolean canUpload = isAdmin || (hasCvrAccess && accessLevel == AccessLevel.WRITE);
        boolean canDelete = isAdmin;

        model.addAttribute("folder", folder);
        model.addAttribute("files", files);
        model.addAttribute("folders", folders);
        model.addAttribute("folderSize", folderSize);
        model.addAttribute("maxFolderSize", configuration.getMaxFolderSize());
        model.addAttribute("maxFileSize", configuration.getMaxFileSize());
        model.addAttribute("canUpload", canUpload);
        model.addAttribute("canDelete", canDelete);
        model.addAttribute("datatables", true);
        model.addAttribute("paging", true);
        model.addAttribute("autoLoad", true);
        model.addAttribute("dropzone", canUpload);

        return "folders/view";
    }

    @Transactional
    @GetMapping("/download/{fileId}")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long fileId) {
        FileMetadata file = fileService.findByIdWithFolder(fileId)
            .orElseThrow(() -> new IllegalArgumentException("File not found"));
        if (!hasAnyAccess(file.getFolder().getId())) {
            return ResponseEntity.status(403).build();
        }

        auditLogService.logFileDownloaded(file);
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
}
