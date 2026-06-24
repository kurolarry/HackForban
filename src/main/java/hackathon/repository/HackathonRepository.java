package hackathon.repository;

import java.util.List;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.ListPagingAndSortingRepository;
import org.springframework.data.repository.query.Param;

import hackathon.domain.Hackathon;

public interface HackathonRepository
		extends ListCrudRepository<Hackathon, Long>,
		ListPagingAndSortingRepository<Hackathon, Long> {

	List<Hackathon> findAllByOrderByDateDebutDesc();

	List<Hackathon> findByIdOrganisateur( Long idOrganisateur );

	@Query( "SELECT h.* FROM hackathon h JOIN assigner a ON h.id_hackathon = a.id_hackathon WHERE a.id_jury = :idJury ORDER BY h.date_debut DESC" )
	List<Hackathon> findByIdJury( @Param( "idJury" ) Long idJury );

	@Query( "SELECT COUNT(*) > 0 FROM assigner WHERE id_hackathon = :idHackathon AND id_jury = :idJury" )
	boolean isJuryAssigned( @Param( "idHackathon" ) Long idHackathon, @Param( "idJury" ) Long idJury );

	@Modifying
	@Query( "INSERT INTO assigner (id_hackathon, id_jury) VALUES (:idHackathon, :idJury)" )
	void assignJury( @Param( "idHackathon" ) Long idHackathon, @Param( "idJury" ) Long idJury );

	@Modifying
	@Query( "DELETE FROM assigner WHERE id_hackathon = :idHackathon AND id_jury = :idJury" )
	void unassignJury( @Param( "idHackathon" ) Long idHackathon, @Param( "idJury" ) Long idJury );

}
