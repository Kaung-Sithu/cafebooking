package ie.dbs.cafebooking.common;

/**
 * Thrown when a record requested by ID does not exist (e.g. /bookings/999/edit).
 * Handled by GlobalExceptionHandler, which shows a friendly 404 page.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String entityName, Long id) {
        super(entityName + " with id " + id + " was not found");
    }
}
