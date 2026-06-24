package hackathon.controller;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.annotation.security.RolesAllowed;
import hackathon.domain.Equipe;
import hackathon.domain.Hackathon;
import hackathon.domain.Organisateur;
import hackathon.domain.Projet;
import hackathon.repository.EquipeRepository;
import hackathon.repository.HackathonRepository;
import hackathon.repository.OrganisateurRepository;
import hackathon.repository.ProjetRepository;
import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping( "/hackathons" )
@RolesAllowed( { "PARTICIPANT", "MENTOR", "JURY", "ORGANISATEUR", "ADMIN" } )
@RequiredArgsConstructor
public class HackathonController {

	private final HackathonRepository		hackathonRepository;
	private final OrganisateurRepository	organisateurRepository;
	private final EquipeRepository			equipeRepository;
	private final ProjetRepository			projetRepository;

	@GetMapping( { "", "/" } )
	public String list( Model model, Principal principal ) {
		List<Hackathon>		hackathons					= hackathonRepository.findAllByOrderByDateDebutDesc();
		Map<Long, String>	organisateurParHackathon	= new HashMap<>();
		Map<Long, Integer>	nbEquipesParHackathon		= new HashMap<>();
		Map<Long, Integer>	nbProjetsParHackathon		= new HashMap<>();

		for ( Hackathon hackathon : hackathons ) {
			Organisateur organisateur = organisateurRepository.findById( hackathon.getIdOrganisateur() ).orElse( null );
			organisateurParHackathon.put( hackathon.getIdHackathon(),
					organisateur != null ? organisateur.getPrenom() + " " + organisateur.getNom() : "Organisateur" );

			List<Equipe> equipes = equipeRepository.findByIdHackathonOrderByNomAsc( hackathon.getIdHackathon() );
			nbEquipesParHackathon.put( hackathon.getIdHackathon(), equipes.size() );

			int nbProjets = 0;
			for ( Equipe equipe : equipes ) {
				if ( projetRepository.findByIdEquipe( equipe.getIdEquipe() ) != null ) {
					nbProjets++;
				}
			}
			nbProjetsParHackathon.put( hackathon.getIdHackathon(), nbProjets );
		}

		model.addAttribute( "hackathons", hackathons );
		model.addAttribute( "organisateurParHackathon", organisateurParHackathon );
		model.addAttribute( "nbEquipesParHackathon", nbEquipesParHackathon );
		model.addAttribute( "nbProjetsParHackathon", nbProjetsParHackathon );
		return "hackathon/list.html";
	}

	@GetMapping( "/{idHackathon}" )
	public String detail( @PathVariable( "idHackathon" ) Long idHackathon, Model model ) {
		Hackathon hackathon = hackathonRepository.findById( idHackathon ).orElse( null );
		if ( hackathon == null ) {
			return "redirect:/hackathons";
		}

		Organisateur		organisateur	= organisateurRepository.findById( hackathon.getIdOrganisateur() )
				.orElse( null );
		List<Equipe>		equipes			= equipeRepository.findByIdHackathonOrderByNomAsc( idHackathon );
		Map<Long, Projet>	projetParEquipe	= new HashMap<>();
		for ( Equipe equipe : equipes ) {
			Projet projet = projetRepository.findByIdEquipe( equipe.getIdEquipe() );
			if ( projet != null ) {
				projetParEquipe.put( equipe.getIdEquipe(), projet );
			}
		}

		model.addAttribute( "hackathon", hackathon );
		model.addAttribute( "organisateur", organisateur );
		model.addAttribute( "equipes", equipes );
		model.addAttribute( "projetParEquipe", projetParEquipe );
		return "hackathon/detail.html";
	}

}
