package hackathon.repository;

import java.util.List;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.ListPagingAndSortingRepository;
import org.springframework.data.repository.query.Param;

import hackathon.domain.Note;

public interface NoteRepository
		extends ListCrudRepository<Note, Long>,
		ListPagingAndSortingRepository<Note, Long> {

	Note findByIdJuryAndIdProjet( Long idJury, Long idProjet );

	List<Note> findByIdProjet( Long idProjet );

	List<Note> findByIdJury( Long idJury );

	@Query( "SELECT COUNT(*) FROM note WHERE id_projet = :idProjet" )
	long countByIdProjet( @Param( "idProjet" ) Long idProjet );

	@Query( "SELECT AVG(note) FROM note WHERE id_projet = :idProjet" )
	Double moyenneByIdProjet( @Param( "idProjet" ) Long idProjet );

}
