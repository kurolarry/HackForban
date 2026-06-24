package hackathon.controller;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.annotation.security.RolesAllowed;
import lombok.RequiredArgsConstructor;

import hackathon.domain.Compte;
import hackathon.domain.Equipe;
import hackathon.domain.Hackathon;
import hackathon.domain.Mentor;
import hackathon.repository.CompteRepository;
import hackathon.repository.EquipeRepository;
import hackathon.repository.HackathonRepository;
import hackathon.repository.MentorRepository;
import hackathon.repository.ProjetRepository;
import hackathon.service.CompteRoleSyncService;

@Controller
@RequestMapping( "/mentor" )
@RolesAllowed( { "MENTOR", "ADMIN" } )
@RequiredArgsConstructor
public class MentorController {

	private final CompteRepository		compteRepository;
	private final CompteRoleSyncService	compteRoleSyncService;
	private final EquipeRepository		equipeRepository;
	private final HackathonRepository	hackathonRepository;
	private final MentorRepository		mentorRepository;
	private final ProjetRepository		projetRepository;

	@GetMapping( "/dashboard" )
	public String dashboard( Model model, Principal principal ) {
		Mentor mentor = getMentorCourant( principal, model );
		if ( mentor == null ) {
			model.addAttribute( "assignedCount", 0 );
			model.addAttribute( "participantCount", 0 );
			model.addAttribute( "projectCount", 0 );
			model.addAttribute( "hackathonCount", 0 );
			model.addAttribute( "equipesRecentes", List.of() );
			return "mentor/dashboard.html";
		}

		chargerStatistiquesMentor( model, mentor );
		return "mentor/dashboard.html";
	}

	@GetMapping( "/checkins" )
	public String checkins() {
		return "redirect:/mentor/equipes";
	}

	@GetMapping( "/bien-etre" )
	public String bienEtre() {
		return "redirect:/mentor/equipes";
	}

	@GetMapping( "/incidents" )
	public String incidents() {
		return "redirect:/mentor/equipes";
	}

	@GetMapping( "/messages" )
	public String messages() {
		return "redirect:/mentor/equipes";
	}

	@GetMapping( "/equipes" )
	public String equipes( Model model, Principal principal ) {
		Mentor mentor = getMentorCourant( principal, model );
		if ( mentor == null ) {
			return "redirect:/mentor/dashboard";
		}

		chargerStatistiquesMentor( model, mentor );
		List<Equipe>			equipesAssignees		= equipeRepository
				.findByIdMentorOrderByNomAsc( mentor.getIdMentor() );
		Map<Long, Hackathon>	hackathonParEquipe		= new HashMap<>();
		Map<Long, Long>			membresParEquipe		= new HashMap<>();
		Map<Long, Boolean>		projetDeposeParEquipe	= new HashMap<>();
		for ( Equipe equipe : equipesAssignees ) {
			hackathonParEquipe.put( equipe.getIdEquipe(),
					hackathonRepository.findById( equipe.getIdHackathon() ).orElse( null ) );
			membresParEquipe.put( equipe.getIdEquipe(), (long) equipeRepository.countMembres( equipe.getIdEquipe() ) );
			projetDeposeParEquipe.put( equipe.getIdEquipe(),
					equipeRepository.findById( equipe.getIdEquipe() ).isPresent()
							&& hackathonRepository.findById( equipe.getIdHackathon() ).isPresent()
							&& projetRepository.findByIdEquipe( equipe.getIdEquipe() ) != null );
		}

		model.addAttribute( "equipesAssignees", equipesAssignees );
		model.addAttribute( "hackathonParEquipe", hackathonParEquipe );
		model.addAttribute( "membresParEquipe", membresParEquipe );
		model.addAttribute( "projetDeposeParEquipe", projetDeposeParEquipe );
		return "mentor/equipes.html";
	}

	private void chargerStatistiquesMentor( Model model, Mentor mentor ) {
		List<Equipe>			equipesAssignees	= equipeRepository
				.findByIdMentorOrderByNomAsc( mentor.getIdMentor() );
		Map<Long, Hackathon>	hackathonsDistincts	= new HashMap<>();
		Map<Long, String>		hackathonParEquipe	= new HashMap<>();
		int						participants		= 0;
		int						projets				= 0;
		for ( Equipe equipe : equipesAssignees ) {
			if ( equipe.getIdHackathon() != null ) {
				Hackathon hackathon = hackathonRepository.findById( equipe.getIdHackathon() ).orElse( null );
				hackathonsDistincts.put( equipe.getIdHackathon(), hackathon );
				hackathonParEquipe.put( equipe.getIdEquipe(), hackathon != null ? hackathon.getNom() : "Hackathon" );
			}
			participants += equipeRepository.countMembres( equipe.getIdEquipe() );
			if ( projetRepository.findByIdEquipe( equipe.getIdEquipe() ) != null ) {
				projets++;
			}
		}

		model.addAttribute( "assignedCount", equipesAssignees.size() );
		model.addAttribute( "participantCount", participants );
		model.addAttribute( "projectCount", projets );
		model.addAttribute( "hackathonCount", hackathonsDistincts.size() );
		model.addAttribute( "equipesRecentes", equipesAssignees.stream().limit( 3 ).toList() );
		model.addAttribute( "hackathonParEquipe", hackathonParEquipe );
		model.addAttribute( "displayName", mentor.getPrenom() + " " + mentor.getNom() );
	}

	private Mentor getMentorCourant( Principal principal, Model model ) {
		if ( principal == null ) {
			return null;
		}

		String	pseudo	= principal.getName();
		Compte	compte	= compteRepository.findByPseudo( pseudo );
		if ( compte == null ) {
			compte = compteRepository.findByEmail( pseudo );
		}
		if ( compte == null ) {
			if ( model != null ) {
				model.addAttribute( "username", pseudo );
			}
			return null;
		}

		if ( model != null ) {
			model.addAttribute( "username", compte.getPseudo() );
		}

		Mentor mentor = mentorRepository.findByIdCompte( compte.getIdCompte() );
		if ( mentor == null ) {
			compteRoleSyncService.saveWithRoleProfile( compte );
			mentor = mentorRepository.findByIdCompte( compte.getIdCompte() );
		}
		if ( mentor != null && model != null ) {
			model.addAttribute( "displayName", mentor.getPrenom() + " " + mentor.getNom() );
		}
		return mentor;
	}

}
