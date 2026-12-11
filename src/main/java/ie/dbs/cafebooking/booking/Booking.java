package ie.dbs.cafebooking.booking;

import ie.dbs.cafebooking.customer.Customer;
import ie.dbs.cafebooking.table.CafeTable;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * A reservation of one café table by one customer for one time slot.
 *
 * Relationships:
 *  - many Bookings -> one Customer   (booking.customer_id is a foreign key)
 *  - many Bookings -> one CafeTable  (booking.table_id is a foreign key)
 */
@Entity
@Table(name = "booking")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "table_id", nullable = false)
    private CafeTable cafeTable;

    @Column(name = "booking_date", nullable = false)
    private LocalDate bookingDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "party_size", nullable = false)
    private int partySize;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status = BookingStatus.CONFIRMED;

    @Column(length = 500)
    private String notes;

    /** Username of the staff member who took the booking (simple audit trail). */
    @Column(name = "created_by", length = 50)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Booking() {
    }

    public Booking(Customer customer, CafeTable cafeTable, LocalDate bookingDate,
                   LocalTime startTime, int partySize, String notes) {
        this.customer = customer;
        this.cafeTable = cafeTable;
        this.bookingDate = bookingDate;
        this.startTime = startTime;
        this.partySize = partySize;
        this.notes = notes;
        this.status = BookingStatus.CONFIRMED;
    }

    /** JPA lifecycle callback: runs just before the INSERT. */
    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public LocalTime getEndTime() {
        return startTime.plusMinutes(BookingPolicy.BOOKING_DURATION_MINUTES);
    }

    public boolean isEditable() {
        return status == BookingStatus.CONFIRMED;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }

    public CafeTable getCafeTable() { return cafeTable; }
    public void setCafeTable(CafeTable cafeTable) { this.cafeTable = cafeTable; }

    public LocalDate getBookingDate() { return bookingDate; }
    public void setBookingDate(LocalDate bookingDate) { this.bookingDate = bookingDate; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public int getPartySize() { return partySize; }
    public void setPartySize(int partySize) { this.partySize = partySize; }

    public BookingStatus getStatus() { return status; }
    public void setStatus(BookingStatus status) { this.status = status; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
