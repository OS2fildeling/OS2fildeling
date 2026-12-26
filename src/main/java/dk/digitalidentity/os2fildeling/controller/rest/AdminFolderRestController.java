package dk.digitalidentity.os2fildeling.controller.rest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.controller.rest.dto.LookupResponse;
import dk.digitalidentity.os2fildeling.dao.file.FileMetadata;
import dk.digitalidentity.os2fildeling.dao.file.FileService;
import dk.digitalidentity.os2fildeling.dao.folder.AccessLevel;
import dk.digitalidentity.os2fildeling.dao.folder.Folder;
import dk.digitalidentity.os2fildeling.dao.folder.FolderCprAccess;
import dk.digitalidentity.os2fildeling.dao.folder.FolderCvrAccess;
import dk.digitalidentity.os2fildeling.dao.folder.FolderService;
import dk.digitalidentity.os2fildeling.dao.folder.FolderUserAccess;
import dk.digitalidentity.os2fildeling.dao.folderlink.FolderLink;
import dk.digitalidentity.os2fildeling.dao.folderlink.FolderLinkService;
import dk.digitalidentity.os2fildeling.dao.municipality.Municipality;
import dk.digitalidentity.os2fildeling.dao.municipality.MunicipalityService;
import dk.digitalidentity.os2fildeling.security.RequireAuthorityRole;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.service.FileUploadStreamer;
import dk.digitalidentity.os2fildeling.service.cpr.CprLookupDto;
import dk.digitalidentity.os2fildeling.service.cpr.CprService;
import dk.digitalidentity.os2fildeling.service.cvr.CvrSearchResult;
import dk.digitalidentity.os2fildeling.service.cvr.CvrService;
import dk.digitalidentity.os2fildeling.service.organisation.OrganisationEmployee;
import dk.digitalidentity.os2fildeling.service.organisation.OrganisationService;
import dk.digitalidentity.os2fildeling.util.CprUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequireAuthorityRole
@RequestMapping("/rest/admin/folders")
public class AdminFolderRestController {

    private final FolderService folderService;
    private final FileService fileService;
    private final FolderLinkService folderLinkService;
    private final FileUploadStreamer fileUploadStreamer;
    private final SecurityUtil securityUtil;
    private final FildelingConfiguration configuration;
    private final OrganisationService organisationService;
    private final CprService cprService;
    private final CvrService cvrService;
    private final MunicipalityService municipalityService;

    /**
     * Check if the current user can manage a folder.
     * - Superuser: Can manage folders in their municipality
     * - Administrator / Access: Can only manage folders they created
     */
    private void checkFolderAccess(Long folderId) {
        Folder folder = folderService.findById(folderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mappe ikke fundet"));

        if (securityUtil.isSuperuser()) {
            String municipalityCvr = securityUtil.getCvr();
            if (municipalityCvr != null && municipalityCvr.equals(folder.getMunicipalityCvr())) {
                return;
            }
        } else if (securityUtil.isAdmin() || securityUtil.hasAccessRole()) {
            String userId = securityUtil.getKombitUuid();
            if (userId != null && userId.equals(folder.getCreatedByUserId())) {
                return;
            }
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Du har ikke adgang til denne mappe");
    }

    /**
     * Upload and delete files: users who manage the folder, or colleagues with WRITE (Skrive) user access.
     * Colleagues with READ (Læse) access can only view and download.
     * Superusers are included in the WRITE check too, for folders shared with them from another municipality.
     */
    private void checkFolderWriteAccess(Long folderId) {
        Folder folder = folderService.findById(folderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mappe ikke fundet"));

        String userId = securityUtil.getKombitUuid();
        if (securityUtil.isSuperuser()) {
            String municipalityCvr = securityUtil.getCvr();
            if (municipalityCvr != null && municipalityCvr.equals(folder.getMunicipalityCvr())) {
                return;
            }
            if (userId != null && folderService.hasUserWriteAccess(folderId, userId)) {
                return;
            }
        } else if (securityUtil.isAdmin() || securityUtil.hasAccessRole()) {
            if (userId != null) {
                if (userId.equals(folder.getCreatedByUserId())) {
                    return;
                }
                if (folderService.hasUserWriteAccess(folderId, userId)) {
                    return;
                }
            }
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Du har ikke skriveadgang til denne mappe");
    }

    @PostMapping("/{id}/delete")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        checkFolderAccess(id);
        try {
            fileService.deleteAllInFolder(id);
            folderService.delete(id);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to delete folder", e);
            return ResponseEntity.internalServerError().body(e.getMessage());
        }
    }

    @GetMapping("/cvr-lookup")
    public ResponseEntity<?> lookupCvr(@RequestParam String cvr) {
        if (!cvr.matches("\\d{8}")) {
            return ResponseEntity.badRequest().body("CVR skal være 8 cifre");
        }
        try {
            String name = cvrService.getCompanyName(cvr);
            if (name == null) {
                return ResponseEntity.ok(LookupResponse.notFound());
            }
            return ResponseEntity.ok(LookupResponse.found(name));
        } catch (Exception e) {
            log.warn("CVR lookup failed for: {}", cvr, e);
            return ResponseEntity.ok(LookupResponse.error("Kunne ikke slå CVR op"));
        }
    }

    @GetMapping("/cvr-search")
    public ResponseEntity<List<CvrSearchResult>> searchCvr(@RequestParam String search) {
        List<CvrSearchResult> results = cvrService.searchByName(search);
        return ResponseEntity.ok(results);
    }

    // DataTables AJAX endpoint for CVR access list
    @GetMapping("/{folderId}/cvr-access")
    public Map<String, Object> getCvrAccessList(
            @PathVariable Long folderId,
            @RequestParam(defaultValue = "0") int draw,
            @RequestParam(defaultValue = "0") int start,
            @RequestParam(defaultValue = "10") int length,
            @RequestParam(name = "search[value]", defaultValue = "") String search) {

        checkFolderAccess(folderId);
        Pageable pageable = PageRequest.of(start / length, length, Sort.by("cvr").ascending());
        Page<FolderCvrAccess> page = folderService.getCvrAccessList(folderId, search, pageable);

        List<Map<String, Object>> data = page.getContent().stream().map(access -> {
            Map<String, Object> row = new HashMap<>();
            row.put("cvr", access.getCvr());
            row.put("name", access.getName() != null ? access.getName() : "-");
            row.put("email", access.getEmail() != null ? access.getEmail() : "-");
            row.put("pNummer", access.getPNummer() != null ? access.getPNummer() : "");
            row.put("accessLevel", access.getAccessLevel().name());
            row.put("accessLevelDisplay", access.getAccessLevel().getDisplayName());
            return row;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("draw", draw);
        result.put("recordsTotal", folderService.getCvrAccessCount(folderId));
        result.put("recordsFiltered", page.getTotalElements());
        result.put("data", data);

        return result;
    }

    @PostMapping("/{folderId}/cvr-access")
    public ResponseEntity<?> addCvrAccess(@PathVariable Long folderId,
                                          @RequestParam String cvr,
                                          @RequestParam(defaultValue = "WRITE") AccessLevel accessLevel,
                                          @RequestParam(required = false) String email,
                                          @RequestParam(required = false) String pNummer) {
        checkFolderAccess(folderId);
        try {
            if (!cvr.matches("\\d{8}")) {
                return ResponseEntity.badRequest().body("CVR skal være 8 cifre");
            }
            if (pNummer != null && !pNummer.isBlank() && !pNummer.matches("\\d{10}")) {
                return ResponseEntity.badRequest().body("P-nummer skal være 10 cifre");
            }
            String normalizedPNummer = (pNummer != null && !pNummer.isBlank()) ? pNummer : null;
            folderService.addCvrAccess(folderId, cvr, accessLevel, email, normalizedPNummer);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to add CVR access", e);
            return ResponseEntity.internalServerError().body(e.getMessage());
        }
    }

    @PutMapping("/{folderId}/cvr-access")
    public ResponseEntity<?> updateCvrAccessLevel(@PathVariable Long folderId,
                                                   @RequestParam String cvr,
                                                   @RequestParam AccessLevel accessLevel) {
        checkFolderAccess(folderId);
        try {
            folderService.updateCvrAccessLevel(folderId, cvr, accessLevel);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to update CVR access level", e);
            return ResponseEntity.internalServerError().body(e.getMessage());
        }
    }

    @DeleteMapping("/{folderId}/cvr-access")
    public ResponseEntity<?> removeCvrAccess(@PathVariable Long folderId,
                                             @RequestParam String cvr) {
        checkFolderAccess(folderId);
        try {
            folderService.removeCvrAccess(folderId, cvr);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to remove CVR access", e);
            return ResponseEntity.internalServerError().body(e.getMessage());
        }
    }

    // DataTables AJAX endpoint for CPR access list
    @GetMapping("/{folderId}/cpr-access")
    public Map<String, Object> getCprAccessList(
            @PathVariable Long folderId,
            @RequestParam(defaultValue = "0") int draw,
            @RequestParam(defaultValue = "0") int start,
            @RequestParam(defaultValue = "10") int length,
            @RequestParam(name = "search[value]", defaultValue = "") String search) {

        checkFolderAccess(folderId);
        Pageable pageable = PageRequest.of(start / length, length, Sort.by("cpr").ascending());
        Page<FolderCprAccess> page = folderService.getCprAccessList(folderId, search, pageable);

        List<Map<String, Object>> data = page.getContent().stream().map(access -> {
            Map<String, Object> row = new HashMap<>();
            row.put("cpr", access.getCpr());
            row.put("name", access.getName() != null ? access.getName() : "-");
            return row;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("draw", draw);
        result.put("recordsTotal", folderService.getCprAccessCount(folderId));
        result.put("recordsFiltered", page.getTotalElements());
        result.put("data", data);

        return result;
    }

    @PostMapping("/{folderId}/cpr-access")
    public ResponseEntity<?> addCprAccess(@PathVariable Long folderId,
                                          @RequestParam String cpr,
                                          @RequestParam(required = false) String name) {
        checkFolderAccess(folderId);
        try {
            if (!cpr.matches("\\d{10}")) {
                return ResponseEntity.badRequest().body("CPR skal være 10 cifre");
            }
            if (name == null || name.isBlank()) {
                return ResponseEntity.badRequest().body("Navn er påkrævet - slå CPR nummeret op først");
            }
            folderService.addCprAccess(folderId, cpr, name);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to add CPR access", e);
            return ResponseEntity.internalServerError().body(e.getMessage());
        }
    }

    @DeleteMapping("/{folderId}/cpr-access")
    public ResponseEntity<?> removeCprAccess(@PathVariable Long folderId,
                                             @RequestParam String cpr) {
        checkFolderAccess(folderId);
        try {
            folderService.removeCprAccess(folderId, cpr);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to remove CPR access", e);
            return ResponseEntity.internalServerError().body(e.getMessage());
        }
    }

    @GetMapping("/cpr-lookup")
    public ResponseEntity<?> lookupCpr(@RequestParam String cpr) {
        if (!cpr.matches("\\d{10}")) {
            return ResponseEntity.badRequest().body("CPR skal være 10 cifre");
        }
        try {
            CprLookupDto result = cprService.cprLookup(cpr);
            if (result == null) {
                return ResponseEntity.ok(LookupResponse.notFound());
            }
            String fullName = result.getName();
            if (result.getSurname() != null && !result.getSurname().isBlank()) {
                fullName = fullName + " " + result.getSurname();
            }
            return ResponseEntity.ok(LookupResponse.found(fullName));
        } catch (Exception e) {
            log.warn("CPR lookup failed for: {}", CprUtil.mask(cpr), e);
            return ResponseEntity.ok(LookupResponse.error("Kunne ikke slå CPR op"));
        }
    }

    // ========== Employee Search (FK Organisation) ==========

    /**
     * @param municipalityCvr municipality to search in - defaults to the user's own; any connected municipality is allowed
     */
    @GetMapping("/search-employees")
    public ResponseEntity<List<OrganisationEmployee>> searchEmployees(@RequestParam String search,
                                                                      @RequestParam(required = false) String municipalityCvr) {
        String cvr = StringUtils.hasText(municipalityCvr) ? municipalityCvr : securityUtil.getCvr();
        Municipality municipality = municipalityService.findByCvr(cvr);
        if (municipality == null || municipality.isDisabled()) {
            return ResponseEntity.badRequest().build();
        }

        List<OrganisationEmployee> employees = organisationService.searchEmployees(cvr, search);
        return ResponseEntity.ok(employees);
    }

    // ========== User (Colleague) Access Endpoints ==========

    @GetMapping("/{folderId}/user-access")
    public Map<String, Object> getUserAccessList(
            @PathVariable Long folderId,
            @RequestParam(defaultValue = "0") int draw,
            @RequestParam(defaultValue = "0") int start,
            @RequestParam(defaultValue = "10") int length,
            @RequestParam(name = "search[value]", defaultValue = "") String search) {

        checkFolderAccess(folderId);
        Pageable pageable = PageRequest.of(start / length, length, Sort.by("userName").ascending());
        Page<FolderUserAccess> page = folderService.getUserAccessList(folderId, search, pageable);

        List<Map<String, Object>> data = page.getContent().stream().map(access -> {
            Map<String, Object> row = new HashMap<>();
            row.put("userId", access.getUserId());
            row.put("userName", access.getUserName() != null ? access.getUserName() : "-");
            String municipalityName = folderService.getMunicipalityName(access.getUserCvr());
            row.put("municipalityName", municipalityName != null ? municipalityName : "-");
            row.put("accessLevel", access.getAccessLevel().name());
            row.put("accessLevelDisplay", access.getAccessLevel().getDisplayName());
            return row;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("draw", draw);
        result.put("recordsTotal", folderService.getUserAccessCount(folderId));
        result.put("recordsFiltered", page.getTotalElements());
        result.put("data", data);

        return result;
    }

    /**
     * @param userCvr municipality the employee belongs to - defaults to the user's own municipality
     */
    @PostMapping("/{folderId}/user-access")
    public ResponseEntity<?> addUserAccess(@PathVariable Long folderId,
                                           @RequestParam String userId,
                                           @RequestParam(required = false) String userCvr,
                                           @RequestParam(defaultValue = "WRITE") AccessLevel accessLevel) {
        checkFolderAccess(folderId);
        try {
            String currentUserId = securityUtil.getKombitUuid();
            if (currentUserId != null && currentUserId.equals(userId)) {
                return ResponseEntity.badRequest().body("Du kan ikke dele med dig selv");
            }
            folderService.addUserAccess(folderId, userId, StringUtils.hasText(userCvr) ? userCvr : securityUtil.getCvr(), accessLevel);
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            log.error("Failed to add user access", e);
            return ResponseEntity.internalServerError().body(e.getMessage());
        }
    }

    @PutMapping("/{folderId}/user-access")
    public ResponseEntity<?> updateUserAccessLevel(@PathVariable Long folderId,
                                                    @RequestParam String userId,
                                                    @RequestParam AccessLevel accessLevel) {
        checkFolderAccess(folderId);
        try {
            folderService.updateUserAccessLevel(folderId, userId, accessLevel);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to update user access level", e);
            return ResponseEntity.internalServerError().body(e.getMessage());
        }
    }

    @DeleteMapping("/{folderId}/user-access")
    public ResponseEntity<?> removeUserAccess(@PathVariable Long folderId,
                                              @RequestParam String userId) {
        checkFolderAccess(folderId);
        try {
            folderService.removeUserAccess(folderId, userId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to remove user access", e);
            return ResponseEntity.internalServerError().body(e.getMessage());
        }
    }

    // ========== File Management Endpoints ==========

    @PostMapping("/{folderId}/files/upload")
    public SseEmitter uploadFile(@PathVariable Long folderId, @RequestParam MultipartFile file) {
        checkFolderWriteAccess(folderId);

        if (file.getSize() > configuration.getMaxFileSize()) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Filen er for stor. Maksimum: 500 MB");
        }

        long currentFolderSize = fileService.getFolderSize(folderId);
        if (currentFolderSize + file.getSize() > configuration.getMaxFolderSize()) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Ikke nok plads i mappen. Maksimum: 50 GB");
        }

        return fileUploadStreamer.upload(folderId, file, FileUploadStreamer.Uploader.current(securityUtil));
    }

    @DeleteMapping("/{folderId}/files/{fileId}")
    public ResponseEntity<?> deleteFile(@PathVariable Long folderId, @PathVariable Long fileId) {
        checkFolderWriteAccess(folderId);

        FileMetadata file = fileService.findById(fileId).orElse(null);
        if (file == null) {
            return ResponseEntity.notFound().build();
        }

        // Verify file belongs to the folder
        if (file.getFolder().getId() != folderId) {
            return ResponseEntity.badRequest().body("File does not belong to this folder");
        }

        try {
            fileService.delete(fileId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("File deletion failed", e);
            return ResponseEntity.internalServerError().body("Delete failed: " + e.getMessage());
        }
    }

    // ========== One-time Folder Link Endpoints ==========

    @GetMapping("/{folderId}/links")
    public List<Map<String, Object>> listLinks(@PathVariable Long folderId) {
        checkFolderAccess(folderId);

        return folderLinkService.findActiveByFolder(folderId).stream()
                .map(this::toLinkDto)
                .toList();
    }

    @PostMapping("/{folderId}/links")
    public ResponseEntity<?> createLink(@PathVariable Long folderId,
                                        @RequestParam(defaultValue = "true") boolean canRead,
                                        @RequestParam(defaultValue = "false") boolean canUpload) {
        checkFolderAccess(folderId);

        if (!canRead && !canUpload) {
            return ResponseEntity.badRequest().body("Vælg mindst én adgang (læse eller upload)");
        }

        Folder folder = folderService.findById(folderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mappe ikke fundet"));

        FolderLink link = folderLinkService.create(folder, canRead, canUpload);
        return ResponseEntity.ok(toLinkDto(link));
    }

    @DeleteMapping("/{folderId}/links/{linkId}")
    public ResponseEntity<?> deleteLink(@PathVariable Long folderId, @PathVariable Long linkId) {
        checkFolderAccess(folderId);

        if (!folderLinkService.delete(folderId, linkId)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().build();
    }

    private String linkBaseUrl() {
        String baseUrl = configuration.getBaseUrl();
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    private Map<String, Object> toLinkDto(FolderLink link) {
        Map<String, Object> dto = new HashMap<>();
        dto.put("id", link.getId());
        dto.put("url", linkBaseUrl() + "/link/" + link.getToken());
        dto.put("canRead", link.isCanRead());
        dto.put("canUpload", link.isCanUpload());
        dto.put("permissions", link.getPermissionsDisplayName());
        dto.put("createdAt", link.getCreatedAt());
        dto.put("createdByName", link.getCreatedByName());
        dto.put("expiresAt", link.getExpiresAt());
        dto.put("used", link.isUsed());
        dto.put("usedAt", link.getUsedAt());
        dto.put("usedByName", link.getUsedByName());
        return dto;
    }
}
