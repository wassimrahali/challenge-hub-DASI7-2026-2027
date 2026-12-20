package tn.esprit.challengehub.hackathon.exception;

/** MS1 answered 404 for a user id. */
public class UtilisateurIntrouvableException extends NotFoundException {
    public UtilisateurIntrouvableException(String id) { super("Utilisateur introuvable : " + id); }
}
