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
@EqualsAndHashCode( of = { "idOrganisateur" } )
@Table( "organisateur" )
public class Organisateur {

	@Id
	@Column( "id_organisateur" )
	private Long idOrganisateur;
	@Column( "nom" )
	private String nom;
	@Column( "prenom" )
	private String prenom;
	@Column( "id_compte" )
	private Long idCompte;
	@Column( "id_autorisation" )
	private Long idAutorisation;
}