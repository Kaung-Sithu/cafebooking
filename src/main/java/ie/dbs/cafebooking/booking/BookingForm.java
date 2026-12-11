package ie.dbs.cafebooking.booking;

import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * DTO for the booking form. The form submits IDs (customerId, tableId)
 * from dropdowns, not whole Customer/CafeTable objects.
 *
 * Annotations here check the FORMAT of each field. Rules that need the
 * database (table free? party fits?) are checked in BookingService.
 */
public class BookingForm {

    @NotNull(message = "Please select a customer")
    private Long customerId;

    @NotNull(message = "Please select a table")
    private Long tableId;

    @NotNull(message = "Booking date is required")
    @FutureOrPresent(message = "Booking date cannot be in the past")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)      // matches <input type="date"> (yyyy-MM-dd)
    private LocalDate bookingDate;

    @NotNull(message = "Please choose a start time")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @NotNull(message = "Party size is required")
    @Min(value = 1, message = "Party size must be at least 1")
    @Max(value = 12, message = "For groups larger than 12 please contact the manager")
    private Integer partySize;

    @Size(max = 500, message = "Notes cannot exceed 500 characters")
    private String notes;

    public BookingForm() {
    }

    public static BookingForm fromEntity(Booking booking) {
        BookingForm form = new BookingForm();
        form.setCustomerId(booking.getCustomer().getId());
        form.setTableId(booking.getCafeTable().getId());
        form.setBookingDate(booking.getBookingDate());
        form.setStartTime(booking.getStartTime());
        form.setPartySize(booking.getPartySize());
        form.setNotes(booking.getNotes());
        return form;
    }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public Long getTableId() { return tableId; }
    public void setTableId(Long tableId) { this.tableId = tableId; }

    public LocalDate getBookingDate() { return bookingDate; }
    public void setBookingDate(LocalDate bookingDate) { this.bookingDate = bookingDate; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public Integer getPartySize() { return partySize; }
    public void setPartySize(Integer partySize) { this.partySize = partySize; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
