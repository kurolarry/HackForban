package hackathon.repository;

import java.util.List;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.ListPagingAndSortingRepository;
import hackathon.domain.Jury;

public interface JuryRepository
		extends ListCrudRepository<Jury, Long>,
		ListPagingAndSortingRepository<Jury, Long> {

	// Retourne le Jury associé à un compte (s'il existe)
	Jury findByIdCompte( Long idCompte );

	List<Jury> findAllByOrderByNomAscPrenomAsc();

	@Query( "SELECT j.* FROM jury j JOIN assigner a ON j.id_jury = a.id_jury WHERE a.id_hackathon = :idHackathon ORDER BY j.nom, j.prenom" )
	List<Jury> findAssignedByHackathon( @Param( "idHackathon" ) Long idHackathon );

	@Query( "SELECT j.* FROM jury j WHERE j.id_jury NOT IN (SELECT a.id_jury FROM assigner a WHERE a.id_hackathon = :idHackathon) ORDER BY j.nom, j.prenom" )
	List<Jury> findNotAssignedByHackathon( @Param( "idHackathon" ) Long idHackathon );

}
