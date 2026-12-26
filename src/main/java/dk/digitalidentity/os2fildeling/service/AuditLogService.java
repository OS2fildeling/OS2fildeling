package dk.digitalidentity.os2fildeling.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import dk.digitalidentity.os2fildeling.dao.audit.AuditLog;
import dk.digitalidentity.os2fildeling.dao.audit.AuditLogDao;
import dk.digitalidentity.os2fildeling.dao.audit.AuditLogOperation;
import dk.digitalidentity.os2fildeling.dao.audit.AuditLogUserType;
import dk.digitalidentity.os2fildeling.dao.file.FileMetadata;
import dk.digitalidentity.os2fildeling.dao.folder.AccessLevel;
import dk.digitalidentity.os2fildeling.dao.folder.Folder;
import dk.digitalidentity.os2fildeling.dao.folderlink.FolderLink;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.util.FileSizeUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogDao auditLogDao;
    private final SecurityUtil securityUtil;

    public Page<AuditLog> search(String municipalityCvr, AuditLogOperation operation, Long folderId, String search, Pageable pageable) {
        return auditLogDao.search(municipalityCvr, operation, folderId, search, pageable);
    }

    // Folder operations
    public void logFolderCreated(Folder folder) {
        AuditLog log = createBaseLog(AuditLogOperation.FOLDER_CREATED);
        setFolderFields(log, folder);

        save(log);
    }

    public void logFolderUpdated(Folder folder) {
        AuditLog log = createBaseLog(AuditLogOperation.FOLDER_UPDATED);
        setFolderFields(log, folder);
        save(log);
    }

    public void logFolderDeleted(Long folderId, String folderName) {
        AuditLog log = createBaseLog(AuditLogOperation.FOLDER_DELETED);
        log.setFolderId(folderId);
        log.setFolderName(folderName);
        save(log);
    }

    // Runs from the cleanup job - no logged-in user, so it is logged as System on the folder's municipality
    public void logFolderAutoDeleted(Folder folder) {
        AuditLog log = new AuditLog(AuditLogOperation.FOLDER_AUTO_DELETED);
        log.setPerformedByUserName("System");
        log.setPerformedByUserType(AuditLogUserType.SYSTEM);
        log.setPerformedByCvr(folder.getMunicipalityCvr());
        setFolderFields(log, folder);
        log.setDetails("Automatisk slettet, da den sidste fil blev slettet efter udløb af opbevaringsperioden");
        save(log);
    }

    // File operations
    //
    // Unlike the other log* methods, this cannot use createBaseLog(): the actual upload
    // (and this call) runs on the uploadExecutor thread pool, which does not inherit the
    // request's SecurityContext or RequestAttributes, so securityUtil/RequestContextHolder
    // lookups would silently return null here. The caller must capture the acting user's
    // details on the request thread and pass them in explicitly.
    public void logFileUploaded(FileMetadata file, String performedByUserId, String performedByUserName,
            String performedByCvr, AuditLogUserType performedByUserType, String ipAddress) {
        logFileUploaded(file, performedByUserId, performedByUserName, performedByCvr, performedByUserType, ipAddress, null);
    }

    /** extraDetails is appended to the details column, e.g. to note that the upload came through a one-time link */
    public void logFileUploaded(FileMetadata file, String performedByUserId, String performedByUserName,
            String performedByCvr, AuditLogUserType performedByUserType, String ipAddress, String extraDetails) {
        AuditLog log = new AuditLog(AuditLogOperation.FILE_UPLOADED);
        log.setPerformedByUserId(performedByUserId);
        log.setPerformedByUserName(performedByUserName != null ? performedByUserName : "Ukendt");
        log.setPerformedByCvr(performedByCvr);
        log.setPerformedByUserType(performedByUserType);
        log.setIpAddress(ipAddress);
        setFolderFields(log, file.getFolder());
        log.setFileId(file.getId());
        log.setFileName(file.getOriginalName());
        log.setDetails("Size: " + formatFileSize(file.getFileSize()) + (extraDetails != null ? ", " + extraDetails : ""));
        save(log);
    }

    public void logFileDownloaded(FileMetadata file) {
        logFileDownloaded(file, null);
    }

    /** extraDetails is appended to the details column, e.g. to note that the download came through a one-time link */
    public void logFileDownloaded(FileMetadata file, String extraDetails) {
        AuditLog log = createBaseLog(AuditLogOperation.FILE_DOWNLOADED);
        setFolderFields(log, file.getFolder());
        log.setFileId(file.getId());
        log.setFileName(file.getOriginalName());
        StringBuilder details = new StringBuilder();
        if (securityUtil.isCitizen()) {
            details.append("Borger: ").append(securityUtil.getName());
        }
        if (extraDetails != null) {
            if (!details.isEmpty()) {
                details.append(", ");
            }
            details.append(extraDetails);
        }
        if (!details.isEmpty()) {
            log.setDetails(details.toString());
        }
        save(log);
    }

    public void logFileDeleted(FileMetadata file) {
        AuditLog log = createBaseLog(AuditLogOperation.FILE_DELETED);
        setFolderFields(log, file.getFolder());
        log.setFileId(file.getId());
        log.setFileName(file.getOriginalName());
        save(log);
    }

    public void logFileAutoDeleted(FileMetadata file) {
        AuditLog log = new AuditLog(AuditLogOperation.FILE_AUTO_DELETED);
        log.setPerformedByUserName("System");
        log.setPerformedByUserType(AuditLogUserType.SYSTEM);
        log.setPerformedByCvr(file.getFolder().getMunicipalityCvr());
        setFolderFields(log, file.getFolder());
        log.setFileId(file.getId());
        log.setFileName(file.getOriginalName());
        log.setDetails("Automatisk slettet efter udløb af opbevaringsperiode");
        save(log);
    }

    // Access operations
    public void logCvrAccessGranted(Folder folder, String cvr, String cvrName) {
        logCvrAccessGranted(folder, cvr, cvrName, null);
    }

    public void logCvrAccessGranted(Folder folder, String cvr, String cvrName, AccessLevel accessLevel) {
        logCvrAccessGranted(folder, cvr, cvrName, accessLevel, null);
    }

    public void logCvrAccessGranted(Folder folder, String cvr, String cvrName, AccessLevel accessLevel, String pNummer) {
        AuditLog log = createBaseLog(AuditLogOperation.CVR_ACCESS_GRANTED);
        setFolderFields(log, folder);
        log.setTargetCvr(cvr);
        log.setTargetCvrName(cvrName);
        StringBuilder details = new StringBuilder();
        if (accessLevel != null) {
            details.append("Adgangsniveau: ").append(accessLevel.getDisplayName());
        }
        if (pNummer != null && !pNummer.isBlank()) {
            if (!details.isEmpty()) {
                details.append(", ");
            }
            details.append("P-nummer: ").append(pNummer);
        }
        if (!details.isEmpty()) {
            log.setDetails(details.toString());
        }
        save(log);
    }

    public void logCvrAccessRevoked(Folder folder, String cvr) {
        AuditLog log = createBaseLog(AuditLogOperation.CVR_ACCESS_REVOKED);
        setFolderFields(log, folder);
        log.setTargetCvr(cvr);
        save(log);
    }

    public void logCvrAccessUpdated(Folder folder, String cvr, AccessLevel oldLevel, AccessLevel newLevel) {
        AuditLog log = createBaseLog(AuditLogOperation.CVR_ACCESS_UPDATED);
        setFolderFields(log, folder);
        log.setTargetCvr(cvr);
        log.setDetails("Adgangsniveau ændret fra " + oldLevel.getDisplayName() + " til " + newLevel.getDisplayName());
        save(log);
    }

    // CPR access operations
    public void logCprAccessGranted(Folder folder, String cpr, String cprName) {
        AuditLog log = createBaseLog(AuditLogOperation.CPR_ACCESS_GRANTED);
        setFolderFields(log, folder);
        log.setTargetCpr(cpr);
        log.setTargetCprName(cprName);
        log.setDetails("Adgangsniveau: Læse (kun læseadgang for CPR)");
        save(log);
    }

    public void logCprAccessRevoked(Folder folder, String cpr) {
        AuditLog log = createBaseLog(AuditLogOperation.CPR_ACCESS_REVOKED);
        setFolderFields(log, folder);
        log.setTargetCpr(cpr);
        save(log);
    }

    // User access operations (colleague sharing)
    public void logUserAccessGranted(Folder folder, String userId, String userName, String municipalityName, AccessLevel accessLevel) {
        AuditLog log = createBaseLog(AuditLogOperation.USER_ACCESS_GRANTED);
        setFolderFields(log, folder);
        log.setDetails("Bruger: " + describeUser(userId, userName, municipalityName) + ", Adgangsniveau: " + accessLevel.getDisplayName());
        save(log);
    }

    public void logUserAccessRevoked(Folder folder, String userId, String userName, String municipalityName) {
        AuditLog log = createBaseLog(AuditLogOperation.USER_ACCESS_REVOKED);
        setFolderFields(log, folder);
        log.setDetails("Bruger: " + describeUser(userId, userName, municipalityName));
        save(log);
    }

    private String describeUser(String userId, String userName, String municipalityName) {
        String user = userName != null ? userName : userId;
        return municipalityName != null ? user + " (" + municipalityName + ")" : user;
    }

    public void logUserAccessUpdated(Folder folder, String userId, AccessLevel oldLevel, AccessLevel newLevel) {
        AuditLog log = createBaseLog(AuditLogOperation.USER_ACCESS_UPDATED);
        setFolderFields(log, folder);
        log.setDetails("Bruger: " + userId + ", Adgangsniveau ændret fra " + oldLevel.getDisplayName() + " til " + newLevel.getDisplayName());
        save(log);
    }

    // One-time folder link operations
    public void logFolderLinkCreated(FolderLink link) {
        AuditLog log = createBaseLog(AuditLogOperation.FOLDER_LINK_CREATED);
        setFolderFields(log, link.getFolder());
        log.setDetails("Adgang: " + link.getPermissionsDisplayName() + ", Udløber: " + link.getExpiresAt().toLocalDate());
        save(log);
    }

    public void logFolderLinkUsed(FolderLink link) {
        AuditLog log = createBaseLog(AuditLogOperation.FOLDER_LINK_USED);
        setFolderFields(log, link.getFolder());
        log.setDetails("Adgang: " + link.getPermissionsDisplayName());
        save(log);
    }

    public void logFolderLinkDeleted(FolderLink link) {
        AuditLog log = createBaseLog(AuditLogOperation.FOLDER_LINK_DELETED);
        setFolderFields(log, link.getFolder());
        log.setDetails("Adgang: " + link.getPermissionsDisplayName() + (link.isUsed() ? ", Brugt af: " + link.getUsedByName() : ", Ikke brugt"));
        save(log);
    }

    // E-boks operations
    public void logEboksSent(String cpr, String cvr, String subject) {
        AuditLog log = new AuditLog(AuditLogOperation.EBOKS_SENT);
        log.setPerformedByUserName("System");
        log.setPerformedByUserType(AuditLogUserType.SYSTEM);
        log.setPerformedByCvr(cvr);
        log.setMunicipalityCvr(cvr);
        log.setTargetCpr(cpr);
        log.setDetails("Emne: " + subject);
        save(log);
    }

    private void setFolderFields(AuditLog log, Folder folder) {
        log.setFolderId(folder.getId());
        log.setFolderName(folder.getName());
        if (folder.getMunicipalityCvr() != null) {
            log.setMunicipalityCvr(folder.getMunicipalityCvr());
        }
    }

    private AuditLog createBaseLog(AuditLogOperation operation) {
        AuditLog log = new AuditLog(operation);

        String userId = securityUtil.getAuditUserId();
        String name = securityUtil.getName();
        String cvr = securityUtil.getCvr();

        log.setPerformedByUserId(userId);
        log.setPerformedByUserName(name != null ? name : "Ukendt");
        log.setPerformedByCvr(cvr);
        log.setMunicipalityCvr(cvr);
        if (securityUtil.isCitizen()) {
            log.setPerformedByUserType(AuditLogUserType.BORGER);
        } else if (securityUtil.isCompany()) {
            log.setPerformedByUserType(AuditLogUserType.VIRKSOMHED);
        } else if (securityUtil.isAuthority()) {
            log.setPerformedByUserType(AuditLogUserType.MYNDIGHED);
        }

        log.setIpAddress(securityUtil.getUserIP());
        return log;
    }

    private void save(AuditLog auditLog) {
        try {
            auditLogDao.save(auditLog);
        } catch (Exception e) {
            log.error("Failed to save audit log: {}", auditLog.getOperation(), e);
        }
    }

    private String formatFileSize(long bytes) {
        return FileSizeUtil.format(bytes);
    }
}
