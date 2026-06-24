package hackathon.repository;

import java.util.List;

import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.ListPagingAndSortingRepository;

import hackathon.domain.Participant;

public interface ParticipantRepository
		extends ListCrudRepository<Participant, Long>,
		ListPagingAndSortingRepository<Participant, Long> {

	// Retrouver le participant lié à un compte (1-1)
	Participant findByIdCompte( Long idCompte );

	// Lister tous les participants d'une équipe (confirmés et en attente)
	List<Participant> findByIdEquipe( Long idEquipe );

	// Compter le nombre de demandes d'adhésion en attente sur une équipe
	long countByIdEquipeAndValide( Long idEquipe, Boolean valide );

}
