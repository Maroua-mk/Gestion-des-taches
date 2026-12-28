package ma.emsi.taskmanager.exception;

/**
 * Exception technique enveloppant les erreurs SQL (JDBC) ou Entrées/Sorties.
 */
public class AccesDonneesException extends RuntimeException {
    public AccesDonneesException(String message, Throwable cause) {
        super(message, cause);
    }

    public AccesDonneesException(String message) {
        super(message);
    }
}
