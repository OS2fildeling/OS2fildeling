package dk.digitalidentity.os2fildeling.dao.folder;

import dk.digitalidentity.os2fildeling.dao.municipality.Municipality;
import dk.digitalidentity.os2fildeling.dao.municipality.MunicipalityService;
import dk.digitalidentity.os2fildeling.dao.user.User;
import dk.digitalidentity.os2fildeling.dao.user.UserService;
import dk.digitalidentity.os2fildeling.service.AuditLogService;
import dk.digitalidentity.os2fildeling.service.FolderNotificationService;
import dk.digitalidentity.os2fildeling.service.cvr.CvrService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FolderService {

    private final FolderDao folderDao;
    private final FolderCvrAccessDao folderCvrAccessDao;
    private final FolderCprAccessDao folderCprAccessDao;
    private final FolderUserAccessDao folderUserAccessDao;
    private final CvrService cvrApiService;
    private final AuditLogService auditLogService;
    private final FolderNotificationService folderNotificationService;
    private final UserService userService;
    private final MunicipalityService municipalityService;

    public List<Folder> findAll() {
        return folderDao.findByDisabledFalseOrderByNameAsc();
    }

    public Optional<Folder> findById(Long id) {
        return folderDao.findById(id);
    }

    public List<Folder> findAccessibleFoldersByCvr(String cvr, String pNummer) {
        return folderDao.findAccessibleFoldersByCvr(cvr, pNummer);
    }

    public boolean hasAccess(Long folderId, String cvr, String pNummer) {
        return folderCvrAccessDao.existsByFolderIdAndCvrWithPNummer(folderId, cvr, pNummer);
    }

    public boolean hasWriteAccess(Long folderId, String cvr, String pNummer) {
        return folderCvrAccessDao.existsByFolderIdAndCvrAndAccessLevelWithPNummer(folderId, cvr, AccessLevel.WRITE, pNummer);
    }

    public AccessLevel getAccessLevel(Long folderId, String cvr, String pNummer) {
        if (pNummer != null) {
            // User has pNummer - find exact match
            Optional<FolderCvrAccess> accessWithPNummer = folderCvrAccessDao.findByFolderIdAndCvrAndPNummer(folderId, cvr, pNummer);
            if (accessWithPNummer.isPresent()) {
                return accessWithPNummer.get().getAccessLevel();
            }
            // Fall back to CVR-level access (no pNummer restriction)
            return folderCvrAccessDao.findByFolderIdAndCvrWithNullPNummer(folderId, cvr)
                    .map(FolderCvrAccess::getAccessLevel)
                    .orElse(null);
        } else {
            // User has no pNummer - can access any entry for this CVR
            // Return the highest access level found (WRITE > READ)
            List<FolderCvrAccess> accessList = folderCvrAccessDao.findAllByFolderIdAndCvr(folderId, cvr);
            if (accessList.isEmpty()) {
                return null;
            }
            // List is ordered by accessLevel DESC, so first entry has highest access
            return accessList.get(0).getAccessLevel();
        }
    }

    @Transactional
    public Folder create(String name, String description, String createdByUserId, String municipalityCvr) {
        Folder folder = new Folder();
        folder.setName(name);
        folder.setDescription(description);
        folder.setS3Prefix(generateS3Prefix(name));
        folder.setDisabled(false);
        folder.setCreatedByUserId(createdByUserId);
        folder.setMunicipalityCvr(municipalityCvr);
        folder = folderDao.save(folder);
        auditLogService.logFolderCreated(folder);
        return folder;
    }

    @Transactional
    public Folder update(Long id, String name, String description, boolean autoDelete) {
        Folder folder = folderDao.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Folder not found: " + id));
        folder.setName(name);
        folder.setDescription(description);
        folder.setAutoDelete(autoDelete);
        folder = folderDao.save(folder);
        auditLogService.logFolderUpdated(folder);
        return folder;
    }

    /**
     * Called by the cleanup job after it deleted files in the folder: deletes the folder if it has
     * auto-delete turned on and no files are left. Returns true if the folder was deleted.
     */
    @Transactional
    public boolean deleteIfEmptyAndAutoDelete(Long id) {
        Folder folder = folderDao.findById(id).orElse(null);
        // checked in this transaction, so a file uploaded meanwhile keeps the folder
        if (folder == null || !folder.isAutoDelete() || !folder.getFiles().isEmpty()) {
            return false;
        }

        auditLogService.logFolderAutoDeleted(folder);
        folderDao.delete(folder);
        return true;
    }

    @Transactional
    public void delete(Long id) {
        Folder folder = folderDao.findById(id).orElse(null);
        String folderName = folder != null ? folder.getName() : "Unknown";
        folderDao.deleteById(id);
        auditLogService.logFolderDeleted(id, folderName);
    }

    @Transactional
    public void disable(Long id) {
        Folder folder = folderDao.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Folder not found: " + id));

        // Notify all companies with access that the folder is being deleted
        // TODO ask Brian if we should do this. This could spam a lot of messages
        List<FolderCvrAccess> cvrAccessList = folderCvrAccessDao.findByFolderId(id);
        for (FolderCvrAccess access : cvrAccessList) {
            folderNotificationService.sendCompanyAccessRevokedNotification(access.getEmail(), folder.getMunicipalityCvr(), folder.getName(), access.getName());
        }

        // Notify all citizens with access that the folder is being deleted
        List<FolderCprAccess> cprAccessList = folderCprAccessDao.findByFolderId(id);
        for (FolderCprAccess access : cprAccessList) {
            folderNotificationService.sendCitizenAccessRevokedNotification(access.getCpr(), folder.getMunicipalityCvr(), folder.getName());
        }

        folder.setDisabled(true);
        folderDao.save(folder);
        auditLogService.logFolderDeleted(id, folder.getName());
    }

    @Transactional
    public void addCvrAccess(Long folderId, String cvr, AccessLevel accessLevel, String email, String pNummer) {
        // Check if this exact combination already exists
        boolean exists = pNummer != null
                ? folderCvrAccessDao.existsByFolderIdAndCvrAndPNummer(folderId, cvr, pNummer)
                : folderCvrAccessDao.existsByFolderIdAndCvrWithNullPNummer(folderId, cvr);
        if (exists) {
            return;
        }
        Folder folder = folderDao.findById(folderId)
                .orElseThrow(() -> new IllegalArgumentException("Folder not found: " + folderId));

        String companyName = cvrApiService.getCompanyName(cvr);

        FolderCvrAccess access = new FolderCvrAccess();
        access.setFolder(folder);
        access.setCvr(cvr);
        access.setName(companyName);
        access.setEmail(email);
        access.setAccessLevel(accessLevel);
        access.setPNummer(pNummer);
        folderCvrAccessDao.save(access);
        auditLogService.logCvrAccessGranted(folder, cvr, companyName, accessLevel, pNummer);
        folderNotificationService.sendCompanyAccessGrantedNotification(email, folder.getMunicipalityCvr(), folder.getName(), companyName);
    }

    @Transactional
    public void updateCvrAccessLevel(Long folderId, String cvr, AccessLevel accessLevel) {
        FolderCvrAccess access = folderCvrAccessDao.findByFolderIdAndCvr(folderId, cvr)
                .orElseThrow(() -> new IllegalArgumentException("CVR access not found"));
        AccessLevel oldLevel = access.getAccessLevel();
        access.setAccessLevel(accessLevel);
        folderCvrAccessDao.save(access);
        auditLogService.logCvrAccessUpdated(access.getFolder(), cvr, oldLevel, accessLevel);
    }

    @Transactional
    public void removeCvrAccess(Long folderId, String cvr) {
        Folder folder = folderDao.findById(folderId).orElse(null);
        FolderCvrAccess access = folderCvrAccessDao.findByFolderIdAndCvr(folderId, cvr).orElse(null);
        folderCvrAccessDao.deleteByFolderIdAndCvr(folderId, cvr);
        if (folder != null) {
            auditLogService.logCvrAccessRevoked(folder, cvr);
            if (access != null) {
                folderNotificationService.sendCompanyAccessRevokedNotification(access.getEmail(), folder.getMunicipalityCvr(), folder.getName(), access.getName());
            }
        }
    }

    public List<FolderCvrAccess> getCvrAccessList(Long folderId) {
        return folderCvrAccessDao.findByFolderId(folderId);
    }

    public Page<FolderCvrAccess> getCvrAccessList(Long folderId, String search, Pageable pageable) {
        if (search != null && !search.isBlank()) {
            return folderCvrAccessDao.searchByFolderId(folderId, search.trim(), pageable);
        }
        return folderCvrAccessDao.findByFolderId(folderId, pageable);
    }

    public long getCvrAccessCount(Long folderId) {
        return folderCvrAccessDao.countByFolderId(folderId);
    }

    // CPR Access methods
    public List<Folder> findAccessibleFoldersByCpr(String cpr) {
        return folderDao.findAccessibleFoldersByCpr(cpr);
    }

    public boolean hasCprAccess(Long folderId, String cpr) {
        return folderCprAccessDao.existsByFolderIdAndCpr(folderId, cpr);
    }

    @Transactional
    public void addCprAccess(Long folderId, String cpr, String name) {
        if (folderCprAccessDao.existsByFolderIdAndCpr(folderId, cpr)) {
            return;
        }
        Folder folder = folderDao.findById(folderId)
                .orElseThrow(() -> new IllegalArgumentException("Folder not found: " + folderId));

        FolderCprAccess access = new FolderCprAccess();
        access.setFolder(folder);
        access.setCpr(cpr);
        access.setName(name);
        folderCprAccessDao.save(access);
        auditLogService.logCprAccessGranted(folder, cpr, name);
        folderNotificationService.sendCitizenAccessGrantedNotification(cpr, folder.getMunicipalityCvr(), folder.getName());
    }

    @Transactional
    public void removeCprAccess(Long folderId, String cpr) {
        Folder folder = folderDao.findById(folderId).orElse(null);
        folderCprAccessDao.deleteByFolderIdAndCpr(folderId, cpr);
        if (folder != null) {
            auditLogService.logCprAccessRevoked(folder, cpr);
            folderNotificationService.sendCitizenAccessRevokedNotification(cpr, folder.getMunicipalityCvr(), folder.getName());
        }
    }

    public List<FolderCprAccess> getCprAccessList(Long folderId) {
        return folderCprAccessDao.findByFolderId(folderId);
    }

    public Page<FolderCprAccess> getCprAccessList(Long folderId, String search, Pageable pageable) {
        if (search != null && !search.isBlank()) {
            return folderCprAccessDao.searchByFolderId(folderId, search.trim(), pageable);
        }
        return folderCprAccessDao.findByFolderId(folderId, pageable);
    }

    public long getCprAccessCount(Long folderId) {
        return folderCprAccessDao.countByFolderId(folderId);
    }

    // ========== Role-based folder access methods ==========

    /**
     * Find all folders in a municipality (for ROLE_SUPERUSER).
     * Superusers can see all folders belonging to their municipality.
     */
    public List<Folder> findByMunicipalityCvr(String municipalityCvr) {
        return folderDao.findByMunicipalityCvr(municipalityCvr);
    }

    /**
     * Find folders created by a specific user (for ROLE_ACCESS).
     * Access users can only see folders they created themselves.
     */
    public List<Folder> findByCreatedByUserId(String userId) {
        return folderDao.findByCreatedByUserId(userId);
    }

    // ========== User (colleague) access methods ==========

    public List<Folder> findAccessibleFoldersByUserId(String userId) {
        return folderDao.findAccessibleFoldersByUserId(userId);
    }

    public boolean hasUserAccess(Long folderId, String userId) {
        return folderUserAccessDao.existsByFolderIdAndUserId(folderId, userId);
    }

    public boolean hasUserWriteAccess(Long folderId, String userId) {
        return folderUserAccessDao.existsByFolderIdAndUserIdAndAccessLevel(folderId, userId, AccessLevel.WRITE);
    }

    public AccessLevel getUserAccessLevel(Long folderId, String userId) {
        return folderUserAccessDao.findByFolderIdAndUserId(folderId, userId)
                .map(FolderUserAccess::getAccessLevel)
                .orElse(null);
    }

    /**
     * Gives an employee access to a folder. The employee may belong to another municipality than the folder (userCvr).
     * Name and email come from the synced employee list, not from the caller.
     *
     * @throws IllegalArgumentException if the municipality or the employee is unknown
     */
    @Transactional
    public void addUserAccess(Long folderId, String userId, String userCvr, AccessLevel accessLevel) {
        if (folderUserAccessDao.existsByFolderIdAndUserId(folderId, userId)) {
            return;
        }
        Folder folder = folderDao.findById(folderId)
                .orElseThrow(() -> new IllegalArgumentException("Folder not found: " + folderId));

        Municipality municipality = municipalityService.findByCvr(userCvr);
        if (municipality == null || municipality.isDisabled()) {
            throw new IllegalArgumentException("Kommunen er ikke tilsluttet løsningen");
        }

        User user = userService.findByUuidAndCvr(userId, userCvr)
                .orElseThrow(() -> new IllegalArgumentException("Medarbejderen findes ikke i " + municipality.getName()));

        FolderUserAccess access = new FolderUserAccess();
        access.setFolder(folder);
        access.setUserId(userId);
        access.setUserName(user.getName() + (StringUtils.hasText(user.getEmail()) ? (" (" + user.getEmail() + ")") : ""));
        access.setUserCvr(userCvr);
        access.setAccessLevel(accessLevel);
        folderUserAccessDao.save(access);
        auditLogService.logUserAccessGranted(folder, userId, user.getName(), municipality.getName(), accessLevel);
        folderNotificationService.sendEmployeeAccessGrantedNotification(user.getEmail(), folder.getMunicipalityCvr(), folder.getName(), user.getName());
    }

    @Transactional
    public void updateUserAccessLevel(Long folderId, String userId, AccessLevel accessLevel) {
        FolderUserAccess access = folderUserAccessDao.findByFolderIdAndUserId(folderId, userId)
                .orElseThrow(() -> new IllegalArgumentException("User access not found"));
        AccessLevel oldLevel = access.getAccessLevel();
        access.setAccessLevel(accessLevel);
        folderUserAccessDao.save(access);
        auditLogService.logUserAccessUpdated(access.getFolder(), userId, oldLevel, accessLevel);
    }

    @Transactional
    public void removeUserAccess(Long folderId, String userId) {
        FolderUserAccess access = folderUserAccessDao.findByFolderIdAndUserId(folderId, userId).orElse(null);
        if (access == null) {
            return;
        }

        Folder folder = access.getFolder();
        String municipalityName = getMunicipalityName(access.getUserCvr());
        String email = access.getUserCvr() != null
                ? userService.findByUuidAndCvr(userId, access.getUserCvr()).map(User::getEmail).orElse(null)
                : null;

        folderUserAccessDao.delete(access);
        auditLogService.logUserAccessRevoked(folder, userId, access.getUserName(), municipalityName);
        folderNotificationService.sendEmployeeAccessRevokedNotification(email, folder.getMunicipalityCvr(), folder.getName(), access.getUserName());
    }

    /** Name of the municipality with the given CVR, or null if unknown */
    public String getMunicipalityName(String cvr) {
        if (cvr == null) {
            return null;
        }
        Municipality municipality = municipalityService.findByCvr(cvr);
        return municipality != null ? municipality.getName() : null;
    }

    public Page<FolderUserAccess> getUserAccessList(Long folderId, String search, Pageable pageable) {
        if (search != null && !search.isBlank()) {
            return folderUserAccessDao.searchByFolderId(folderId, search.trim(), pageable);
        }
        return folderUserAccessDao.findByFolderId(folderId, pageable);
    }

    public long getUserAccessCount(Long folderId) {
        return folderUserAccessDao.countByFolderId(folderId);
    }

    private String generateS3Prefix(String name) {
        String sanitized = name.toLowerCase()
                .replaceAll("[^a-z0-9æøå]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        return sanitized + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
