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
@EqualsAndHashCode( of = { "idAdmin" } )
@Table( "administrateur" )
public class Administrateur {

	@Id
	@Column( "id_admin" )
	private Long idAdmin;
	@Column( "nom" )
	private String nom;
	@Column( "prenom" )
	private String prenom;
	@Column( "id_compte" )
	private Long idCompte;

}