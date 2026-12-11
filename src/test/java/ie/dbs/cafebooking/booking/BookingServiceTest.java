package ie.dbs.cafebooking.booking;

import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.customer.Customer;
import ie.dbs.cafebooking.customer.CustomerRepository;
import ie.dbs.cafebooking.table.CafeTable;
import ie.dbs.cafebooking.table.CafeTableRepository;
import ie.dbs.cafebooking.table.TableArea;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.*;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the booking rules. Repositories are replaced with Mockito
 * mocks, so no database is needed and each test runs in milliseconds.
 * The clock is fixed at 1 Dec 2026, 10:00 Dublin time.
 */
@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final ZoneId DUBLIN = ZoneId.of("Europe/Dublin");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);
    private static final LocalDate TOMORROW = TODAY.plusDays(1);

    @Mock private BookingRepository bookingRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private CafeTableRepository tableRepository;

    private BookingService service;
    private Customer customer;
    private CafeTable fourSeater;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(LocalDateTime.of(TODAY, LocalTime.of(10, 0)).atZone(DUBLIN).toInstant(), DUBLIN);
        service = new BookingService(bookingRepository, customerRepository, tableRepository, fixedClock);

        customer = new Customer("Aoife Murphy", "aoife@example.com", "087 123 4567");
        customer.setId(1L);
        fourSeater = new CafeTable(3, 4, TableArea.INDOOR);
        fourSeater.setId(10L);
    }

    private BookingForm form(LocalDate date, String time, int partySize) {
        BookingForm form = new BookingForm();
        form.setCustomerId(1L);
        form.setTableId(10L);
        form.setBookingDate(date);
        form.setStartTime(LocalTime.parse(time));
        form.setPartySize(partySize);
        return form;
    }

    private void customerAndTableExist() {
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(tableRepository.findById(10L)).thenReturn(Optional.of(fourSeater));
    }

    private Booking existingBooking(long id, String time) {
        Booking b = new Booking(customer, fourSeater, TOMORROW, LocalTime.parse(time), 2, null);
        b.setId(id);
        return b;
    }

    @Test
    void createsBookingWhenTableIsFree() {
        customerAndTableExist();
        when(bookingRepository.findByCafeTableIdAndBookingDateAndStatusIn(eq(10L), eq(TOMORROW), anyCollection()))
                .thenReturn(List.of());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        Booking saved = service.createBooking(form(TOMORROW, "12:00", 4), "staff");

        assertThat(saved.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(saved.getCreatedBy()).isEqualTo("staff");
        assertThat(saved.getEndTime()).isEqualTo(LocalTime.of(13, 30));
        verify(bookingRepository).save(any(Booking.class));
    }

    @Test
    void rejectsPartyLargerThanTable() {
        customerAndTableExist();

        assertThatThrownBy(() -> service.createBooking(form(TOMORROW, "12:00", 6), "staff"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("only seats 4");
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void acceptsPartyExactlyMatchingTableSeats() {
        // Boundary: 4 guests on a 4-seat table is allowed (5 would not be)
        customerAndTableExist();
        when(bookingRepository.findByCafeTableIdAndBookingDateAndStatusIn(eq(10L), eq(TOMORROW), anyCollection()))
                .thenReturn(List.of());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        Booking saved = service.createBooking(form(TOMORROW, "12:00", 4), "staff");

        assertThat(saved.getPartySize()).isEqualTo(4);
    }

    @Test
    void acceptsLastSeatingAt1930() {
        // Boundary: 19:30 is the last allowed start (20:00 is rejected in rejectsTimeOutsideOpeningHours)
        customerAndTableExist();
        when(bookingRepository.findByCafeTableIdAndBookingDateAndStatusIn(eq(10L), eq(TOMORROW), anyCollection()))
                .thenReturn(List.of());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        Booking saved = service.createBooking(form(TOMORROW, "19:30", 2), "staff");

        assertThat(saved.getEndTime()).isEqualTo(LocalTime.of(21, 0));
    }

    @Test
    void rejectsOverlappingBookingOnSameTable() {
        customerAndTableExist();
        when(bookingRepository.findByCafeTableIdAndBookingDateAndStatusIn(eq(10L), eq(TOMORROW), anyCollection()))
                .thenReturn(List.of(existingBooking(99L, "12:00")));

        // 12:00-13:30 is taken, so 13:00 overlaps
        assertThatThrownBy(() -> service.createBooking(form(TOMORROW, "13:00", 2), "staff"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already booked");
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void allowsBookingThatStartsWhenPreviousOneEnds() {
        customerAndTableExist();
        when(bookingRepository.findByCafeTableIdAndBookingDateAndStatusIn(eq(10L), eq(TOMORROW), anyCollection()))
                .thenReturn(List.of(existingBooking(99L, "12:00")));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        Booking saved = service.createBooking(form(TOMORROW, "13:30", 2), "staff");

        assertThat(saved.getStartTime()).isEqualTo(LocalTime.of(13, 30));
    }

    @Test
    void rejectsTimeThatHasAlreadyPassedToday() {
        customerAndTableExist();

        // The fixed clock says it is 10:00 today
        assertThatThrownBy(() -> service.createBooking(form(TODAY, "09:00", 2), "staff"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already passed");
    }

    @Test
    void rejectsTimeOutsideOpeningHours() {
        customerAndTableExist();

        assertThatThrownBy(() -> service.createBooking(form(TOMORROW, "20:00", 2), "staff"))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("field").isEqualTo("startTime");
    }

    @Test
    void rejectsInactiveTable() {
        fourSeater.setActive(false);
        customerAndTableExist();

        assertThatThrownBy(() -> service.createBooking(form(TOMORROW, "12:00", 2), "staff"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not in use");
    }

    @Test
    void updateDoesNotClashWithItself() {
        Booking own = existingBooking(5L, "12:00");
        when(bookingRepository.findById(5L)).thenReturn(Optional.of(own));
        customerAndTableExist();
        when(bookingRepository.findByCafeTableIdAndBookingDateAndStatusIn(eq(10L), eq(TOMORROW), anyCollection()))
                .thenReturn(List.of(own));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        // Move the booking 30 minutes later: it overlaps only with its own old slot
        Booking updated = service.updateBooking(5L, form(TOMORROW, "12:30", 3), "staff");

        assertThat(updated.getStartTime()).isEqualTo(LocalTime.of(12, 30));
        assertThat(updated.getPartySize()).isEqualTo(3);
    }

    @Test
    void cannotCompleteABookingThatWasNeverSeated() {
        Booking booking = existingBooking(7L, "12:00");   // status CONFIRMED
        when(bookingRepository.findById(7L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> service.changeStatus(7L, BookingStatus.COMPLETED, "staff"))
                .isInstanceOf(BusinessRuleException.class);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void availabilityExcludesBusyTables() {
        CafeTable twoSeater = new CafeTable(1, 2, TableArea.WINDOW);
        twoSeater.setId(11L);
        Booking busy = new Booking(customer, twoSeater, TOMORROW, LocalTime.of(12, 0), 2, null);
        when(bookingRepository.findByBookingDateAndStatusIn(eq(TOMORROW), anyCollection()))
                .thenReturn(List.of(busy));
        when(tableRepository.findByActiveTrueAndSeatsGreaterThanEqualOrderBySeatsAscTableNumberAsc(2))
                .thenReturn(List.of(twoSeater, fourSeater));

        List<CafeTable> free = service.findAvailableTables(TOMORROW, LocalTime.of(12, 30), 2);

        assertThat(free).containsExactly(fourSeater);
    }
}
