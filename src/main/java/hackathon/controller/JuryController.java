package hackathon.controller;

import java.security.Principal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.annotation.security.RolesAllowed;
import hackathon.domain.Compte;
import hackathon.domain.Equipe;
import hackathon.domain.Hackathon;
import hackathon.domain.Jury;
import hackathon.domain.Note;
import hackathon.domain.Projet;
import hackathon.repository.CompteRepository;
import hackathon.repository.EquipeRepository;
import hackathon.repository.HackathonRepository;
import lombok.RequiredArgsConstructor;

import hackathon.repository.NoteRepository;
import hackathon.repository.JuryRepository;
import hackathon.repository.ProjetRepository;
import hackathon.util.Alert;

@Controller
@RequestMapping( "/jury" )
@RolesAllowed( { "JURY", "ADMIN" } )
@RequiredArgsConstructor
public class JuryController {

	private final CompteRepository		compteRepository;
	private final JuryRepository		juryRepository;
	private final HackathonRepository	hackathonRepository;
	private final EquipeRepository		equipeRepository;
	private final ProjetRepository		projetRepository;
	private final NoteRepository		noteRepository;

	@GetMapping( "/dashboard" )
	public String dashboard( Model model, Principal principal ) {
		Jury jury = getJuryCourant( principal, model );
		if ( jury != null ) {
			List<Projet>	projets	= projetRepository.findByIdJury( jury.getIdJury() );
			List<Note>		notes	= noteRepository.findByIdJury( jury.getIdJury() );
			model.addAttribute( "assignedCount", hackathonRepository.findByIdJury( jury.getIdJury() ).size() );
			model.addAttribute( "completedEval", notes.size() );
			model.addAttribute( "pendingEval", Math.max( 0, projets.size() - notes.size() ) );
			model.addAttribute( "avgScore", calculerMoyenne( notes ) );
		}

		return "jury/dashboard.html";
	}

	@GetMapping( "/equipes" )
	public String equipes( Model model, Principal principal ) {
		Jury jury = getJuryCourant( principal, model );
		if ( jury == null ) {
			return "redirect:/jury/dashboard";
		}
		chargerProjetsJury( model, jury, false );
		return "jury/projets.html";
	}

	@GetMapping( "/evaluer" )
	public String evaluer( Model model, Principal principal ) {
		Jury jury = getJuryCourant( principal, model );
		if ( jury == null ) {
			return "redirect:/jury/dashboard";
		}
		chargerProjetsJury( model, jury, true );
		return "jury/projets.html";
	}

	@PostMapping( "/evaluer" )
	public String enregistrerEvaluation( @RequestParam( "idProjet" ) Long idProjet,
			@RequestParam( "note" ) Integer note, Principal principal, RedirectAttributes ra ) {

		Jury jury = getJuryCourant( principal, null );
		if ( jury == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Aucun jury associé à ce compte." ) );
			return "redirect:/jury/dashboard";
		}

		if ( note == null || note < 0 || note > 100 ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "La note doit être comprise entre 0 et 100." ) );
			return "redirect:/jury/evaluer";
		}

		List<Projet>	projetsAutorises	= projetRepository.findByIdJury( jury.getIdJury() );
		boolean			autorise			= projetsAutorises.stream()
				.anyMatch( projet -> projet.getIdProjet().equals( idProjet ) );
		if ( !autorise ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Ce projet ne fait pas partie de vos évaluations assignées." ) );
			return "redirect:/jury/evaluer";
		}

		Note	noteExistante	= noteRepository.findByIdJuryAndIdProjet( jury.getIdJury(), idProjet );
		Note	noteAAppliquer	= noteExistante != null ? noteExistante : new Note();
		noteAAppliquer.setIdJury( jury.getIdJury() );
		noteAAppliquer.setIdProjet( idProjet );
		noteAAppliquer.setNote( note );
		noteRepository.save( noteAAppliquer );

		ra.addFlashAttribute( "alert", new Alert( Alert.Color.SUCCESS, "La note a été enregistrée." ) );
		return "redirect:/jury/evaluer";
	}

	@GetMapping( "/mes-evaluations" )
	public String mesEvaluations( Model model, Principal principal ) {
		Jury jury = getJuryCourant( principal, model );
		if ( jury == null ) {
			return "redirect:/jury/dashboard";
		}

		List<Note>			notes			= noteRepository.findByIdJury( jury.getIdJury() );
		Map<Long, Projet>	projetParId		= new HashMap<>();
		Map<Long, Equipe>	equipeParProjet	= new HashMap<>();
		for ( Note note : notes ) {
			Projet projet = projetRepository.findById( note.getIdProjet() ).orElse( null );
			if ( projet != null ) {
				projetParId.put( projet.getIdProjet(), projet );
				if ( projet.getIdEquipe() != null ) {
					equipeRepository.findById( projet.getIdEquipe() )
							.ifPresent( equipe -> equipeParProjet.put( projet.getIdProjet(), equipe ) );
				}
			}
		}

		model.addAttribute( "notes", notes );
		model.addAttribute( "projetParId", projetParId );
		model.addAttribute( "equipeParProjet", equipeParProjet );
		return "jury/evaluations.html";
	}

	@GetMapping( "/messages" )
	public String messages( Model model, Principal principal ) {
		Jury jury = getJuryCourant( principal, model );
		if ( jury == null ) {
			return "redirect:/jury/dashboard";
		}

		List<Hackathon> hackathonsAssignes = hackathonRepository.findByIdJury( jury.getIdJury() );
		model.addAttribute( "hackathonsAssignes", hackathonsAssignes );
		return "jury/messages.html";
	}

	@GetMapping( "/projets/{id}/pdf" )
	public ResponseEntity<byte[]> consulterPdfProjet( @PathVariable( "id" ) Long idProjet, Principal principal ) {
		Jury jury = getJuryCourant( principal, null );
		if ( jury == null ) {
			return ResponseEntity.status( HttpStatus.FORBIDDEN ).build();
		}

		List<Projet> projetsAutorises = projetRepository.findByIdJury( jury.getIdJury() );
		boolean autorise = projetsAutorises.stream().anyMatch( projet -> projet.getIdProjet().equals( idProjet ) );
		if ( !autorise ) {
			return ResponseEntity.status( HttpStatus.FORBIDDEN ).build();
		}

		Projet projet = projetRepository.findById( idProjet ).orElse( null );
		if ( projet == null || projet.getContenuPdf() == null || projet.getContenuPdf().length == 0 ) {
			return ResponseEntity.notFound().build();
		}

		String nomFichier = projet.getNomFichierPdf() != null ? projet.getNomFichierPdf() : "projet.pdf";
		return ResponseEntity.ok()
				.contentType( MediaType.APPLICATION_PDF )
				.header( HttpHeaders.CONTENT_DISPOSITION,
						"inline; filename=\"" + nomFichier.replace( '"', '_' ) + "\"" )
				.body( projet.getContenuPdf() );
	}

	private void chargerProjetsJury( Model model, Jury jury, boolean modeEvaluation ) {
		List<Hackathon>			hackathons			= hackathonRepository.findByIdJury( jury.getIdJury() );
		List<Equipe>			equipes				= new ArrayList<>();
		Map<Long, Hackathon>	hackathonParEquipe	= new HashMap<>();
		Map<Long, Projet>		projetParEquipe		= new HashMap<>();
		Map<Long, Note>			noteParProjet		= new HashMap<>();

		for ( Hackathon hackathon : hackathons ) {
			List<Equipe> equipesHackathon = equipeRepository
					.findByIdHackathonOrderByNomAsc( hackathon.getIdHackathon() );
			for ( Equipe equipe : equipesHackathon ) {
				equipes.add( equipe );
				hackathonParEquipe.put( equipe.getIdEquipe(), hackathon );
				Projet projet = projetRepository.findByIdEquipe( equipe.getIdEquipe() );
				if ( projet != null ) {
					projetParEquipe.put( equipe.getIdEquipe(), projet );
					Note note = noteRepository.findByIdJuryAndIdProjet( jury.getIdJury(), projet.getIdProjet() );
					if ( note != null ) {
						noteParProjet.put( projet.getIdProjet(), note );
					}
				}
			}
		}

		model.addAttribute( "hackathons", hackathons );
		model.addAttribute( "equipes", equipes );
		model.addAttribute( "hackathonParEquipe", hackathonParEquipe );
		model.addAttribute( "projetParEquipe", projetParEquipe );
		model.addAttribute( "noteParProjet", noteParProjet );
		model.addAttribute( "modeEvaluation", modeEvaluation );
	}

	private Integer calculerMoyenne( List<Note> notes ) {
		if ( notes == null || notes.isEmpty() ) {
			return 0;
		}
		int somme = 0;
		for ( Note note : notes ) {
			somme += note.getNote() != null ? note.getNote() : 0;
		}
		return Math.round( (float) somme / notes.size() );
	}

	private Jury getJuryCourant( Principal principal, Model model ) {
		if ( principal == null ) {
			return null;
		}
		Compte compte = compteRepository.findByPseudo( principal.getName() );
		if ( compte == null ) {
			compte = compteRepository.findByEmail( principal.getName() );
		}
		if ( compte == null ) {
			if ( model != null ) {
				model.addAttribute( "username", principal.getName() );
			}
			return null;
		}

		if ( model != null ) {
			model.addAttribute( "username", compte.getPseudo() );
		}

		Jury jury = juryRepository.findByIdCompte( compte.getIdCompte() );
		if ( jury != null && model != null ) {
			model.addAttribute( "displayName", jury.getPrenom() + " " + jury.getNom() );
		}
		return jury;
	}

}
