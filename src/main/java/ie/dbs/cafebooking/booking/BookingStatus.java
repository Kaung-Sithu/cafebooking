package ie.dbs.cafebooking.booking;

import java.util.List;

/**
 * Lifecycle of a booking. Each status knows which statuses it may move to,
 * so the rules live in one place and are easy to unit test.
 *
 *   CONFIRMED ──► SEATED ──► COMPLETED
 *       │
 *       ├──► CANCELLED
 *       └──► NO_SHOW
 */
public enum BookingStatus {
    CONFIRMED("Confirmed"),
    SEATED("Seated"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    NO_SHOW("No-show");

    private final String label;

    BookingStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** CSS class used for the coloured status badge, e.g. "status-no_show". */
    public String getCssClass() {
        return "status-" + name().toLowerCase();
    }

    public List<BookingStatus> getNextStatuses() {
        return switch (this) {
            case CONFIRMED -> List.of(SEATED, CANCELLED, NO_SHOW);
            case SEATED -> List.of(COMPLETED);
            case COMPLETED, CANCELLED, NO_SHOW -> List.of();
        };
    }

    public boolean canTransitionTo(BookingStatus next) {
        return getNextStatuses().contains(next);
    }

    /** Statuses that mean the table is occupied for that time slot. */
    public static List<BookingStatus> blockingStatuses() {
        return List.of(CONFIRMED, SEATED);
    }
}
