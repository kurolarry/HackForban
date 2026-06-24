package hackathon.domain;

import java.time.LocalDate;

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
@EqualsAndHashCode( of = { "idHackathon" } )
@Table( "hackathon" )
public class Hackathon {

	@Id
	@Column( "id_hackathon" )
	private Long idHackathon;

	@Column( "description" )
	private String description;

	@Column( "nom" )
	private String nom;

	@Column( "date_debut" )
	private LocalDate dateDebut;

	@Column( "date_fin" )
	private LocalDate dateFin;

	@Column( "lieu" )
	private String lieu;

	@Column( "id_organisateur" )
	private Long idOrganisateur;

}
