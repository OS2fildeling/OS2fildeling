package dk.digitalidentity.os2fildeling.dao.folder;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

interface FolderDao extends JpaRepository<Folder, Long> {

    List<Folder> findByDisabledFalseOrderByNameAsc();

    @Query("SELECT DISTINCT f FROM Folder f " +
           "JOIN f.cvrAccessList ca " +
           "WHERE ca.cvr = :cvr AND f.disabled = false " +
           "AND (:pNummer IS NULL OR ca.pNummer = :pNummer) " +
           "ORDER BY f.name ASC")
    List<Folder> findAccessibleFoldersByCvr(@Param("cvr") String cvr, @Param("pNummer") String pNummer);

    @Query("SELECT DISTINCT f FROM Folder f " +
           "JOIN f.cprAccessList ca " +
           "WHERE ca.cpr = :cpr AND f.disabled = false " +
           "ORDER BY f.name ASC")
    List<Folder> findAccessibleFoldersByCpr(@Param("cpr") String cpr);

    @Query("SELECT f FROM Folder f " +
           "WHERE f.municipalityCvr = :municipalityCvr AND f.disabled = false " +
           "ORDER BY f.name ASC")
    List<Folder> findByMunicipalityCvr(@Param("municipalityCvr") String municipalityCvr);

    @Query("SELECT f FROM Folder f " +
           "WHERE f.createdByUserId = :userId AND f.disabled = false " +
           "ORDER BY f.name ASC")
    List<Folder> findByCreatedByUserId(@Param("userId") String userId);

    @Query("SELECT DISTINCT f FROM Folder f " +
           "JOIN f.userAccessList ua " +
           "WHERE ua.userId = :userId AND f.disabled = false " +
           "ORDER BY f.name ASC")
    List<Folder> findAccessibleFoldersByUserId(@Param("userId") String userId);
}
