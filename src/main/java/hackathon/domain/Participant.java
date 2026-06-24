package hackathon.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode( of = { "idParticipant" } )
@Table( "participant" )
public class Participant {

	@Id
	@Column( "id_participant" )
	private Long idParticipant;

	@Column( "nom" )
	private String	nom;
	@Column( "prenom" )
	private String	prenom;
	@Column( "id_compte" )
	private Long	idCompte;
	@Column( "id_equipe" )
	private Long	idEquipe;

	// TRUE  = membre confirmé de l'équipe
	// FALSE = demande d'adhésion en attente du créateur
	@Column( "valide" )
	private Boolean	valide;
}
