package hackathon.repository;

import java.util.List;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.ListPagingAndSortingRepository;
import org.springframework.data.repository.query.Param;

import hackathon.domain.Equipe;

public interface EquipeRepository
		extends ListCrudRepository<Equipe, Long>,
		ListPagingAndSortingRepository<Equipe, Long> {

	// Filtre par nom (utile si on veut faire de la recherche côté serveur)
	java.util.List<Equipe> findByNomContainingIgnoreCase( String nom );

	// Vérifie l'unicité du nom d'équipe (insensible à la casse)
	@Query( "SELECT COUNT(*)=0 FROM equipe WHERE LOWER(nom) = LOWER(:nom)" )
	boolean verifierUniciteNom( @Param( "nom" ) String nom );

	// Compte le nombre de membres d'une équipe
	@Query( "SELECT COUNT(*) FROM participant WHERE id_equipe = :idEquipe" )
	long countMembres( @Param( "idEquipe" ) Long idEquipe );

	// Récupère un id_hackathon (le premier disponible)
	// pour rattacher automatiquement les équipes créées par un participant.
	@Query( "SELECT MIN(id_hackathon) FROM hackathon" )
	Long findPremierIdHackathon();

	List<Equipe> findByIdHackathonOrderByNomAsc( Long idHackathon );

	List<Equipe> findByIdMentorOrderByNomAsc( Long idMentor );

}
