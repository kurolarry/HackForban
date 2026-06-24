package hackathon.repository;

import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.ListPagingAndSortingRepository;

import hackathon.domain.Administrateur;

public interface AdministrateurRepository
		extends ListCrudRepository<Administrateur, Long>,
		ListPagingAndSortingRepository<Administrateur, Long> {

	Administrateur findByIdCompte( Long idCompte );

}
