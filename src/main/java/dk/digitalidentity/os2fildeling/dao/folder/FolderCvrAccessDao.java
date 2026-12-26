package dk.digitalidentity.os2fildeling.dao.folder;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

interface FolderCvrAccessDao extends JpaRepository<FolderCvrAccess, Long> {

    List<FolderCvrAccess> findByFolderId(Long folderId);

    Page<FolderCvrAccess> findByFolderId(Long folderId, Pageable pageable);

    @Query("SELECT a FROM FolderCvrAccess a WHERE a.folder.id = :folderId " +
           "AND (a.cvr LIKE %:search% OR LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<FolderCvrAccess> searchByFolderId(@Param("folderId") Long folderId,
                                            @Param("search") String search,
                                            Pageable pageable);

    Optional<FolderCvrAccess> findByFolderIdAndCvr(Long folderId, String cvr);

    void deleteByFolderIdAndCvr(Long folderId, String cvr);

    boolean existsByFolderIdAndCvr(Long folderId, String cvr);

    @Query("SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM FolderCvrAccess a " +
           "WHERE a.folder.id = :folderId AND a.cvr = :cvr " +
           "AND (:pNummer IS NULL OR a.pNummer = :pNummer)")
    boolean existsByFolderIdAndCvrWithPNummer(@Param("folderId") Long folderId,
                                               @Param("cvr") String cvr,
                                               @Param("pNummer") String pNummer);

    @Query("SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM FolderCvrAccess a " +
           "WHERE a.folder.id = :folderId AND a.cvr = :cvr AND a.accessLevel = :accessLevel " +
           "AND (:pNummer IS NULL OR a.pNummer = :pNummer)")
    boolean existsByFolderIdAndCvrAndAccessLevelWithPNummer(@Param("folderId") Long folderId,
                                                             @Param("cvr") String cvr,
                                                             @Param("accessLevel") AccessLevel accessLevel,
                                                             @Param("pNummer") String pNummer);

    @Query("SELECT a FROM FolderCvrAccess a WHERE a.folder.id = :folderId AND a.cvr = :cvr " +
           "AND a.pNummer = :pNummer")
    Optional<FolderCvrAccess> findByFolderIdAndCvrAndPNummer(@Param("folderId") Long folderId,
                                                             @Param("cvr") String cvr,
                                                             @Param("pNummer") String pNummer);

    @Query("SELECT a FROM FolderCvrAccess a WHERE a.folder.id = :folderId AND a.cvr = :cvr " +
           "AND a.pNummer IS NULL")
    Optional<FolderCvrAccess> findByFolderIdAndCvrWithNullPNummer(@Param("folderId") Long folderId,
                                                                   @Param("cvr") String cvr);

    @Query("SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM FolderCvrAccess a " +
           "WHERE a.folder.id = :folderId AND a.cvr = :cvr " +
           "AND a.pNummer = :pNummer")
    boolean existsByFolderIdAndCvrAndPNummer(@Param("folderId") Long folderId,
                                              @Param("cvr") String cvr,
                                              @Param("pNummer") String pNummer);

    @Query("SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM FolderCvrAccess a " +
           "WHERE a.folder.id = :folderId AND a.cvr = :cvr " +
           "AND a.pNummer IS NULL")
    boolean existsByFolderIdAndCvrWithNullPNummer(@Param("folderId") Long folderId,
                                                   @Param("cvr") String cvr);

    @Query("SELECT a FROM FolderCvrAccess a WHERE a.folder.id = :folderId AND a.cvr = :cvr " +
           "ORDER BY a.accessLevel DESC")
    List<FolderCvrAccess> findAllByFolderIdAndCvr(@Param("folderId") Long folderId,
                                                   @Param("cvr") String cvr);

    long countByFolderId(Long folderId);
}
