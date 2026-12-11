package ie.dbs.cafebooking.booking;

import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.FormErrors;
import ie.dbs.cafebooking.customer.CustomerService;
import ie.dbs.cafebooking.table.CafeTableService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Controller
@RequestMapping("/bookings")
public class BookingController {

    /** Key used to remember the selected day in the user's HTTP session. */
    static final String SESSION_SELECTED_DATE = "bookings.selectedDate";

    private static final DateTimeFormatter SLOT_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingService bookingService;
    private final CustomerService customerService;
    private final CafeTableService tableService;
    private final Clock clock;

    public BookingController(BookingService bookingService, CustomerService customerService,
                             CafeTableService tableService, Clock clock) {
        this.bookingService = bookingService;
        this.customerService = customerService;
        this.tableService = tableService;
        this.clock = clock;
    }

    /**
     * Daily booking sheet. The chosen date is stored in the session, so if
     * the user goes to edit a booking and comes back, they return to the same day.
     */
    @GetMapping
    public String listBookings(@RequestParam(required = false)
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                               HttpSession session, Model model) {
        if (date != null) {
            session.setAttribute(SESSION_SELECTED_DATE, date);
        } else {
            Object remembered = session.getAttribute(SESSION_SELECTED_DATE);
            date = (remembered instanceof LocalDate d) ? d : LocalDate.now(clock);
        }
        model.addAttribute("selectedDate", date);
        model.addAttribute("previousDate", date.minusDays(1));
        model.addAttribute("nextDate", date.plusDays(1));
        model.addAttribute("today", LocalDate.now(clock));
        model.addAttribute("bookings", bookingService.getBookingsForDate(date));
        return "booking/list";
    }

    @GetMapping("/new")
    public String showCreateForm(@RequestParam(required = false) Long customerId,
                                 HttpSession session, Model model) {
        BookingForm form = new BookingForm();
        form.setCustomerId(customerId);
        Object remembered = session.getAttribute(SESSION_SELECTED_DATE);
        LocalDate today = LocalDate.now(clock);
        form.setBookingDate(remembered instanceof LocalDate d && !d.isBefore(today) ? d : today);
        form.setPartySize(2);
        model.addAttribute("bookingForm", form);
        addFormOptions(model);
        return "booking/form";
    }

    @PostMapping
    public String createBooking(@Valid @ModelAttribute("bookingForm") BookingForm bookingForm,
                                BindingResult bindingResult, Model model, Principal principal,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            addFormOptions(model);
            return "booking/form";
        }
        try {
            Booking saved = bookingService.createBooking(bookingForm, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Booking confirmed for " + saved.getCustomer().getFullName() + " at "
                            + saved.getStartTime() + " on table " + saved.getCafeTable().getTableNumber());
            return "redirect:/bookings?date=" + saved.getBookingDate();
        } catch (BusinessRuleException ex) {
            FormErrors.apply(ex, bindingResult);
            addFormOptions(model);
            return "booking/form";
        }
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        Booking booking = bookingService.getBooking(id);   // throws 404 if missing
        if (!booking.isEditable()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Only confirmed bookings can be edited.");
            return "redirect:/bookings?date=" + booking.getBookingDate();
        }
        model.addAttribute("bookingForm", BookingForm.fromEntity(booking));
        model.addAttribute("bookingId", id);
        addFormOptions(model);
        return "booking/form";
    }

    @PostMapping("/{id}")
    public String updateBooking(@PathVariable Long id,
                                @Valid @ModelAttribute("bookingForm") BookingForm bookingForm,
                                BindingResult bindingResult, Model model, Principal principal,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("bookingId", id);
            addFormOptions(model);
            return "booking/form";
        }
        try {
            Booking updated = bookingService.updateBooking(id, bookingForm, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Booking updated");
            return "redirect:/bookings?date=" + updated.getBookingDate();
        } catch (BusinessRuleException ex) {
            FormErrors.apply(ex, bindingResult);
            model.addAttribute("bookingId", id);
            addFormOptions(model);
            return "booking/form";
        }
    }

    /** Seat / complete / cancel / no-show buttons on the booking sheet. */
    @PostMapping("/{id}/status")
    public String changeStatus(@PathVariable Long id, @RequestParam BookingStatus status,
                               Principal principal, RedirectAttributes redirectAttributes) {
        try {
            Booking booking = bookingService.changeStatus(id, status, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage",
                    booking.getCustomer().getFullName() + "'s booking marked as " + status.getLabel().toLowerCase());
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/bookings";
    }

    /** Permanent delete is manager-only; staff should cancel instead. */
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/delete")
    public String deleteBooking(@PathVariable Long id, Principal principal,
                                RedirectAttributes redirectAttributes) {
        bookingService.deleteBooking(id, principal.getName());
        redirectAttributes.addFlashAttribute("successMessage", "Booking deleted");
        return "redirect:/bookings";
    }

    /** Dropdown data needed by the form; re-added whenever the form is redisplayed. */
    private void addFormOptions(Model model) {
        model.addAttribute("customers", customerService.getCustomers(null));
        model.addAttribute("tables", tableService.getActiveTables());
        List<String> slots = BookingPolicy.timeSlots().stream().map(t -> t.format(SLOT_FORMAT)).toList();
        model.addAttribute("timeSlots", slots);
        model.addAttribute("durationMinutes", BookingPolicy.BOOKING_DURATION_MINUTES);
    }
}
