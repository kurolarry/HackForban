package hackathon.domain;

import org.springframework.data.annotation.Id;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode( of = { "idNote" } )
public class Note {

	@Id
	private Long	idNote;
	private Integer	note;
	private Long	idJury;
	private Long	idProjet;
}
