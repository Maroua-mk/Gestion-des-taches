package ma.emsi.taskmanager.exception;

/**
 * Exception métier levée lorsqu'une entité recherchée est introuvable.
 */
public class EntiteIntrouvableException extends RuntimeException {
    public EntiteIntrouvableException(String entite, Object identifiant) {
        super(entite + " introuvable pour l'identifiant : " + identifiant);
    }
}
