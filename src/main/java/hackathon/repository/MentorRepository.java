package hackathon.repository;

import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.ListPagingAndSortingRepository;

import hackathon.domain.Mentor;

public interface MentorRepository extends ListCrudRepository<Mentor, Long>, ListPagingAndSortingRepository<Mentor, Long> {

	Mentor findByIdCompte(Long idCompte);

	java.util.List<Mentor> findAllByOrderByNomAscPrenomAsc();

}
