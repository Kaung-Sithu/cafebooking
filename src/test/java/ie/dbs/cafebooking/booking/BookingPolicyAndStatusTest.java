package ie.dbs.cafebooking.booking;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain unit tests: no Spring, no mocks. */
class BookingPolicyAndStatusTest {

    @Test
    void slotsRunEveryHalfHourFromOpeningToLastSeating() {
        assertThat(BookingPolicy.timeSlots())
                .first().isEqualTo(LocalTime.of(8, 0));
        assertThat(BookingPolicy.timeSlots())
                .last().isEqualTo(LocalTime.of(19, 30));
        assertThat(BookingPolicy.timeSlots()).hasSize(24);
    }

    @Test
    void startTimeMustBeOnASlot() {
        assertThat(BookingPolicy.isValidStartTime(LocalTime.of(12, 30))).isTrue();
        assertThat(BookingPolicy.isValidStartTime(LocalTime.of(12, 15))).isFalse();
        assertThat(BookingPolicy.isValidStartTime(LocalTime.of(7, 30))).isFalse();
        assertThat(BookingPolicy.isValidStartTime(LocalTime.of(20, 0))).isFalse();
    }

    @Test
    void overlapDetection() {
        LocalTime noon = LocalTime.of(12, 0);
        assertThat(BookingPolicy.overlaps(noon, LocalTime.of(13, 0))).isTrue();   // inside
        assertThat(BookingPolicy.overlaps(noon, LocalTime.of(11, 0))).isTrue();   // starts before, ends inside
        assertThat(BookingPolicy.overlaps(noon, LocalTime.of(13, 30))).isFalse(); // back-to-back
        assertThat(BookingPolicy.overlaps(noon, LocalTime.of(10, 30))).isFalse(); // ends exactly at 12:00
    }

    @Test
    void statusLifecycle() {
        assertThat(BookingStatus.CONFIRMED.canTransitionTo(BookingStatus.SEATED)).isTrue();
        assertThat(BookingStatus.CONFIRMED.canTransitionTo(BookingStatus.CANCELLED)).isTrue();
        assertThat(BookingStatus.SEATED.canTransitionTo(BookingStatus.COMPLETED)).isTrue();
        assertThat(BookingStatus.CONFIRMED.canTransitionTo(BookingStatus.COMPLETED)).isFalse();
        assertThat(BookingStatus.CANCELLED.getNextStatuses()).isEmpty();
        assertThat(BookingStatus.NO_SHOW.getCssClass()).isEqualTo("status-no_show");
    }
}
