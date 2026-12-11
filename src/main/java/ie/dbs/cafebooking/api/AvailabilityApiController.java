package ie.dbs.cafebooking.api;

import ie.dbs.cafebooking.booking.BookingService;
import ie.dbs.cafebooking.common.BusinessRuleException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Small read-only JSON API, e.g. for a future website widget or phone app.
 *
 *   GET /api/availability?date=2026-12-01&time=12:30&partySize=4
 *
 * Requires login (in Postman use Basic Auth with a staff account).
 * Errors (e.g. a time that is not on a 30-minute slot) are returned as JSON by ApiExceptionHandler.
 */
@RestController
@RequestMapping("/api")
public class AvailabilityApiController {

    private final BookingService bookingService;

    public AvailabilityApiController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /** JSON shape returned to the client - only the fields it needs. */
    public record AvailableTable(Long id, Integer tableNumber, int seats, String area) {
    }

    @GetMapping("/availability")
    public List<AvailableTable> availability(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime time,
            @RequestParam int partySize) {
        if (partySize < 1 || partySize > 12) {
            throw new BusinessRuleException("partySize", "partySize must be between 1 and 12");
        }
        return bookingService.findAvailableTables(date, time, partySize).stream()
                .map(t -> new AvailableTable(t.getId(), t.getTableNumber(), t.getSeats(), t.getArea().getLabel()))
                .toList();
    }
}
