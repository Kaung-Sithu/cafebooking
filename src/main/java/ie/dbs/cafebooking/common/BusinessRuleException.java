package ie.dbs.cafebooking.common;

/**
 * Thrown by the service layer when a request is valid in format but breaks
 * a business rule (e.g. the table is already booked, or the email is taken).
 *
 * If a field name is supplied, the controller attaches the message to that
 * form field; otherwise it is shown as a general form error.
 */
public class BusinessRuleException extends RuntimeException {

    private final String field;

    public BusinessRuleException(String message) {
        this(null, message);
    }

    public BusinessRuleException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }

    public boolean hasField() {
        return field != null;
    }
}
