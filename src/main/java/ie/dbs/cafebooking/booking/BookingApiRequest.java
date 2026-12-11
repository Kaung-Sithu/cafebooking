package ie.dbs.cafebooking.booking;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * JSON body a client may send to create or update a booking (POST / PUT /api/bookings).
 *
 * It deliberately has no id, status, createdBy or createdAt: those are set by the
 * server, so a client cannot fake them (mass-assignment protection).
 *
 * Example:
 * {
 *   "customerId": 1, "tableId": 3, "bookingDate": "2026-12-20",
 *   "startTime": "12:30", "partySize": 4, "notes": "Window if possible"
 * }
 */
public class BookingApiRequest {

    @NotNull(message = "customerId is required")
    private Long customerId;

    @NotNull(message = "tableId is required")
    private Long tableId;

    @NotNull(message = "bookingDate is required (yyyy-MM-dd)")
    @FutureOrPresent(message = "bookingDate cannot be in the past")
    private LocalDate bookingDate;

    @NotNull(message = "startTime is required (HH:mm)")
    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @NotNull(message = "partySize is required")
    @Min(value = 1, message = "partySize must be at least 1")
    @Max(value = 12, message = "partySize cannot be more than 12")
    private Integer partySize;

    @Size(max = 500, message = "notes cannot exceed 500 characters")
    private String notes;

    /**
     * The HTML form and the API share the same business rules, so the request is
     * converted to the form DTO that BookingService already understands.
     */
    public BookingForm toBookingForm() {
        BookingForm form = new BookingForm();
        form.setCustomerId(customerId);
        form.setTableId(tableId);
        form.setBookingDate(bookingDate);
        form.setStartTime(startTime);
        form.setPartySize(partySize);
        form.setNotes(notes);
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
