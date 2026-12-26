package dk.digitalidentity.os2fildeling.controller.mvc;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.file.FileMetadata;
import dk.digitalidentity.os2fildeling.dao.file.FileService;
import dk.digitalidentity.os2fildeling.dao.folder.AccessLevel;
import dk.digitalidentity.os2fildeling.dao.folder.Folder;
import dk.digitalidentity.os2fildeling.dao.folder.FolderService;
import dk.digitalidentity.os2fildeling.dao.municipality.MunicipalityService;
import dk.digitalidentity.os2fildeling.security.RequireAuthorityRole;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.transaction.Transactional;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Controller
@RequiredArgsConstructor
@RequireAuthorityRole
@RequestMapping("/admin/folders")
public class AdminFolderController {

    private final FolderService folderService;
    private final FileService fileService;
    private final SecurityUtil securityUtil;
    private final AuditLogService auditLogService;
    private final FildelingConfiguration configuration;
    private final MunicipalityService municipalityService;

    @GetMapping
    public String listFolders(Model model) {
        log.debug("CVR:" + securityUtil.getCvr());
        log.debug("CPR:" + securityUtil.getCpr());
        log.debug("UserID:" + securityUtil.getUserId());
        log.debug("Name:" + securityUtil.getName());
        log.debug("IP:" + securityUtil.getUserIP());
        log.debug("UUID:" + securityUtil.getKombitUuid());
        log.debug("IsAuthority:" + (securityUtil.isAuthority() ? "Yes" : "No"));
        log.debug("Role:" + (securityUtil.isAdmin() ? "Admin" : (securityUtil.isSuperuser() ? "SuperUser" : (securityUtil.hasAccessRole() ? "Access" : "NO ROLES!"))));

        List<Folder> folders = getAccessibleFolders();

        model.addAttribute("folders", folders);
        model.addAttribute("datatables", true);
        model.addAttribute("paging", true);
        model.addAttribute("autoLoad", true);

        return "admin/folders/index";
    }

    /**
     * Get folders based on the user's role:
     * - Superuser: All folders in their municipality
     * - Administrator / Access: Folders they created + folders shared with them via user-access
     */
    private List<Folder> getAccessibleFolders() {
        if (securityUtil.isSuperuser()) {
            String municipalityCvr = securityUtil.getCvr();
            if (municipalityCvr != null) {
                // own municipality's folders + folders shared with the superuser (possibly from other municipalities)
                Set<Long> seenIds = new HashSet<>();
                List<Folder> folders = new ArrayList<>();
                for (Folder folder : folderService.findByMunicipalityCvr(municipalityCvr)) {
                    if (seenIds.add(folder.getId())) {
                        folders.add(folder);
                    }
                }
                String userId = securityUtil.getKombitUuid();
                if (userId != null) {
                    for (Folder folder : folderService.findAccessibleFoldersByUserId(userId)) {
                        if (seenIds.add(folder.getId())) {
                            folders.add(folder);
                        }
                    }
                }
                folders.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                return folders;
            }
            return List.of();
        } else if (securityUtil.isAdmin() || securityUtil.hasAccessRole()) {
            String userId = securityUtil.getKombitUuid();
            if (userId != null) {
                Set<Long> seenIds = new HashSet<>();
                List<Folder> folders = new ArrayList<>();
                for (Folder folder : folderService.findByCreatedByUserId(userId)) {
                    if (seenIds.add(folder.getId())) {
                        folders.add(folder);
                    }
                }
                for (Folder folder : folderService.findAccessibleFoldersByUserId(userId)) {
                    if (seenIds.add(folder.getId())) {
                        folders.add(folder);
                    }
                }
                folders.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                return folders;
            }
            return List.of();
        }
        return List.of();
    }

    /**
     * Check if the current user can manage (edit/delete) a folder.
     * - Superuser: Can manage folders in their municipality
     * - Administrator / Access: Can only manage folders they created
     */
    private boolean canManageFolder(Folder folder) {
        if (securityUtil.isSuperuser()) {
            String municipalityCvr = securityUtil.getCvr();
            return municipalityCvr != null && municipalityCvr.equals(folder.getMunicipalityCvr());
        } else if (securityUtil.isAdmin() || securityUtil.hasAccessRole()) {
            String userId = securityUtil.getKombitUuid();
            return userId != null && userId.equals(folder.getCreatedByUserId());
        }
        return false;
    }

    /**
     * Check if the current user can view a folder (view files, upload if WRITE).
     * Returns true if canManageFolder() OR if the user has user-access to the folder.
     */
    private boolean canViewFolder(Folder folder) {
        if (canManageFolder(folder)) {
            return true;
        }
        // folders shared with the user - for every role, and across municipalities
        if (securityUtil.isSuperuser() || securityUtil.isAdmin() || securityUtil.hasAccessRole()) {
            String userId = securityUtil.getKombitUuid();
            return userId != null && folderService.hasUserAccess(folder.getId(), userId);
        }
        return false;
    }

    /**
     * Check if the current user can upload and delete files in a folder:
     * canManageFolder() OR WRITE (Skrive) user access. READ (Læse) colleagues can only view and download.
     * Superusers are included in the WRITE check too, for folders shared with them from another municipality.
     */
    private boolean canWriteFolder(Folder folder) {
        if (canManageFolder(folder)) {
            return true;
        }
        if (securityUtil.isSuperuser() || securityUtil.isAdmin() || securityUtil.hasAccessRole()) {
            String userId = securityUtil.getKombitUuid();
            return userId != null && folderService.hasUserWriteAccess(folder.getId(), userId);
        }
        return false;
    }

    @GetMapping("/create")
    public String createForm(Model model) {
        model.addAttribute("folder", new Folder());
        return "admin/folders/form";
    }

    @PostMapping("/create")
    public String create(@RequestParam String name,
                         @RequestParam(required = false) String description,
                         RedirectAttributes redirectAttributes) {
        try {
            String createdByUserId = securityUtil.getKombitUuid();
            String municipalityCvr = securityUtil.getCvr();
            folderService.create(name, description, createdByUserId, municipalityCvr);
            redirectAttributes.addFlashAttribute("success", "Mappe oprettet");
        } catch (Exception e) {
            log.error("Failed to create folder", e);
            redirectAttributes.addFlashAttribute("error", "Kunne ikke oprette mappe: " + e.getMessage());
        }
        return "redirect:/admin/folders";
    }

    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model) {
        Folder folder = folderService.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Folder not found"));

        // Check if user can at least view this folder
        if (!canViewFolder(folder)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Du har ikke adgang til denne mappe");
        }

        boolean canManage = canManageFolder(folder);

        // Convert AccessLevel enum to list of maps for JavaScript
        List<Map<String, String>> accessLevelsForJs = Arrays.stream(AccessLevel.values())
                .map(level -> Map.of("name", level.name(), "displayName", level.getDisplayName()))
                .toList();

        // File management data
        List<FileMetadata> files = fileService.findByFolderId(id);
        long folderSize = fileService.getFolderSize(id);

        model.addAttribute("folder", folder);
        model.addAttribute("canManage", canManage);
        model.addAttribute("canWrite", canWriteFolder(folder));
        model.addAttribute("accessLevels", AccessLevel.values());
        model.addAttribute("accessLevelsJson", accessLevelsForJs);
        model.addAttribute("files", files);
        model.addAttribute("folderSize", folderSize);
        model.addAttribute("maxFolderSize", configuration.getMaxFolderSize());
        model.addAttribute("maxFileSize", configuration.getMaxFileSize());
        model.addAttribute("organisationEnabled", configuration.getOrganisation().isEnabled());
        model.addAttribute("linkExpirationDays", configuration.getFolderLinkExpirationDays());
        model.addAttribute("municipalities", municipalityService.findAll().stream()
                .filter(m -> !m.isDisabled())
                .sorted((a, b) -> a.getName().compareToIgnoreCase(b.getName()))
                .toList());
        model.addAttribute("ownMunicipalityCvr", securityUtil.getCvr());

        return "admin/folders/edit";
    }

    @PostMapping("/edit/{id}")
    public String update(@PathVariable Long id,
                         @RequestParam String name,
                         @RequestParam(required = false) String description,
                         @RequestParam(defaultValue = "false") boolean autoDelete,
                         RedirectAttributes redirectAttributes) {
        Folder folder = folderService.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Folder not found"));

        // Check if user can manage this folder
        if (!canManageFolder(folder)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Du har ikke adgang til denne mappe");
        }

        try {
            folderService.update(id, name, description, autoDelete);
            redirectAttributes.addFlashAttribute("success", "Mappe opdateret");
        } catch (Exception e) {
            log.error("Failed to update folder", e);
            redirectAttributes.addFlashAttribute("error", "Kunne ikke opdatere mappe: " + e.getMessage());
        }
        return "redirect:/admin/folders/edit/" + id;
    }

    @Transactional
    @GetMapping("/download/{fileId}")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long fileId) {
        FileMetadata file = fileService.findById(fileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));

        // Check if user can view the folder containing this file
        Folder folder = file.getFolder();
        if (!canViewFolder(folder)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Du har ikke adgang til denne fil");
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
                        return inputStream;
                    }
                });
    }
}
