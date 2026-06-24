package hackathon.controller;

import java.time.LocalDate;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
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
import hackathon.domain.Participant;
import hackathon.domain.Mentor;
import hackathon.domain.Projet;
import hackathon.domain.Organisateur;
import hackathon.repository.CompteRepository;
import hackathon.repository.EquipeRepository;
import hackathon.repository.HackathonRepository;
import hackathon.repository.MentorRepository;
import hackathon.repository.JuryRepository;
import hackathon.repository.OrganisateurRepository;
import hackathon.repository.ParticipantRepository;
import hackathon.repository.ProjetRepository;
import hackathon.service.CompteRoleSyncService;
import hackathon.service.ResultatsService;
import hackathon.util.Alert;
import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping( "/organisateur" )
@RolesAllowed( { "ORGANISATEUR", "ADMIN" } )
@RequiredArgsConstructor
public class OrganisateurController {

	private final CompteRepository compteRepository;
	private final OrganisateurRepository organisateurRepository;
	private final HackathonRepository hackathonRepository;
	private final EquipeRepository equipeRepository;
	private final ProjetRepository projetRepository;
	private final ParticipantRepository participantRepository;
	private final JuryRepository juryRepository;
	private final MentorRepository mentorRepository;
	private final CompteRoleSyncService compteRoleSyncService;
	private final ResultatsService resultatsService;

	@GetMapping( "/dashboard" )
	public String dashboard( Model model, Principal principal ) {
		if ( principal != null ) {
			var compte = trouverCompteCourant( principal );
			if ( compte == null ) {
				model.addAttribute( "username", principal.getName() );
				return "organisateur/dashboard.html";
			}
			model.addAttribute( "username", compte.getPseudo() );
			Organisateur organisateur = organisateurRepository.findByIdCompte( compte.getIdCompte() );
			if ( compte != null ) {
				model.addAttribute( "displayName", organisateur != null ? organisateur.getPrenom() + " " + organisateur.getNom() : compte.getPseudo() );
				if ( organisateur != null ) {
					List<Hackathon> hackathons = hackathonRepository.findByIdOrganisateur( organisateur.getIdOrganisateur() );
					LocalDate aujourdHui = LocalDate.now();
					int hackathonsActifs = 0;
					int equipesInscrites = 0;
					int participantsInscrits = 0;
					int projetsSoumis = 0;

					for ( Hackathon hackathon : hackathons ) {
						if ( hackathon.getDateDebut() != null && hackathon.getDateFin() != null
								&& !aujourdHui.isBefore( hackathon.getDateDebut() )
								&& !aujourdHui.isAfter( hackathon.getDateFin() ) ) {
							hackathonsActifs++;
						}

						List<Equipe> equipes = equipeRepository.findByIdHackathonOrderByNomAsc( hackathon.getIdHackathon() );
						equipesInscrites += equipes.size();

						for ( Equipe equipe : equipes ) {
							participantsInscrits += participantRepository.findByIdEquipe( equipe.getIdEquipe() ).size();
							if ( projetRepository.findByIdEquipe( equipe.getIdEquipe() ) != null ) {
								projetsSoumis++;
							}
						}
					}

					model.addAttribute( "ownHackathonCount", hackathons.size() );
					model.addAttribute( "activeHackathonCount", hackathonsActifs );
					model.addAttribute( "registeredTeamCount", equipesInscrites );
					model.addAttribute( "participantCount", participantsInscrits );
					model.addAttribute( "submittedProjectCount", projetsSoumis );
				}
			}
		}
		return "organisateur/dashboard.html";
	}

	@GetMapping( "/hackathons" )
	public String hackathons( Model model, Principal principal, RedirectAttributes ra ) {
		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		List<Hackathon> hackathons = hackathonRepository.findByIdOrganisateur( organisateur.getIdOrganisateur() );
		Map<Long, Integer> nbEquipesParHackathon = new HashMap<>();
		Map<Long, Integer> nbProjetsParHackathon = new HashMap<>();
		for ( Hackathon hackathon : hackathons ) {
			var equipes = equipeRepository.findByIdHackathonOrderByNomAsc( hackathon.getIdHackathon() );
			nbEquipesParHackathon.put( hackathon.getIdHackathon(), equipes.size() );
			int nbProjets = 0;
			for ( var equipe : equipes ) {
				if ( projetRepository.findByIdEquipe( equipe.getIdEquipe() ) != null ) {
					nbProjets++;
				}
			}
			nbProjetsParHackathon.put( hackathon.getIdHackathon(), nbProjets );
		}

		model.addAttribute( "organisateur", organisateur );
		model.addAttribute( "hackathons", hackathons );
		model.addAttribute( "nbEquipesParHackathon", nbEquipesParHackathon );
		model.addAttribute( "nbProjetsParHackathon", nbProjetsParHackathon );
		return "organisateur/hackathons.html";
	}

	@GetMapping( "/equipes" )
	public String equipes( Model model, Principal principal, RedirectAttributes ra ) {
		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		List<Hackathon> hackathons = hackathonRepository.findByIdOrganisateur( organisateur.getIdOrganisateur() );
		List<HackathonEquipesView> vuesHackathons = new ArrayList<>();
		List<Mentor> mentors = mentorRepository.findAllByOrderByNomAscPrenomAsc();
		for ( Hackathon hackathon : hackathons ) {
			List<Equipe> equipes = equipeRepository.findByIdHackathonOrderByNomAsc( hackathon.getIdHackathon() );
			List<EquipeVue> vuesEquipes = new ArrayList<>();
			for ( Equipe equipe : equipes ) {
				List<Participant> membres = participantRepository.findByIdEquipe( equipe.getIdEquipe() );
				Mentor mentor = equipe.getIdMentor() != null ? mentorRepository.findById( equipe.getIdMentor() ).orElse( null ) : null;
				vuesEquipes.add( new EquipeVue( equipe, mentor, membres, (int) membresConfirmesCount( membres ), (int) membresEnAttenteCount( membres ) ) );
			}
			vuesHackathons.add( new HackathonEquipesView( hackathon, vuesEquipes ) );
		}

		model.addAttribute( "organisateur", organisateur );
		model.addAttribute( "hackathons", vuesHackathons );
		model.addAttribute( "mentors", mentors );
		return "organisateur/equipes.html";
	}

	@GetMapping( "/resultats" )
	public String resultats( Model model, Principal principal, RedirectAttributes ra ) {
		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		model.addAttribute( "organisateur", organisateur );
		model.addAttribute( "hackathons", resultatsService.chargerResultats( hackathonRepository.findByIdOrganisateur( organisateur.getIdOrganisateur() ) ) );
		return "organisateur/resultats.html";
	}

	@PostMapping( "/equipes/{id}/mentor/assigner" )
	public String assignerMentor( @PathVariable( "id" ) Long idEquipe,
			@RequestParam( "idMentor" ) Long idMentor, Principal principal, RedirectAttributes ra ) {

		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		Equipe equipe = equipeRepository.findById( idEquipe ).orElse( null );
		if ( equipe == null ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER, "Équipe introuvable." ) );
			return "redirect:/organisateur/equipes";
		}

		Hackathon hackathon = hackathonRepository.findById( equipe.getIdHackathon() ).orElse( null );
		if ( hackathon == null || !organisateur.getIdOrganisateur().equals( hackathon.getIdOrganisateur() ) ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER,
					"Vous ne pouvez modifier que les équipes de vos hackathons." ) );
			return "redirect:/organisateur/equipes";
		}

		Mentor mentor = mentorRepository.findById( idMentor ).orElse( null );
		if ( mentor == null ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER, "Mentor introuvable." ) );
			return "redirect:/organisateur/equipes";
		}

		equipe.setIdMentor( mentor.getIdMentor() );
		equipeRepository.save( equipe );
		ra.addFlashAttribute( "alert", new Alert( Alert.Color.SUCCESS,
				"Le mentor " + mentor.getPrenom() + " " + mentor.getNom() + " a été assigné à l'équipe." ) );
		return "redirect:/organisateur/equipes";
	}

	@PostMapping( "/equipes/{id}/mentor/retirer" )
	public String retirerMentor( @PathVariable( "id" ) Long idEquipe, Principal principal, RedirectAttributes ra ) {

		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		Equipe equipe = equipeRepository.findById( idEquipe ).orElse( null );
		if ( equipe == null ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER, "Équipe introuvable." ) );
			return "redirect:/organisateur/equipes";
		}

		Hackathon hackathon = hackathonRepository.findById( equipe.getIdHackathon() ).orElse( null );
		if ( hackathon == null || !organisateur.getIdOrganisateur().equals( hackathon.getIdOrganisateur() ) ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER,
					"Vous ne pouvez modifier que les équipes de vos hackathons." ) );
			return "redirect:/organisateur/equipes";
		}

		equipe.setIdMentor( null );
		equipeRepository.save( equipe );
		ra.addFlashAttribute( "alert", new Alert( Alert.Color.SUCCESS, "Le mentor a été retiré de l'équipe." ) );
		return "redirect:/organisateur/equipes";
	}

	@GetMapping( "/hackathons/nouveau" )
	public String nouveauHackathon( Model model, Principal principal, RedirectAttributes ra ) {
		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}
		model.addAttribute( "item", new Hackathon() );
		model.addAttribute( "etapeConfirmation", Boolean.FALSE );
		return "organisateur/hackathon-form.html";
	}

	@GetMapping( "/hackathons/{id}/jurys" )
	public String gererJurysHackathon( @PathVariable( "id" ) Long idHackathon, Model model,
			Principal principal, RedirectAttributes ra ) {

		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		Hackathon hackathon = getHackathonIfOwnedByOrganisateur( idHackathon, organisateur, ra );
		if ( hackathon == null ) {
			return "redirect:/organisateur/hackathons";
		}

		List<Jury> jurysAssignes = juryRepository.findAssignedByHackathon( idHackathon );
		List<Jury> jurysDisponibles = juryRepository.findNotAssignedByHackathon( idHackathon );

		model.addAttribute( "hackathon", hackathon );
		model.addAttribute( "jurysAssignes", jurysAssignes );
		model.addAttribute( "jurysDisponibles", jurysDisponibles );
		return "organisateur/hackathon-jurys.html";
	}

	@PostMapping( "/hackathons/{id}/jurys/assigner" )
	public String assignerJury( @PathVariable( "id" ) Long idHackathon,
			@RequestParam( "idJury" ) Long idJury, Principal principal, RedirectAttributes ra ) {

		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		Hackathon hackathon = getHackathonIfOwnedByOrganisateur( idHackathon, organisateur, ra );
		if ( hackathon == null ) {
			return "redirect:/organisateur/hackathons";
		}

		Jury jury = juryRepository.findById( idJury ).orElse( null );
		if ( jury == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Jury introuvable." ) );
			return "redirect:/organisateur/hackathons/" + idHackathon + "/jurys";
		}

		if ( hackathonRepository.isJuryAssigned( idHackathon, idJury ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.INFO, "Ce jury est déjà assigné à ce hackathon." ) );
			return "redirect:/organisateur/hackathons/" + idHackathon + "/jurys";
		}

		hackathonRepository.assignJury( idHackathon, idJury );
		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.SUCCESS,
						"Le jury " + jury.getPrenom() + " " + jury.getNom() + " a été assigné." ) );
		return "redirect:/organisateur/hackathons/" + idHackathon + "/jurys";
	}

	@PostMapping( "/hackathons/{id}/jurys/desassigner" )
	public String desassignerJury( @PathVariable( "id" ) Long idHackathon,
			@RequestParam( "idJury" ) Long idJury, Principal principal, RedirectAttributes ra ) {

		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		Hackathon hackathon = getHackathonIfOwnedByOrganisateur( idHackathon, organisateur, ra );
		if ( hackathon == null ) {
			return "redirect:/organisateur/hackathons";
		}

		Jury jury = juryRepository.findById( idJury ).orElse( null );
		if ( jury == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Jury introuvable." ) );
			return "redirect:/organisateur/hackathons/" + idHackathon + "/jurys";
		}

		if ( !hackathonRepository.isJuryAssigned( idHackathon, idJury ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.INFO, "Ce jury n'est pas assigné à ce hackathon." ) );
			return "redirect:/organisateur/hackathons/" + idHackathon + "/jurys";
		}

		hackathonRepository.unassignJury( idHackathon, idJury );
		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.SUCCESS,
						"Le jury " + jury.getPrenom() + " " + jury.getNom() + " a été retiré." ) );
		return "redirect:/organisateur/hackathons/" + idHackathon + "/jurys";
	}

	@PostMapping( "/hackathons/nouveau" )
	public String enregistrerHackathon( @ModelAttribute( "item" ) Hackathon item, Model model,
			Principal principal, RedirectAttributes ra ) {

		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		if ( !validerHackathon( item, model ) ) {
			model.addAttribute( "etapeConfirmation", Boolean.FALSE );
			return "organisateur/hackathon-form.html";
		}

		model.addAttribute( "item", item );
		model.addAttribute( "etapeConfirmation", Boolean.TRUE );
		return "organisateur/hackathon-confirmation.html";
	}

	@PostMapping( "/hackathons/nouveau/confirmer" )
	public String confirmerHackathon( @ModelAttribute( "item" ) Hackathon item, Model model,
			Principal principal, RedirectAttributes ra ) {

		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		if ( !validerHackathon( item, model ) ) {
			model.addAttribute( "etapeConfirmation", Boolean.FALSE );
			return "organisateur/hackathon-form.html";
		}

		item.setIdOrganisateur( organisateur.getIdOrganisateur() );
		hackathonRepository.save( item );

		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.SUCCESS, "Hackathon créé avec succès." ) );
		return "redirect:/organisateur/hackathons";
	}

	@PostMapping( "/hackathons/{id}/supprimer" )
	public String supprimerHackathon( @PathVariable( "id" ) Long idHackathon,
			Principal principal, RedirectAttributes ra ) {

		Organisateur organisateur = getOrganisateurCourant( principal, ra );
		if ( organisateur == null ) {
			return "redirect:/organisateur/dashboard";
		}

		Hackathon hackathon = hackathonRepository.findById( idHackathon ).orElse( null );
		if ( hackathon == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Hackathon introuvable." ) );
			return "redirect:/organisateur/hackathons";
		}

		if ( !organisateur.getIdOrganisateur().equals( hackathon.getIdOrganisateur() ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Vous n'êtes pas autorisé à supprimer ce hackathon." ) );
			return "redirect:/organisateur/hackathons";
		}

		List<Equipe> equipes = equipeRepository.findByIdHackathonOrderByNomAsc( idHackathon );
		if ( !equipes.isEmpty() ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.WARNING,
							"Suppression impossible: ce hackathon contient déjà des équipes." ) );
			return "redirect:/organisateur/hackathons";
		}

		hackathonRepository.delete( hackathon );
		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.SUCCESS, "Hackathon supprimé avec succès." ) );
		return "redirect:/organisateur/hackathons";
	}

	private Compte trouverCompteCourant( Principal principal ) {
		if ( principal == null ) {
			return null;
		}
		var pseudo = principal.getName();
		var compte = compteRepository.findByPseudo( pseudo );
		if ( compte == null ) {
			compte = compteRepository.findByEmail( pseudo );
		}
		return compte;
	}

	private Organisateur getOrganisateurCourant( Principal principal, RedirectAttributes ra ) {
		Compte compte = trouverCompteCourant( principal );
		if ( compte == null ) {
			ra.addFlashAttribute( "alert", new Alert( Alert.Color.DANGER, "Compte introuvable." ) );
			return null;
		}
		Organisateur organisateur = organisateurRepository.findByIdCompte( compte.getIdCompte() );
		if ( organisateur == null ) {
			compteRoleSyncService.saveWithRoleProfile( compte );
			organisateur = organisateurRepository.findByIdCompte( compte.getIdCompte() );
			if ( organisateur == null ) {
				ra.addFlashAttribute( "alert",
						new Alert( Alert.Color.DANGER,
								"Aucun profil organisateur n'est associé à ce compte." ) );
			}
		}
		return organisateur;
	}

	private boolean validerHackathon( Hackathon item, Model model ) {
		boolean valide = true;

		if ( item.getNom() == null || item.getNom().isBlank() ) {
			model.addAttribute( "nomError", "Le nom du hackathon est obligatoire" );
			valide = false;
		}
		if ( item.getDescription() == null || item.getDescription().isBlank() ) {
			model.addAttribute( "descriptionError", "La description est obligatoire" );
			valide = false;
		}
		if ( item.getLieu() == null || item.getLieu().isBlank() ) {
			model.addAttribute( "lieuError", "Le lieu est obligatoire" );
			valide = false;
		}
		if ( item.getDateDebut() == null ) {
			model.addAttribute( "dateDebutError", "La date de début est obligatoire" );
			valide = false;
		}
		if ( item.getDateFin() == null ) {
			model.addAttribute( "dateFinError", "La date de fin est obligatoire" );
			valide = false;
		}

		if ( item.getDateDebut() != null && item.getDateFin() != null
				&& !item.getDateFin().isAfter( item.getDateDebut() ) ) {
			model.addAttribute( "dateFinError", "La date de fin doit être postérieure à la date de début" );
			valide = false;
		}

		return valide;
	}

	private Hackathon getHackathonIfOwnedByOrganisateur( Long idHackathon, Organisateur organisateur,
			RedirectAttributes ra ) {
		Hackathon hackathon = hackathonRepository.findById( idHackathon ).orElse( null );
		if ( hackathon == null ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER, "Hackathon introuvable." ) );
			return null;
		}

		if ( !organisateur.getIdOrganisateur().equals( hackathon.getIdOrganisateur() ) ) {
			ra.addFlashAttribute( "alert",
					new Alert( Alert.Color.DANGER,
							"Vous ne pouvez gérer que les jurys de vos propres hackathons." ) );
			return null;
		}

		return hackathon;
	}

	private long membresConfirmesCount( List<Participant> membres ) {
		return membres.stream()
				.filter( membre -> Boolean.TRUE.equals( membre.getValide() ) )
				.count();
	}

	private long membresEnAttenteCount( List<Participant> membres ) {
		return membres.stream()
				.filter( membre -> !Boolean.TRUE.equals( membre.getValide() ) )
				.count();
	}

	private record HackathonEquipesView( Hackathon hackathon, List<EquipeVue> equipes ) {
	}

	private record EquipeVue( Equipe equipe, Mentor mentor, List<Participant> membres, int membresConfirmes,
			int membresEnAttente ) {
	}

}
