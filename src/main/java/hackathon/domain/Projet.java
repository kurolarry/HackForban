package hackathon.domain;

import org.springframework.data.annotation.Id;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Transient;

@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode( of = { "idProjet" } )
public class Projet {

	@Id
	private Long	idProjet;
	private String	nomProjet;
	private Long	idEquipe;
	@Transient
	private String	nomFichierPdf;
	@Transient
	private byte[]	contenuPdf;
}
