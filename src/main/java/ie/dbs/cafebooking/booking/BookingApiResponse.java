package ie.dbs.cafebooking.booking;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * JSON returned to API clients. The JPA entity is never returned directly:
 * the client gets IDs plus display values (customer name, table number)
 * instead of the full Customer/CafeTable objects and their internals.
 */
public record BookingApiResponse(
        Long id,
        Long customerId,
        String customerName,
        Long tableId,
        Integer tableNumber,
        LocalDate bookingDate,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        int partySize,
        BookingStatus status,
        String notes,
        String createdBy) {

    public static BookingApiResponse from(Booking b) {
        return new BookingApiResponse(
                b.getId(),
                b.getCustomer().getId(),
                b.getCustomer().getFullName(),
                b.getCafeTable().getId(),
                b.getCafeTable().getTableNumber(),
                b.getBookingDate(),
                b.getStartTime(),
                b.getEndTime(),
                b.getPartySize(),
                b.getStatus(),
                b.getNotes(),
                b.getCreatedBy());
    }
}
