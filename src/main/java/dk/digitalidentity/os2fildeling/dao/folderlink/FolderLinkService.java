package dk.digitalidentity.os2fildeling.dao.folderlink;

import dk.digitalidentity.os2fildeling.config.FildelingConfiguration;
import dk.digitalidentity.os2fildeling.dao.folder.Folder;
import dk.digitalidentity.os2fildeling.security.SecurityUtil;
import dk.digitalidentity.os2fildeling.service.AuditLogService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
// TODO: @Service should not depend on Session (that is controller layer technology)
//@Service
@Component
@RequiredArgsConstructor
public class FolderLinkService {

    /** Session attribute holding the tokens claimed during this browser session */
    private static final String SESSION_CLAIMED_TOKENS = "claimedFolderLinkTokens";

    private final FolderLinkDao folderLinkDao;
    private final FildelingConfiguration configuration;
    private final AuditLogService auditLogService;
    private final SecurityUtil securityUtil;

    @Transactional
    public FolderLink create(Folder folder, boolean canRead, boolean canUpload) {
        if (!canRead && !canUpload) {
            throw new IllegalArgumentException("Linket skal give læse- og/eller uploadadgang");
        }

        FolderLink link = new FolderLink();
        link.setToken(UUID.randomUUID().toString());
        link.setFolder(folder);
        link.setCanRead(canRead);
        link.setCanUpload(canUpload);
        link.setCreatedBy(securityUtil.getKombitUuid());
        link.setCreatedByName(securityUtil.getName());
        link.setExpiresAt(LocalDateTime.now().plusDays(configuration.getFolderLinkExpirationDays()));
        link.setUsed(false);

        link = folderLinkDao.save(link);
        auditLogService.logFolderLinkCreated(link);
        log.info("One-time link ({}) created for folder '{}' (id {}, municipality {}) by {}",
                link.getPermissionsDisplayName(), folder.getName(), folder.getId(), folder.getMunicipalityCvr(), link.getCreatedByName());
        return link;
    }

    /** Links for the folder that have not expired yet (used and unused), newest first */
    public List<FolderLink> findActiveByFolder(long folderId) {
        return folderLinkDao.findByFolderIdAndExpiresAtAfterOrderByCreatedAtDesc(folderId, LocalDateTime.now());
    }

    public Optional<FolderLink> findByToken(String token) {
        return folderLinkDao.findByTokenWithFolder(token);
    }

    /** True if the link has not been used and has not expired */
    public boolean isClaimable(FolderLink link) {
        return !link.isUsed() && !link.isExpired();
    }

    /**
     * Marks the link as used by the current user and remembers it in the session,
     * so the user can keep working in the folder for the rest of this visit.
     * Returns false if someone else claimed the link first (or it expired meanwhile).
     */
    @Transactional
    public boolean claim(FolderLink link, HttpSession session) {
        LocalDateTime now = LocalDateTime.now();
        int updated = folderLinkDao.claimIfUnused(link.getId(), now, securityUtil.getUserId(), securityUtil.getName(), securityUtil.getCvr(), securityUtil.getCpr());
        if (updated == 0) {
            log.warn("One-time link {} for folder '{}' (id {}, municipality {}) could not be claimed by {} - already used or expired",
                    link.getId(), link.getFolder().getName(), link.getFolder().getId(), link.getFolder().getMunicipalityCvr(), securityUtil.getName());
            return false;
        }

        // keep the in-memory entity in line with the database row
        link.setUsed(true);
        link.setUsedAt(now);
        link.setUsedBy(securityUtil.getUserId());
        link.setUsedByName(securityUtil.getName());
        link.setUsedByCvr(securityUtil.getCvr());
        link.setUsedByCpr(securityUtil.getCpr());

        Set<String> tokens = claimedTokens(session);
        tokens.add(link.getToken());
        session.setAttribute(SESSION_CLAIMED_TOKENS, tokens); // re-set so session stores that persist on setAttribute see the change

        auditLogService.logFolderLinkUsed(link);
        log.info("One-time link {} for folder '{}' (id {}, municipality {}) used by {}",
                link.getId(), link.getFolder().getName(), link.getFolder().getId(), link.getFolder().getMunicipalityCvr(), link.getUsedByName());
        return true;
    }

    /**
     * True if the link was claimed in this session by the current user and has not expired.
     * This is what keeps a used link working for the rest of the visit - and only for it.
     */
    public boolean isClaimedInSession(FolderLink link, HttpSession session) {
        return link.isUsed()
                && !link.isExpired()
                && claimedTokens(session).contains(link.getToken())
                && Objects.equals(link.getUsedBy(), securityUtil.getUserId());
    }

    /** Deletes the link if it belongs to the folder. Returns false if no such link exists. */
    @Transactional
    public boolean delete(long folderId, long linkId) {
        FolderLink link = folderLinkDao.findByIdWithFolder(linkId).orElse(null);
        if (link == null || link.getFolder().getId() != folderId) {
            return false;
        }

        auditLogService.logFolderLinkDeleted(link);
        folderLinkDao.delete(link);
        log.info("One-time link {} for folder '{}' (id {}, municipality {}) deleted by {}",
                link.getId(), link.getFolder().getName(), link.getFolder().getId(), link.getFolder().getMunicipalityCvr(), securityUtil.getName());
        return true;
    }

    @Transactional
    public int cleanup(int retentionDays) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);

        List<FolderLink> usedLinks = folderLinkDao.findByUsedTrueAndUsedAtBefore(cutoff);
        folderLinkDao.deleteAll(usedLinks);

        List<FolderLink> expiredLinks = folderLinkDao.findByUsedFalseAndExpiresAtBefore(cutoff);
        folderLinkDao.deleteAll(expiredLinks);

        return usedLinks.size() + expiredLinks.size();
    }

    @SuppressWarnings("unchecked")
    private Set<String> claimedTokens(HttpSession session) {
        Set<String> tokens = (Set<String>) session.getAttribute(SESSION_CLAIMED_TOKENS);
        if (tokens == null) {
            tokens = new HashSet<>();
            session.setAttribute(SESSION_CLAIMED_TOKENS, tokens);
        }
        return tokens;
    }
}
