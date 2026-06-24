package hackathon.domain;

import org.springframework.data.annotation.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode( of = { "idEquipe" } )
public class Equipe {

	@Id
	private Long idEquipe;

	private String	nom;
	private Long	idMentor;
	private Long	idHackathon;

	// Participant qui a créé l'équipe (référence id_participant)
	private Long	idCreateur;

	// Etat de validation de l'équipe par un organisateur
	private Boolean	valide;
}


