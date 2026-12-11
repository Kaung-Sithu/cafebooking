package ie.dbs.cafebooking.home;

import ie.dbs.cafebooking.booking.Booking;
import ie.dbs.cafebooking.booking.BookingService;
import ie.dbs.cafebooking.booking.BookingStatus;
import ie.dbs.cafebooking.table.CafeTableService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Controller
public class HomeController {

    private final BookingService bookingService;
    private final CafeTableService tableService;
    private final Clock clock;

    public HomeController(BookingService bookingService, CafeTableService tableService, Clock clock) {
        this.bookingService = bookingService;
        this.tableService = tableService;
        this.clock = clock;
    }

    /** Dashboard: a quick overview of today for the person on shift. */
    @GetMapping("/")
    public String dashboard(Model model) {
        LocalDate today = LocalDate.now(clock);
        List<Booking> todays = bookingService.getBookingsForDate(today).stream()
                .filter(b -> BookingStatus.blockingStatuses().contains(b.getStatus())
                        || b.getStatus() == BookingStatus.COMPLETED)
                .toList();

        model.addAttribute("today", today);
        model.addAttribute("todayBookingCount", todays.size());
        model.addAttribute("todayCovers", todays.stream().mapToInt(Booking::getPartySize).sum());
        model.addAttribute("activeTableCount", tableService.getActiveTables().size());
        model.addAttribute("upcoming", bookingService.getUpcomingBookings());
        return "home";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }
}
