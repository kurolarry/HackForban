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
@EqualsAndHashCode( of = { "idJury" } )
@Table( "jury" )
public class Jury {
	@Id
	@Column( "id_jury" )
	private Long idJury;

	@Column( "nom" )
	private String	nom;
	@Column( "prenom" )
	private String	prenom;
	@Column( "email" )
	private String	email;
	@Column( "id_compte" )
	private Long	idCompte;
}
