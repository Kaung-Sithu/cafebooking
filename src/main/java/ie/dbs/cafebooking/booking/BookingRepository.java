package ie.dbs.cafebooking.booking;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /** Every booking in date/time order (API collection). */
    List<Booking> findAllByOrderByBookingDateAscStartTimeAsc();

    /** Daily booking sheet. */
    List<Booking> findByBookingDateOrderByStartTimeAscCafeTableTableNumberAsc(LocalDate date);

    /** Bookings that occupy a given table on a given date (used for the double-booking check). */
    List<Booking> findByCafeTableIdAndBookingDateAndStatusIn(Long tableId, LocalDate date,
                                                             Collection<BookingStatus> statuses);

    /** All occupying bookings on a date (used for the availability API). */
    List<Booking> findByBookingDateAndStatusIn(LocalDate date, Collection<BookingStatus> statuses);

    /** A customer's booking history, newest first. */
    List<Booking> findByCustomerIdOrderByBookingDateDescStartTimeDesc(Long customerId);

    /** Next upcoming confirmed bookings for the dashboard. */
    List<Booking> findTop5ByBookingDateGreaterThanEqualAndStatusOrderByBookingDateAscStartTimeAsc(
            LocalDate from, BookingStatus status);

    long countByBookingDateAndStatusIn(LocalDate date, Collection<BookingStatus> statuses);

    boolean existsByCustomerId(Long customerId);

    boolean existsByCafeTableId(Long tableId);
}
