package ma.emsi.taskmanager.exception;

/**
 * Exception métier levée lorsqu'une règle de validation n'est pas respectée.
 */
public class ValidationException extends RuntimeException {
    public ValidationException(String message) {
        super(message);
    }
}
