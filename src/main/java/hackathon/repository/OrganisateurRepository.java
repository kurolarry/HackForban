package hackathon.repository;

import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.ListPagingAndSortingRepository;

import hackathon.domain.Organisateur;

public interface OrganisateurRepository
		extends ListCrudRepository<Organisateur, Long>,
		ListPagingAndSortingRepository<Organisateur, Long> {

	Organisateur findByIdCompte( Long idCompte );

}
