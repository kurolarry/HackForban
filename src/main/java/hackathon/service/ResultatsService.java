package hackathon.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

import hackathon.domain.Equipe;
import hackathon.domain.Hackathon;
import hackathon.domain.Jury;
import hackathon.domain.Note;
import hackathon.domain.Projet;
import hackathon.repository.EquipeRepository;
import hackathon.repository.HackathonRepository;
import hackathon.repository.JuryRepository;
import hackathon.repository.NoteRepository;
import hackathon.repository.ProjetRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ResultatsService {

	private final HackathonRepository hackathonRepository;
	private final EquipeRepository equipeRepository;
	private final ProjetRepository projetRepository;
	private final NoteRepository noteRepository;
	private final JuryRepository juryRepository;

	public List<HackathonResultatView> chargerResultats() {
		List<Hackathon> hackathons = hackathonRepository.findAllByOrderByDateDebutDesc();
		return chargerResultats( hackathons );
	}

	public List<HackathonResultatView> chargerResultats( List<Hackathon> hackathons ) {
		List<HackathonResultatView> vues = new ArrayList<>();
		if ( hackathons == null ) {
			return vues;
		}
		for ( Hackathon hackathon : hackathons ) {
			vues.add( chargerResultatHackathon( hackathon ) );
		}
		return vues;
	}

	public HackathonResultatView chargerResultatHackathon( Hackathon hackathon ) {
		List<ProjetResultatView> projets = new ArrayList<>();
		List<Equipe> equipes = equipeRepository.findByIdHackathonOrderByNomAsc( hackathon.getIdHackathon() );
		for ( Equipe equipe : equipes ) {
			Projet projet = projetRepository.findByIdEquipe( equipe.getIdEquipe() );
			if ( projet == null ) {
				continue;
			}

			List<Note> notes = noteRepository.findByIdProjet( projet.getIdProjet() );
			List<NoteDetailView> detailsNotes = new ArrayList<>();
			for ( Note note : notes ) {
				Jury jury = juryRepository.findById( note.getIdJury() ).orElse( null );
				detailsNotes.add( new NoteDetailView(
						jury != null ? jury.getPrenom() + " " + jury.getNom() : "Jury",
						note.getNote() ) );
			}

			Double moyenne = notes.isEmpty() ? null : notes.stream()
					.filter( note -> note.getNote() != null )
					.mapToInt( Note::getNote )
					.average()
					.orElse( Double.NaN );
			if ( moyenne != null && moyenne.isNaN() ) {
				moyenne = null;
			}

			projets.add( new ProjetResultatView( projet,
					equipe.getNom(),
					(long) notes.size(),
					moyenne,
					0,
					detailsNotes ) );
		}

		projets.sort( Comparator.comparing( ProjetResultatView::moyenneOrZero ).reversed()
				.thenComparing( ProjetResultatView::nbNotes, Comparator.reverseOrder() )
				.thenComparing( vue -> vue.projet().getNomProjet(), String.CASE_INSENSITIVE_ORDER ) );

		for ( int index = 0; index < projets.size(); index++ ) {
			ProjetResultatView vue = projets.get( index );
			projets.set( index,
					new ProjetResultatView( vue.projet(), vue.nomEquipe(), vue.nbNotes(), vue.moyenne(), index + 1,
						vue.notes() ) );
		}

		return new HackathonResultatView( hackathon, projets );
	}

	public record HackathonResultatView( Hackathon hackathon, List<ProjetResultatView> projets ) {
	}

	public record ProjetResultatView( Projet projet, String nomEquipe, long nbNotes, Double moyenne, int rang,
			List<NoteDetailView> notes ) {
		public double moyenneOrZero() {
			return moyenne != null ? moyenne : 0.0d;
		}
	}

	public record NoteDetailView( String nomJury, Integer note ) {
	}

}