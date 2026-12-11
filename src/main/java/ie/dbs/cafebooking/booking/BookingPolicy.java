package ie.dbs.cafebooking.booking;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * The café's booking rules, kept in one class so they are easy to find and change.
 */
public final class BookingPolicy {

    /** How long a table is reserved for each booking. */
    public static final int BOOKING_DURATION_MINUTES = 90;

    /** Bookings start on the hour or half hour. */
    public static final int SLOT_INTERVAL_MINUTES = 30;

    public static final LocalTime OPENING_TIME = LocalTime.of(8, 0);

    /** The café closes at 21:00, so the last 90-minute booking starts at 19:30. */
    public static final LocalTime LAST_SEATING = LocalTime.of(19, 30);

    private BookingPolicy() {
    }

    /** All bookable start times: 08:00, 08:30 ... 19:30. */
    public static List<LocalTime> timeSlots() {
        List<LocalTime> slots = new ArrayList<>();
        for (LocalTime t = OPENING_TIME; !t.isAfter(LAST_SEATING); t = t.plusMinutes(SLOT_INTERVAL_MINUTES)) {
            slots.add(t);
        }
        return slots;
    }

    public static boolean isValidStartTime(LocalTime time) {
        return !time.isBefore(OPENING_TIME)
                && !time.isAfter(LAST_SEATING)
                && time.getMinute() % SLOT_INTERVAL_MINUTES == 0
                && time.getSecond() == 0;
    }

    /** Two bookings overlap if each one starts before the other one ends. */
    public static boolean overlaps(LocalTime startA, LocalTime startB) {
        LocalTime endA = startA.plusMinutes(BOOKING_DURATION_MINUTES);
        LocalTime endB = startB.plusMinutes(BOOKING_DURATION_MINUTES);
        return startA.isBefore(endB) && startB.isBefore(endA);
    }
}
