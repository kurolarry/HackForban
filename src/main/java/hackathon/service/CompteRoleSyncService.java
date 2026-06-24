package hackathon.service;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import hackathon.domain.Administrateur;
import hackathon.domain.Compte;
import hackathon.domain.Jury;
import hackathon.domain.Mentor;
import hackathon.domain.Organisateur;
import hackathon.domain.Participant;
import hackathon.repository.AdministrateurRepository;
import hackathon.repository.CompteRepository;
import hackathon.repository.JuryRepository;
import hackathon.repository.MentorRepository;
import hackathon.repository.OrganisateurRepository;
import hackathon.repository.ParticipantRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CompteRoleSyncService {

	private final CompteRepository compteRepository;
	private final AdministrateurRepository administrateurRepository;
	private final OrganisateurRepository organisateurRepository;
	private final MentorRepository mentorRepository;
	private final JuryRepository juryRepository;
	private final ParticipantRepository participantRepository;
	private final JdbcTemplate jdbcTemplate;

	@Transactional
	public Compte saveWithRoleProfile( Compte compte ) {
		Compte savedCompte = compteRepository.save( compte );
		synchroniserProfilRole( savedCompte, null, null );
		return savedCompte;
	}

	@Transactional
	public Compte saveWithRoleProfile( Compte compte, String nom, String prenom ) {
		Compte savedCompte = compteRepository.save( compte );
		synchroniserProfilRole( savedCompte, nom, prenom );
		return savedCompte;
	}

	private void synchroniserProfilRole( Compte compte, String nom, String prenom ) {
		String role = normaliserRole( compte );
		if ( role == null ) {
			return;
		}

		switch ( role ) {
		case "PARTICIPANT":
			synchroniserParticipant( compte, nom, prenom );
			break;
		case "MENTOR":
			synchroniserMentor( compte, nom, prenom );
			break;
		case "JURY":
			synchroniserJury( compte, nom, prenom );
			break;
		case "ORGANISATEUR":
			synchroniserOrganisateur( compte, nom, prenom );
			break;
		case "ADMIN":
		case "ADMINISTRATEUR":
			synchroniserAdministrateur( compte, nom, prenom );
			break;
		default:
			break;
		}
	}

	private void synchroniserAdministrateur( Compte compte, String nom, String prenom ) {
		Administrateur administrateur = administrateurRepository.findByIdCompte( compte.getIdCompte() );
		if ( administrateur == null ) {
			administrateur = new Administrateur();
			administrateur.setNom( valeurParDefaut( nom, valeurParDefaut( compte.getPseudo(), "Administrateur" ) ) );
			administrateur.setPrenom( valeurParDefaut( prenom, "" ) );
			administrateur.setIdCompte( compte.getIdCompte() );
			administrateurRepository.save( administrateur );
		}
	}

	private void synchroniserOrganisateur( Compte compte, String nom, String prenom ) {
		Organisateur organisateur = organisateurRepository.findByIdCompte( compte.getIdCompte() );
		if ( organisateur == null ) {
			Long idAutorisation = obtenirOuCreerAutorisation();
			organisateur = new Organisateur();
			organisateur.setNom( valeurParDefaut( nom, valeurParDefaut( compte.getPseudo(), "Organisateur" ) ) );
			organisateur.setPrenom( valeurParDefaut( prenom, "" ) );
			organisateur.setIdCompte( compte.getIdCompte() );
			organisateur.setIdAutorisation( idAutorisation );
			organisateurRepository.save( organisateur );
		}
	}

	private void synchroniserMentor( Compte compte, String nom, String prenom ) {
		Mentor mentor = mentorRepository.findByIdCompte( compte.getIdCompte() );
		if ( mentor == null ) {
			mentor = new Mentor();
			mentor.setNom( valeurParDefaut( nom, valeurParDefaut( compte.getPseudo(), "Mentor" ) ) );
			mentor.setPrenom( valeurParDefaut( prenom, "" ) );
			mentor.setEmail( compte.getEmail() );
			mentor.setIdCompte( compte.getIdCompte() );
			mentorRepository.save( mentor );
		}
	}

	private void synchroniserJury( Compte compte, String nom, String prenom ) {
		Jury jury = juryRepository.findByIdCompte( compte.getIdCompte() );
		if ( jury == null ) {
			jury = new Jury();
			jury.setNom( valeurParDefaut( nom, valeurParDefaut( compte.getPseudo(), "Jury" ) ) );
			jury.setPrenom( valeurParDefaut( prenom, "" ) );
			jury.setEmail( compte.getEmail() );
			jury.setIdCompte( compte.getIdCompte() );
			juryRepository.save( jury );
		}
	}

	private void synchroniserParticipant( Compte compte, String nom, String prenom ) {
		Participant participant = participantRepository.findByIdCompte( compte.getIdCompte() );
		if ( participant == null ) {
			participant = new Participant();
			participant.setNom( valeurParDefaut( nom, valeurParDefaut( compte.getPseudo(), "Participant" ) ) );
			participant.setPrenom( valeurParDefaut( prenom, "" ) );
			participant.setIdCompte( compte.getIdCompte() );
			participant.setValide( Boolean.TRUE );
			participantRepository.save( participant );
		}
	}

	private Long trouverAutorisationDisponible() {
		try {
			return jdbcTemplate.queryForObject(
					"SELECT id_autorisation FROM autorisation ORDER BY id_autorisation DESC LIMIT 1",
					Long.class );
		} catch ( EmptyResultDataAccessException ex ) {
			return null;
		}
	}

	private Long obtenirOuCreerAutorisation() {
		Long idAutorisation = trouverAutorisationDisponible();
		if ( idAutorisation != null ) {
			return idAutorisation;
		}

		Long idAdmin = trouverAdministrateurDisponible();
		if ( idAdmin == null ) {
			throw new IllegalStateException( "Aucun administrateur n'est disponible pour créer une autorisation" );
		}

		return jdbcTemplate.queryForObject(
				"INSERT INTO autorisation (type_autorisation, date_debut, date_fin, id_admin) VALUES (?, CURRENT_DATE, CURRENT_DATE + 365, ?) RETURNING id_autorisation",
				Long.class,
				"ORGANISATION_HACKATHON",
				idAdmin );
	}

	private Long trouverAdministrateurDisponible() {
		try {
			return jdbcTemplate.queryForObject(
					"SELECT id_admin FROM administrateur ORDER BY id_admin ASC LIMIT 1",
					Long.class );
		} catch ( EmptyResultDataAccessException ex ) {
			return null;
		}
	}

	private String normaliserRole( Compte compte ) {
		if ( compte == null ) {
			return null;
		}
		if ( compte.isRoleAdmin() ) {
			return "ADMIN";
		}
		if ( compte.getRole() == null ) {
			return null;
		}
		return compte.getRole().trim().toUpperCase();
	}

	private String valeurParDefaut( String valeur, String fallback ) {
		if ( valeur == null || valeur.isBlank() ) {
			return fallback;
		}
		return valeur.trim();
	}

}