package hackathon.controller;

import java.security.Principal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import hackathon.domain.Compte;
import hackathon.domain.Equipe;
import hackathon.domain.Hackathon;
import hackathon.domain.Participant;
import hackathon.service.ResultatsService;
import hackathon.repository.CompteRepository;
import hackathon.repository.EquipeRepository;
import hackathon.repository.HackathonRepository;
import hackathon.repository.ParticipantRepository;
import hackathon.util.Alert;
import jakarta.annotation.security.RolesAllowed;
import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping( "/participant" )
@RolesAllowed( { "PARTICIPANT", "ADMIN" } )
@RequiredArgsConstructor
public class ParticipantController {

	// -------
	// Composants injectés
	// -------

	private final CompteRepository		compteRepository;
	private final ParticipantRepository	participantRepository;
	private final EquipeRepository		equipeRepository;
	private final HackathonRepository	hackathonRepository;
	private final ResultatsService		resultatsService;

	// =======
	// Page Dashboard
	// =======

	@GetMapping( "/dashboard" )
	public String dashboard( Model model, Principal principal ) {

		List<Hackathon> hackathons = hackathonRepository.findAllByOrderByDateDebutDesc();
		Map<Long, Integer> nbEquipesParHackathon = new HashMap<>();
		for ( Hackathon hackathon : hackathons ) {
			nbEquipesParHackathon.put( hackathon.getIdHackathon(),
					equipeRepository.findByIdHackathonOrderByNomAsc( hackathon.getIdHackathon() ).size() );
		}
		model.addAttribute( "hackathons", hackathons );
		model.addAttribute( "nbEquipesParHackathon", nbEquipesParHackathon );

		// 2) Identifier le participant courant (s'il existe déjà)
		Participant participant = getParticipantCourant( principal );
		if ( participant != null ) {
			model.addAttribute( "participant", participant );
			model.addAttribute( "displayName", participant.getPrenom() + " " + participant.getNom() );
			model.addAttribute( "dejaInscritEquipe", participant.getIdEquipe() != null );
			if ( participant.getIdEquipe() != null ) {
				equipeRepository.findById( participant.getIdEquipe() ).ifPresent( equipeCourante -> {
					model.addAttribute( "equipeCourante", equipeCourante );
					model.addAttribute( "membresEquipeCourante",
							participantRepository.findByIdEquipe( equipeCourante.getIdEquipe() ) );
					model.addAttribute( "hackathonCourant",
							hackathonRepository.findById( equipeCourante.getIdHackathon() ).orElse( null ) );
					boolean estCreateur = equipeCourante.getIdCreateur() != null
							&& equipeCourante.getIdCreateur().equals( participant.getIdParticipant() );
					model.addAttribute( "estCreateur", estCreateur );
					if ( estCreateur ) {
						long nbDemandesEnAttente = participantRepository
								.countByIdEquipeAndValide( equipeCourante.getIdEquipe(), Boolean.FALSE );
						model.addAttribute( "nbDemandesEnAttente", nbDemandesEnAttente );
					}
				} );
			}
		}

		return "participant/dashboard.html";
	}

	@GetMapping( "/resultats" )
	public String resultats( Model model, Principal principal ) {
		Participant participant = getParticipantCourant( principal );
		if ( participant != null ) {
			model.addAttribute( "participant", participant );
			model.addAttribute( "displayName", participant.getPrenom() + " " + participant.getNom() );
			if ( participant.getIdEquipe() != null ) {
				equipeRepository.findById( participant.getIdEquipe() ).ifPresent( equipe -> {
					model.addAttribute( "equipeCourante", equipe );
					model.addAttribute( "hackathonCourant",
							hackathonRepository.findById( equipe.getIdHackathon() ).orElse( null ) );
				} );
			}
		}

		model.addAttribute( "hackathons", resultatsService.chargerResultats() );
		return "participant/resultats.html";
	}

	@GetMapping( "/hackathons/{idHackathon}" )
	public String equipesHackathon( @PathVariable( "idHackathon" ) Long idHackathon,
			Model model, Principal principal, RedirectAttributes ra ) {

		Hackathon hackathon = hackathonRepository.findById( idHackathon ).orElse( null );
		if ( hackathon == null ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER, "Hackathon introuvable." ) );
			return "redirect:/participant/dashboard";
		}

		Participant participant = getParticipantCourant( principal );
		if ( participant == null ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER, "Compte participant introuvable." ) );
			return "redirect:/participant/dashboard";
		}

		List<Equipe> equipes = equipeRepository.findByIdHackathonOrderByNomAsc( idHackathon );
		Map<Long, Long> nbMembresParEquipe = new HashMap<>();
		for ( Equipe equipe : equipes ) {
			nbMembresParEquipe.put( equipe.getIdEquipe(), equipeRepository.countMembres( equipe.getIdEquipe() ) );
		}

		boolean dejaInscritEquipe = participant.getIdEquipe() != null;
		if ( dejaInscritEquipe ) {
			Equipe equipeCourante = equipeRepository.findById( participant.getIdEquipe() ).orElse( null );
			if ( equipeCourante != null && equipeCourante.getIdHackathon() != null
					&& equipeCourante.getIdHackathon().equals( idHackathon ) ) {
				model.addAttribute( "alert", new Alert( Alert.Color.WARNING,
						"Vous êtes déjà inscrit dans une équipe de ce hackathon. Vous ne pouvez pas en rejoindre une autre." ) );
			} else {
				model.addAttribute( "alert", new Alert( Alert.Color.WARNING,
						"Vous êtes déjà inscrit dans une équipe. Vous ne pouvez pas rejoindre une autre équipe." ) );
			}
		}

		model.addAttribute( "hackathon", hackathon );
		model.addAttribute( "participant", participant );
		model.addAttribute( "dejaInscritEquipe", dejaInscritEquipe );
		model.addAttribute( "equipes", equipes );
		model.addAttribute( "nbMembresParEquipe", nbMembresParEquipe );
		model.addAttribute( "equipeCourante",
				participant.getIdEquipe() != null ? equipeRepository.findById( participant.getIdEquipe() ).orElse( null ) : null );
		model.addAttribute( "estCreateur",
				participant.getIdEquipe() != null && equipeRepository.findById( participant.getIdEquipe() ).map(
							team -> team.getIdCreateur() != null && team.getIdCreateur().equals( participant.getIdParticipant() ) )
						.orElse( false ) );

		return "participant/hackathon-equipes.html";
	}

	// =======
	// Fragment AJAX : panneau de droite avec les membres d'une équipe
	// =======

	@GetMapping( "/equipe/{id}/membres" )
	public String equipeMembres( @PathVariable( "id" ) Long idEquipe, Model model, Principal principal ) {

		Equipe equipe = equipeRepository.findById( idEquipe ).orElse( null );
		model.addAttribute( "equipe", equipe );
		model.addAttribute( "membres",
				equipe != null ? participantRepository.findByIdEquipe( idEquipe ) : Collections.emptyList() );

		// Indique si le participant connecté est déjà dans cette équipe
		Participant participant = getParticipantCourant( principal );
		boolean dejaDansUneEquipe = participant != null && participant.getIdEquipe() != null;
		boolean dejaDansCetteEquipe = participant != null
				&& idEquipe.equals( participant.getIdEquipe() );
		model.addAttribute( "dejaDansCetteEquipe", dejaDansCetteEquipe );
		model.addAttribute( "dejaDansUneEquipe", dejaDansUneEquipe );

		// Retourne uniquement le fragment HTML (panneau droit)
		return "participant/hackathon-equipes.html :: equipe-details";
	}

	// =======
	// Action : sélectionner une équipe
	// =======

	@PostMapping( "/equipe/select" )
	public String selectionnerEquipe(
			@RequestParam( "idEquipe" ) Long idEquipe,
			Principal principal,
			RedirectAttributes ra ) {

		// Vérifier l'existence de l'équipe
		Equipe equipe = equipeRepository.findById( idEquipe ).orElse( null );
		if ( equipe == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "L'équipe sélectionnée n'existe pas." ) );
			return "redirect:/participant/dashboard";
		}

		// Récupérer (ou créer) le participant lié au compte connecté
		Participant participant = getParticipantCourant( principal );
		if ( participant == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Aucun compte associé à ce participant." ) );
			return "redirect:/participant/dashboard";
		}

		if ( participant.getIdEquipe() != null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.WARNING,
						"Vous êtes déjà inscrit dans une équipe. Vous ne pouvez pas en rejoindre une autre." ) );
			return "redirect:/equipe/mienne";
		}

		// Mettre à jour le lien Participant -> Equipe
		// La demande passe en "en attente" jusqu'à la validation du créateur
		participant.setIdEquipe( idEquipe );
		participant.setValide( Boolean.FALSE );
		participantRepository.save( participant );

		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.INFO,
						"Votre demande d'adhésion à l'équipe <strong>" + equipe.getNom()
								+ "</strong> a bien été envoyée. En attente de validation par le créateur." ) );
		return "redirect:/equipe/mienne";
	}

	// -------
	// Helper : retrouve (ou crée) le Participant lié au compte connecté
	// -------

	private Participant getParticipantCourant( Principal principal ) {

		if ( principal == null ) {
			return null;
		}

		// Le principal.getName() = pseudo OU email (cf. SecurityService)
		String pseudo = principal.getName();
		Compte compte = compteRepository.findByPseudo( pseudo );
		if ( compte == null ) {
			compte = compteRepository.findByEmail( pseudo );
		}
		if ( compte == null ) {
			return null;
		}

		// Si la fiche Participant n'a pas encore été créée à l'inscription,
		// on la crée à la volée pour que le flux côté participant fonctionne.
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
