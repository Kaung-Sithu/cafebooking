package ie.dbs.cafebooking.booking;

import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.ResourceNotFoundException;
import ie.dbs.cafebooking.customer.Customer;
import ie.dbs.cafebooking.customer.CustomerRepository;
import ie.dbs.cafebooking.table.CafeTable;
import ie.dbs.cafebooking.table.CafeTableRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Business logic for bookings. Controllers call this class; it uses the
 * repositories to read and write data and enforces the café's rules:
 *
 *  1. the booking starts within opening hours, on a 30-minute slot
 *  2. a new booking is not in the past
 *  3. the table is active and has enough seats for the party
 *  4. the table is not already booked for an overlapping time
 *  5. status changes follow the allowed lifecycle (see BookingStatus)
 */
@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookingRepository;
    private final CustomerRepository customerRepository;
    private final CafeTableRepository tableRepository;
    /** Injected so tests can use a fixed "now" instead of the real clock. */
    private final Clock clock;

    public BookingService(BookingRepository bookingRepository,
                          CustomerRepository customerRepository,
                          CafeTableRepository tableRepository,
                          Clock clock) {
        this.bookingRepository = bookingRepository;
        this.customerRepository = customerRepository;
        this.tableRepository = tableRepository;
        this.clock = clock;
    }

    // ---------- Read ----------

    @Transactional(readOnly = true)
    public List<Booking> getBookingsForDate(LocalDate date) {
        return bookingRepository.findByBookingDateOrderByStartTimeAscCafeTableTableNumberAsc(date);
    }

    @Transactional(readOnly = true)
    public Booking getBooking(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", id));
    }

    @Transactional(readOnly = true)
    public List<Booking> getBookingsForCustomer(Long customerId) {
        return bookingRepository.findByCustomerIdOrderByBookingDateDescStartTimeDesc(customerId);
    }

    @Transactional(readOnly = true)
    public List<Booking> getUpcomingBookings() {
        return bookingRepository.findTop5ByBookingDateGreaterThanEqualAndStatusOrderByBookingDateAscStartTimeAsc(
                today(), BookingStatus.CONFIRMED);
    }

    /** Tables that are active, big enough, and free at the requested time. */
    @Transactional(readOnly = true)
    public List<CafeTable> findAvailableTables(LocalDate date, LocalTime time, int partySize) {
        if (!BookingPolicy.isValidStartTime(time)) {
            throw new BusinessRuleException("startTime", "Bookings start every 30 minutes between "
                    + BookingPolicy.OPENING_TIME + " and " + BookingPolicy.LAST_SEATING);
        }
        Set<Long> busyTableIds = bookingRepository
                .findByBookingDateAndStatusIn(date, BookingStatus.blockingStatuses())
                .stream()
                .filter(b -> BookingPolicy.overlaps(b.getStartTime(), time))
                .map(b -> b.getCafeTable().getId())
                .collect(Collectors.toSet());

        return tableRepository.findByActiveTrueAndSeatsGreaterThanEqualOrderBySeatsAscTableNumberAsc(partySize)
                .stream()
                .filter(t -> !busyTableIds.contains(t.getId()))
                .toList();
    }

    // ---------- Create / Update ----------

    @Transactional
    public Booking createBooking(BookingForm form, String username) {
        Customer customer = findCustomer(form.getCustomerId());
        CafeTable table = findTable(form.getTableId());

        validateTime(form.getBookingDate(), form.getStartTime());
        validateTableForParty(table, form.getPartySize());
        checkTableIsFree(table, form.getBookingDate(), form.getStartTime(), null);

        Booking booking = new Booking(customer, table, form.getBookingDate(), form.getStartTime(),
                form.getPartySize(), clean(form.getNotes()));
        booking.setCreatedBy(username);

        Booking saved = bookingRepository.save(booking);
        log.info("Booking {} created by {}: table {} on {} at {} for {} people",
                saved.getId(), username, table.getTableNumber(),
                saved.getBookingDate(), saved.getStartTime(), saved.getPartySize());
        return saved;
    }

    @Transactional
    public Booking updateBooking(Long id, BookingForm form, String username) {
        Booking booking = getBooking(id);
        if (!booking.isEditable()) {
            throw new BusinessRuleException("Only confirmed bookings can be edited (this one is "
                    + booking.getStatus().getLabel() + ")");
        }
        Customer customer = findCustomer(form.getCustomerId());
        CafeTable table = findTable(form.getTableId());

        validateTime(form.getBookingDate(), form.getStartTime());
        validateTableForParty(table, form.getPartySize());
        // Pass this booking's id so it does not "clash" with itself.
        checkTableIsFree(table, form.getBookingDate(), form.getStartTime(), id);

        booking.setCustomer(customer);
        booking.setCafeTable(table);
        booking.setBookingDate(form.getBookingDate());
        booking.setStartTime(form.getStartTime());
        booking.setPartySize(form.getPartySize());
        booking.setNotes(clean(form.getNotes()));

        log.info("Booking {} updated by {}", id, username);
        return bookingRepository.save(booking);
    }

    @Transactional
    public Booking changeStatus(Long id, BookingStatus newStatus, String username) {
        Booking booking = getBooking(id);
        BookingStatus current = booking.getStatus();
        if (!current.canTransitionTo(newStatus)) {
            log.warn("Rejected status change for booking {}: {} -> {} (by {})", id, current, newStatus, username);
            throw new BusinessRuleException("A " + current.getLabel().toLowerCase()
                    + " booking cannot be changed to " + newStatus.getLabel().toLowerCase());
        }
        booking.setStatus(newStatus);
        log.info("Booking {} status {} -> {} by {}", id, current, newStatus, username);
        return bookingRepository.save(booking);
    }

    // ---------- Delete ----------

    @Transactional
    public void deleteBooking(Long id, String username) {
        Booking booking = getBooking(id);
        bookingRepository.delete(booking);
        log.warn("Booking {} permanently deleted by {}", id, username);
    }

    // ---------- REST API (same rules, JSON DTOs instead of entities) ----------

    @Transactional(readOnly = true)
    public List<BookingApiResponse> getBookingsForApi(LocalDate date) {
        List<Booking> bookings = (date == null)
                ? bookingRepository.findAllByOrderByBookingDateAscStartTimeAsc()
                : getBookingsForDate(date);
        return bookings.stream().map(BookingApiResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookingApiResponse getBookingForApi(Long id) {
        return BookingApiResponse.from(getBooking(id));
    }

    @Transactional
    public BookingApiResponse createBookingForApi(BookingApiRequest request, String username) {
        return BookingApiResponse.from(createBooking(request.toBookingForm(), username));
    }

    @Transactional
    public BookingApiResponse updateBookingForApi(Long id, BookingApiRequest request, String username) {
        return BookingApiResponse.from(updateBooking(id, request.toBookingForm(), username));
    }

    // ---------- Rules ----------

    private void validateTime(LocalDate date, LocalTime time) {
        if (!BookingPolicy.isValidStartTime(time)) {
            throw new BusinessRuleException("startTime", "Bookings start every 30 minutes between "
                    + BookingPolicy.OPENING_TIME + " and " + BookingPolicy.LAST_SEATING);
        }
        if (LocalDateTime.of(date, time).isBefore(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("startTime", "This time has already passed");
        }
    }

    private void validateTableForParty(CafeTable table, int partySize) {
        if (!table.isActive()) {
            throw new BusinessRuleException("tableId", "Table " + table.getTableNumber() + " is not in use");
        }
        if (partySize > table.getSeats()) {
            throw new BusinessRuleException("partySize", "Table " + table.getTableNumber() + " only seats "
                    + table.getSeats() + " people");
        }
    }

    private void checkTableIsFree(CafeTable table, LocalDate date, LocalTime start, Long ignoreBookingId) {
        List<Booking> sameDay = bookingRepository.findByCafeTableIdAndBookingDateAndStatusIn(
                table.getId(), date, BookingStatus.blockingStatuses());

        for (Booking existing : sameDay) {
            if (Objects.equals(existing.getId(), ignoreBookingId)) {
                continue;
            }
            if (BookingPolicy.overlaps(existing.getStartTime(), start)) {
                log.debug("Clash on table {} {}: existing booking {} at {}",
                        table.getTableNumber(), date, existing.getId(), existing.getStartTime());
                throw new BusinessRuleException("startTime", "Table " + table.getTableNumber()
                        + " is already booked from " + existing.getStartTime() + " to " + existing.getEndTime());
            }
        }
    }

    private Customer findCustomer(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("customerId", "The selected customer does not exist"));
    }

    private CafeTable findTable(Long id) {
        return tableRepository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("tableId", "The selected table does not exist"));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private String clean(String notes) {
        return (notes == null || notes.isBlank()) ? null : notes.trim();
    }
}
