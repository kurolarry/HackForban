package hackathon.controller;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import hackathon.domain.Compte;
import hackathon.form.InscriptionForm;
import hackathon.repository.CompteRepository;
import hackathon.util.Alert;
import hackathon.service.CompteRoleSyncService;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class AuthController {

	private final CompteRepository	compteRepository;
	private final PasswordEncoder	passwordEncoder;
	private final CompteRoleSyncService compteRoleSyncService;

	// -------
	// Inscription publique
	// -------

	@GetMapping( "/inscription" )
	public String showInscription( Model model ) {
		model.addAttribute( "item", new InscriptionForm() );
		model.addAttribute( "activeStep", 1 );
		return "public/inscription.html";
	}

	@PostMapping( "/inscription" )
	public String submitInscription(
			@ModelAttribute( "item" ) InscriptionForm form,
			BindingResult result,
			Model model,
			RedirectAttributes ra ) {

		// Vérifier l'unicité du pseudo
		if ( compteRepository.findByPseudo( form.getPseudo() ) != null ) {
			result.rejectValue( "pseudo", "", "Ce pseudo est déjà utilisé" );
		}

		// Vérifier l'unicité de l'email
		if ( compteRepository.findByEmail( form.getEmail() ) != null ) {
			result.rejectValue( "email", "", "Cet email est déjà utilisé" );
		}

		// Vérifier que le mot de passe est saisi
		if ( form.getMotDePasse() == null || form.getMotDePasse().isBlank() ) {
			result.rejectValue( "motDePasse", "", "Le mot de passe est obligatoire" );
		}

		// Vérifier que le rôle est défini
		if ( form.getRole() == null || form.getRole().isEmpty() ) {
			result.rejectValue( "role", "", "Vous devez sélectionner un rôle" );
		}

		// Vérifier le profil saisi à l'étape 2
		if ( form.getNom() == null || form.getNom().isBlank() ) {
			result.rejectValue( "nom", "", "Le nom est obligatoire" );
		}
		if ( form.getPrenom() == null || form.getPrenom().isBlank() ) {
			result.rejectValue( "prenom", "", "Le prénom est obligatoire" );
		}

		// Afficher la page en cas d'erreurs
		if ( result.hasErrors() ) {
			boolean step1HasErrors = result.hasFieldErrors( "pseudo" ) || result.hasFieldErrors( "email" )
					|| result.hasFieldErrors( "motDePasse" ) || result.hasFieldErrors( "role" );
			model.addAttribute( "activeStep", step1HasErrors ? 1 : 2 );
			return "public/inscription.html";
		}

		Compte compte = new Compte();
		compte.setPseudo( form.getPseudo() );
		compte.setEmail( form.getEmail() );
		compte.setMotDePasse( form.getMotDePasse() );
		compte.setRole( form.getRole() );
		compte.setRoleAdmin( form.isRoleAdmin() || "ADMIN".equalsIgnoreCase( form.getRole() )
				|| "ADMINISTRATEUR".equalsIgnoreCase( form.getRole() ) );
		compte.setEmpreinteMdp( passwordEncoder.encode( form.getMotDePasse() ) );

		// Enregistrer le compte
		try {
			compteRoleSyncService.saveWithRoleProfile( compte, form.getNom(), form.getPrenom() );
		} catch ( IllegalStateException ex ) {
			result.rejectValue( "role", "", ex.getMessage() );
			model.addAttribute( "activeStep", 2 );
			return "public/inscription.html";
		}

		ra.addFlashAttribute( "alert",
				new Alert( Alert.Color.SUCCESS, "Compte créé avec succès ! Vous pouvez maintenant vous connecter." ) );
		return "redirect:/connexion";
	}

	// -------
	// Redirection post-login selon le rôle
	// -------

	@GetMapping( "/dashboard" )
	public String dashboard( RedirectAttributes ra ) {

		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if ( auth == null || !auth.isAuthenticated() ) {
			return "redirect:/connexion";
		}

		// Déterminer le rôle et rediriger
		String role = auth.getAuthorities().stream()
				.map( a -> a.getAuthority() )
				.filter( a -> !a.equals( "ROLE_USER" ) )
				.findFirst()
				.orElse( "ROLE_PARTICIPANT" );

		switch ( role ) {
		case "ROLE_ADMIN":
			return "redirect:/compte/list";
		case "ROLE_ORGANISATEUR":
			return "redirect:/organisateur/dashboard";
		case "ROLE_MENTOR":
			return "redirect:/mentor/dashboard";
		case "ROLE_JURY":
			return "redirect:/jury/dashboard";
		case "ROLE_PARTICIPANT":
			return "redirect:/participant/dashboard";
		default:
			return "redirect:/";
		}
	}

}
