package dk.digitalidentity.os2fildeling.controller.mvc;

import dk.digitalidentity.os2fildeling.dao.audit.AuditLog;
import dk.digitalidentity.os2fildeling.dao.audit.AuditLogOperation;
import dk.digitalidentity.os2fildeling.dao.folder.Folder;
import dk.digitalidentity.os2fildeling.dao.folder.FolderService;
import dk.digitalidentity.os2fildeling.security.RequireAdminOrSuperuserRole;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
@RequireAdminOrSuperuserRole
@RequiredArgsConstructor
@RequestMapping("/admin/audit")
public class AuditLogController {

    private final AuditLogService auditLogService;
    private final FolderService folderService;
    private final SecurityUtil securityUtil;

    @GetMapping
    public String viewAuditLogs(
            @RequestParam(required = false) String operation,
            @RequestParam(required = false) Long folderId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            Model model) {

        AuditLogOperation operationEnum = null;
        if (operation != null && !operation.isEmpty()) {
            try {
                operationEnum = AuditLogOperation.valueOf(operation);
            } catch (IllegalArgumentException _) {
            }
        }

        String municipalityCvr = securityUtil.getCvr();
        List<Folder> folders = municipalityCvr != null ? folderService.findByMunicipalityCvr(municipalityCvr) : List.of();

        Page<AuditLog> logs = auditLogService.search(
                municipalityCvr,
                operationEnum,
                folderId,
                sanitizeSearch(search),
                PageRequest.of(page, size)
        );

        model.addAttribute("logs", logs);
        model.addAttribute("folders", folders);
        model.addAttribute("operations", AuditLogOperation.values());
        model.addAttribute("selectedOperation", operation);
        model.addAttribute("selectedFolderId", folderId);
        model.addAttribute("search", search);
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", logs.getTotalPages());
        model.addAttribute("totalElements", logs.getTotalElements());
        model.addAttribute("size", size);
        model.addAttribute("pageSizes", List.of(25, 50, 100));

        return "admin/audit/index";
    }

    private String sanitizeSearch(String search) {
        if (search == null) {
            return null;
        }
        // Strip characters outside the Basic Multilingual Plane (e.g. emojis)
        // which are unsupported by the utf8 (3-byte) collation used by the database
        return search.codePoints()
                .filter(cp -> cp <= 0xFFFF)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }
}
