package hackathon.repository;

import java.util.List;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.ListPagingAndSortingRepository;
import org.springframework.data.repository.query.Param;

import hackathon.domain.Projet;

public interface ProjetRepository
		extends ListCrudRepository<Projet, Long>,
		ListPagingAndSortingRepository<Projet, Long> {

	Projet findByIdEquipe( Long idEquipe );

	@Query( "SELECT p.* FROM projet p JOIN equipe e ON p.id_equipe = e.id_equipe WHERE e.id_hackathon = :idHackathon ORDER BY p.nom_projet" )
	List<Projet> findByIdHackathon( @Param( "idHackathon" ) Long idHackathon );

	@Query( "SELECT p.* FROM projet p JOIN equipe e ON p.id_equipe = e.id_equipe JOIN assigner a ON e.id_hackathon = a.id_hackathon WHERE a.id_jury = :idJury ORDER BY p.nom_projet" )
	List<Projet> findByIdJury( @Param( "idJury" ) Long idJury );

}
