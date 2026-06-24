package hackathon.form;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InscriptionForm {

	private String	pseudo;
	private String	email;
	private String	motDePasse;
	private String	role;
	private boolean	roleAdmin;
	private String	nom;
	private String	prenom;

}