package ie.dbs.cafebooking.api;

import ie.dbs.cafebooking.booking.BookingApiRequest;
import ie.dbs.cafebooking.booking.BookingApiResponse;
import ie.dbs.cafebooking.booking.BookingService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

/**
 * REST API for bookings - the JSON interface next to the HTML pages.
 * Both BookingController (HTML) and this controller call the SAME BookingService,
 * so the double-booking, capacity and opening-hours rules apply to both.
 *
 *  GET    /api/bookings[?date=yyyy-MM-dd]  200 list
 *  GET    /api/bookings/{id}               200 / 404
 *  POST   /api/bookings                    201 + Location / 400       (ADMIN)
 *  PUT    /api/bookings/{id}               200 / 400 / 404            (ADMIN)
 *  DELETE /api/bookings/{id}               204 / 404                  (ADMIN)
 *
 * Errors are turned into JSON by ApiExceptionHandler. Access rules are in SecurityConfig.
 * No persistence logic here: the controller only handles HTTP.
 */
@RestController
@RequestMapping("/api/bookings")
public class BookingApiController {

    private final BookingService bookingService;

    public BookingApiController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    public List<BookingApiResponse> getBookings(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return bookingService.getBookingsForApi(date);
    }

    @GetMapping("/{id}")
    public BookingApiResponse getBooking(@PathVariable Long id) {
        return bookingService.getBookingForApi(id);
    }

    @PostMapping
    public ResponseEntity<BookingApiResponse> createBooking(@Valid @RequestBody BookingApiRequest request,
                                                            Principal principal) {
        BookingApiResponse created = bookingService.createBookingForApi(request, principal.getName());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);          // 201 Created
    }

    @PutMapping("/{id}")
    public BookingApiResponse updateBooking(@PathVariable Long id, @Valid @RequestBody BookingApiRequest request,
                                            Principal principal) {
        return bookingService.updateBookingForApi(id, request, principal.getName());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBooking(@PathVariable Long id, Principal principal) {
        bookingService.deleteBooking(id, principal.getName());
        return ResponseEntity.noContent().build();                       // 204 No Content
    }
}
