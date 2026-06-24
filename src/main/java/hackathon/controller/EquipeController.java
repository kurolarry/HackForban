package hackathon.controller;

import java.io.IOException;
import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.multipart.MultipartFile;

import hackathon.domain.Compte;
import hackathon.domain.Equipe;
import hackathon.domain.Hackathon;
import hackathon.domain.Participant;
import hackathon.domain.Projet;
import hackathon.repository.CompteRepository;
import hackathon.repository.EquipeRepository;
import hackathon.repository.HackathonRepository;
import hackathon.repository.ParticipantRepository;
import hackathon.repository.ProjetRepository;
import hackathon.util.Alert;
import jakarta.annotation.security.RolesAllowed;
import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping( "/equipe" )
@RolesAllowed( { "PARTICIPANT", "ADMIN" } )
@RequiredArgsConstructor
public class EquipeController {

	// -------
	// Composants injectés
	// -------

	private final CompteRepository		compteRepository;
	private final ParticipantRepository	participantRepository;
	private final EquipeRepository		equipeRepository;
	private final HackathonRepository	hackathonRepository;
	private final ProjetRepository		projetRepository;

	// =======
	// Page Formulaire de création d'équipe
	// =======

	@GetMapping( "/creer" )
	public String creer( @RequestParam( value = "idHackathon", required = false ) Long idHackathon,
			Model model, Principal principal, RedirectAttributes ra ) {

		Participant participant = getParticipantCourant( principal );
		if ( participant != null && participant.getIdEquipe() != null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.WARNING,
							"Vous faites déjà partie d'une équipe et ne pouvez pas en créer une autre." ) );
			return "redirect:/equipe/mienne";
		}

		Hackathon hackathon = idHackathon != null ? hackathonRepository.findById( idHackathon ).orElse( null ) : null;
		if ( hackathon == null ) {
			Long premierIdHackathon = equipeRepository.findPremierIdHackathon();
			if ( premierIdHackathon == null ) {
				ra.addFlashAttribute( "alert",
						new Alert( Alert.Color.DANGER, "Aucun hackathon n'est disponible pour créer une équipe." ) );
				return "redirect:/participant/dashboard";
			}
			hackathon = hackathonRepository.findById( premierIdHackathon ).orElse( null );
		}
		if ( hackathon == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Hackathon introuvable." ) );
			return "redirect:/participant/dashboard";
		}

		Equipe item = new Equipe();
		item.setIdHackathon( hackathon.getIdHackathon() );
		model.addAttribute( "item", item );
		model.addAttribute( "hackathon", hackathon );
		return "participant/creerequipe.html";
	}

	// =======
	// Action : enregistrer la nouvelle équipe
	// =======

	@PostMapping( "/creer" )
	public String enregistrer(
			@ModelAttribute( "item" ) Equipe item,
			BindingResult result,
			Model model,
			Principal principal,
			RedirectAttributes ra ) {

		Participant participant = getParticipantCourant( principal );
		if ( participant == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER,
							"Aucun compte associé à ce participant." ) );
			return "redirect:/participant/dashboard";
		}

		if ( participant.getIdEquipe() != null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.WARNING,
							"Vous faites déjà partie d'une équipe et ne pouvez pas en créer une autre." ) );
			return "redirect:/equipe/mienne";
		}

		Long idHackathon = item.getIdHackathon();
		if ( idHackathon == null ) {
			result.rejectValue( "idHackathon", "", "Le hackathon est obligatoire" );
		} else if ( !hackathonRepository.findById( idHackathon ).isPresent() ) {
			result.rejectValue( "idHackathon", "", "Le hackathon sélectionné n'existe pas" );
		}

		if ( item.getNom() == null || item.getNom().isBlank() ) {
			result.rejectValue( "nom", "", "Le nom de l'équipe est obligatoire" );
		}

		if ( item.getNom() != null && !item.getNom().isBlank()
				&& !equipeRepository.verifierUniciteNom( item.getNom().trim() ) ) {
			result.rejectValue( "nom", "", "Ce nom d'équipe est déjà utilisé" );
		}

		if ( result.hasErrors() ) {
			model.addAttribute( "item", item );
			if ( idHackathon != null ) {
				hackathonRepository.findById( idHackathon )
						.ifPresent( hackathon -> model.addAttribute( "hackathon", hackathon ) );
			}
			return "participant/creerequipe.html";
		}

		// Création de l'équipe
		Equipe equipe = new Equipe();
		equipe.setNom( item.getNom().trim() );
		equipe.setIdHackathon( idHackathon );
		equipe.setIdCreateur( participant.getIdParticipant() );
		equipe.setValide( Boolean.FALSE );
		equipe = equipeRepository.save( equipe );

		// Le créateur est automatiquement membre confirmé (valide = true)
		participant.setIdEquipe( equipe.getIdEquipe() );
		participant.setValide( Boolean.TRUE );
		participantRepository.save( participant );

		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.SUCCESS,
						"Votre équipe <strong>" + equipe.getNom()
								+ "</strong> a été créée (n°" + equipe.getIdEquipe()
								+ "). En attente de validation par un organisateur." ) );
		return "redirect:/equipe/mienne";
	}

	// =======
	// Page "Mon équipe" / "Gestion de mon équipe"
	// =======

	@GetMapping( "/mienne" )
	public String mienne( Model model, Principal principal, RedirectAttributes ra ) {

		Participant participant = getParticipantCourant( principal );
		if ( participant == null || participant.getIdEquipe() == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.WARNING,
							"Vous n'êtes membre d'aucune équipe." ) );
			return "redirect:/participant/dashboard";
		}

		Equipe equipe = equipeRepository.findById( participant.getIdEquipe() ).orElse( null );
		if ( equipe == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Équipe introuvable." ) );
			return "redirect:/participant/dashboard";
		}

		boolean estCreateur = equipe.getIdCreateur() != null
				&& equipe.getIdCreateur().equals( participant.getIdParticipant() );

		model.addAttribute( "equipe", equipe );
		model.addAttribute( "membres", participantRepository.findByIdEquipe( equipe.getIdEquipe() ) );
		model.addAttribute( "participantCourant", participant );
		model.addAttribute( "estCreateur", estCreateur );
		model.addAttribute( "projet", projetRepository.findByIdEquipe( equipe.getIdEquipe() ) );

		return "participant/monequipe.html";
	}

	@PostMapping( "/projet/deposer" )
	public String deposerProjet( @RequestParam( "nomProjet" ) String nomProjet,
			@RequestParam( "fichierPdf" ) MultipartFile fichierPdf,
			Principal principal, RedirectAttributes ra ) {

		Participant createur = verifierCreateurOuRediriger( principal, ra );
		if ( createur == null ) {
			return "redirect:/equipe/mienne";
		}

		if ( nomProjet == null || nomProjet.isBlank() ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER, "Le nom du projet est obligatoire." ) );
			return "redirect:/equipe/mienne";
		}

		if ( fichierPdf == null || fichierPdf.isEmpty() ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER, "Veuillez sélectionner un fichier PDF." ) );
			return "redirect:/equipe/mienne";
		}

		String	nomFichier	= fichierPdf.getOriginalFilename();
		String	contenuType	= fichierPdf.getContentType();
		if ( nomFichier == null || !nomFichier.toLowerCase().endsWith( ".pdf" )
				|| ( contenuType != null && !"application/pdf".equalsIgnoreCase( contenuType ) ) ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER,
					"Le dépôt de projet accepte uniquement des fichiers PDF." ) );
			return "redirect:/equipe/mienne";
		}

		Equipe equipe = equipeRepository.findById( createur.getIdEquipe() ).orElse( null );
		if ( equipe == null ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER, "Équipe introuvable." ) );
			return "redirect:/participant/dashboard";
		}

		try {
			Projet projet = projetRepository.findByIdEquipe( equipe.getIdEquipe() );
			if ( projet == null ) {
				projet = new Projet();
			}
			projet.setIdEquipe( equipe.getIdEquipe() );
			projet.setNomProjet( nomProjet.trim() );
			projet.setNomFichierPdf( nomFichier );
			projet.setContenuPdf( fichierPdf.getBytes() );
			projetRepository.save( projet );
		} catch ( IOException ex ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER,
					"Impossible d'enregistrer le fichier PDF." ) );
			return "redirect:/equipe/mienne";
		}

		ra.addFlashAttribute( "alert", new Alert( Alert.Color.SUCCESS,
				"Le projet a été déposé avec succès." ) );
		return "redirect:/equipe/mienne";
	}

	@GetMapping( "/projet/pdf" )
	public org.springframework.http.ResponseEntity<byte[]> telechargerPdfProjet( Principal principal ) {

		Participant participant = getParticipantCourant( principal );
		if ( participant == null || participant.getIdEquipe() == null ) {
			return org.springframework.http.ResponseEntity.status( org.springframework.http.HttpStatus.FORBIDDEN )
					.build();
		}

		Projet projet = projetRepository.findByIdEquipe( participant.getIdEquipe() );
		if ( projet == null || projet.getContenuPdf() == null || projet.getContenuPdf().length == 0 ) {
			return org.springframework.http.ResponseEntity.notFound().build();
		}

		String nomFichier = projet.getNomFichierPdf() != null ? projet.getNomFichierPdf() : "projet.pdf";
		return org.springframework.http.ResponseEntity.ok()
				.contentType( org.springframework.http.MediaType.APPLICATION_PDF )
				.header( org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
						"inline; filename=\"" + nomFichier.replace( '"', '_' ) + "\"" )
				.body( projet.getContenuPdf() );
	}

	// =======
	// Action : quitter mon équipe
	// =======

	@PostMapping( "/quitter" )
	public String quitter( Principal principal, RedirectAttributes ra ) {

		Participant participant = getParticipantCourant( principal );
		if ( participant == null || participant.getIdEquipe() == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.WARNING,
							"Vous n'êtes membre d'aucune équipe." ) );
			return "redirect:/participant/dashboard";
		}

		Equipe equipe = equipeRepository.findById( participant.getIdEquipe() ).orElse( null );
		if ( equipe != null && equipe.getIdCreateur() != null
				&& equipe.getIdCreateur().equals( participant.getIdParticipant() ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.WARNING,
							"Vous êtes le créateur de cette équipe et ne pouvez pas la quitter." ) );
			return "redirect:/equipe/mienne";
		}

		participant.setIdEquipe( null );
		participant.setValide( Boolean.FALSE );
		participantRepository.save( participant );

		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.SUCCESS, "Vous avez quitté votre équipe." ) );
		return "redirect:/participant/dashboard";
	}

	// =======
	// Action : renommer mon équipe (créateur uniquement)
	// =======

	@PostMapping( "/renommer" )
	public String renommer(
			@RequestParam( "nouveauNom" ) String nouveauNom,
			Principal principal,
			RedirectAttributes ra ) {

		Participant participant = getParticipantCourant( principal );
		if ( participant == null || participant.getIdEquipe() == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.WARNING, "Vous n'êtes membre d'aucune équipe." ) );
			return "redirect:/participant/dashboard";
		}

		Equipe equipe = equipeRepository.findById( participant.getIdEquipe() ).orElse( null );
		if ( equipe == null || equipe.getIdCreateur() == null
				|| !equipe.getIdCreateur().equals( participant.getIdParticipant() ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER,
							"Seul le créateur de l'équipe peut la renommer." ) );
			return "redirect:/equipe/mienne";
		}

		if ( nouveauNom == null || nouveauNom.isBlank() ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Le nouveau nom est obligatoire." ) );
			return "redirect:/equipe/mienne";
		}

		String nomNet = nouveauNom.trim();
		if ( !nomNet.equalsIgnoreCase( equipe.getNom() )
				&& !equipeRepository.verifierUniciteNom( nomNet ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Ce nom d'équipe est déjà utilisé." ) );
			return "redirect:/equipe/mienne";
		}

		equipe.setNom( nomNet );
		equipeRepository.save( equipe );

		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.SUCCESS,
						"Le nom de l'équipe a été mis à jour : <strong>" + nomNet + "</strong>" ) );
		return "redirect:/equipe/mienne";
	}

	// =======
	// Action : accepter une demande d'adhésion (créateur uniquement)
	// =======

	@PostMapping( "/membre/{id}/accepter" )
	public String accepterMembre(
			@PathVariable( "id" ) Long idMembre,
			Principal principal,
			RedirectAttributes ra ) {

		Participant createur = verifierCreateurOuRediriger( principal, ra );
		if ( createur == null ) {
			return "redirect:/equipe/mienne";
		}

		Participant membre = participantRepository.findById( idMembre ).orElse( null );
		if ( membre == null || membre.getIdEquipe() == null
				|| !membre.getIdEquipe().equals( createur.getIdEquipe() ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Ce membre n'appartient pas à votre équipe." ) );
			return "redirect:/equipe/mienne";
		}

		membre.setValide( Boolean.TRUE );
		participantRepository.save( membre );

		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.SUCCESS,
						"<strong>" + membre.getPrenom() + " " + membre.getNom()
								+ "</strong> a été accepté dans l'équipe." ) );
		return "redirect:/equipe/mienne";
	}

	// =======
	// Action : rejeter une demande d'adhésion (créateur uniquement)
	// =======

	@PostMapping( "/membre/{id}/rejeter" )
	public String rejeterMembre(
			@PathVariable( "id" ) Long idMembre,
			Principal principal,
			RedirectAttributes ra ) {

		Participant createur = verifierCreateurOuRediriger( principal, ra );
		if ( createur == null ) {
			return "redirect:/equipe/mienne";
		}

		Participant membre = participantRepository.findById( idMembre ).orElse( null );
		if ( membre == null || membre.getIdEquipe() == null
				|| !membre.getIdEquipe().equals( createur.getIdEquipe() ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Ce membre n'appartient pas à votre équipe." ) );
			return "redirect:/equipe/mienne";
		}

		String nomComplet = membre.getPrenom() + " " + membre.getNom();
		membre.setIdEquipe( null );
		membre.setValide( Boolean.FALSE );
		participantRepository.save( membre );

		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.INFO,
						"La demande de <strong>" + nomComplet + "</strong> a été rejetée." ) );
		return "redirect:/equipe/mienne";
	}

	// =======
	// Action : supprimer un membre confirmé (créateur uniquement)
	// =======

	@PostMapping( "/membre/{id}/supprimer" )
	public String supprimerMembre(
			@PathVariable( "id" ) Long idMembre,
			Principal principal,
			RedirectAttributes ra ) {

		Participant createur = verifierCreateurOuRediriger( principal, ra );
		if ( createur == null ) {
			return "redirect:/equipe/mienne";
		}

		// Le créateur ne peut pas se supprimer lui-même
		if ( createur.getIdParticipant().equals( idMembre ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.WARNING,
							"Vous ne pouvez pas vous supprimer vous-même de l'équipe." ) );
			return "redirect:/equipe/mienne";
		}

		Participant membre = participantRepository.findById( idMembre ).orElse( null );
		if ( membre == null || membre.getIdEquipe() == null
				|| !membre.getIdEquipe().equals( createur.getIdEquipe() ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Ce membre n'appartient pas à votre équipe." ) );
			return "redirect:/equipe/mienne";
		}

		String nomComplet = membre.getPrenom() + " " + membre.getNom();
		membre.setIdEquipe( null );
		membre.setValide( Boolean.FALSE );
		participantRepository.save( membre );

		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.SUCCESS,
						"<strong>" + nomComplet + "</strong> a été retiré de l'équipe." ) );
		return "redirect:/equipe/mienne";
	}

	// -------
	// Helpers
	// -------

	private Participant verifierCreateurOuRediriger( Principal principal, RedirectAttributes ra ) {

		Participant participant = getParticipantCourant( principal );
		if ( participant == null || participant.getIdEquipe() == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.WARNING, "Vous n'êtes membre d'aucune équipe." ) );
			return null;
		}

		Equipe equipe = equipeRepository.findById( participant.getIdEquipe() ).orElse( null );
		if ( equipe == null || equipe.getIdCreateur() == null
				|| !equipe.getIdCreateur().equals( participant.getIdParticipant() ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER,
							"Seul le créateur de l'équipe peut effectuer cette action." ) );
			return null;
		}

		return participant;
	}

	private Participant getParticipantCourant( Principal principal ) {

		if ( principal == null ) {
			return null;
		}

		String	pseudo	= principal.getName();
		Compte	compte	= compteRepository.findByPseudo( pseudo );
		if ( compte == null ) {
			compte = compteRepository.findByEmail( pseudo );
		}
		if ( compte == null ) {
			return null;
		}

		Participant participant = participantRepository.findByIdCompte( compte.getIdCompte() );
		if ( participant == null ) {
			participant = new Participant();
			participant.setIdCompte( compte.getIdCompte() );
			participant.setNom( compte.getPseudo() );
			participant.setPrenom( "" );
			participant.setValide( Boolean.TRUE );
			participant = participantRepository.save( participant );
		}

		return participant;
	}

}
