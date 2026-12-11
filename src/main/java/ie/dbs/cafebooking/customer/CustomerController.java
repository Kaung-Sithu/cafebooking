package ie.dbs.cafebooking.customer;

import ie.dbs.cafebooking.booking.BookingService;
import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.FormErrors;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final BookingService bookingService;

    public CustomerController(CustomerService customerService, BookingService bookingService) {
        this.customerService = customerService;
        this.bookingService = bookingService;
    }

    @GetMapping
    public String listCustomers(@RequestParam(required = false) String q, Model model) {
        model.addAttribute("customers", customerService.getCustomers(q));
        model.addAttribute("q", q);
        return "customer/list";
    }

    @GetMapping("/{id}")
    public String showCustomer(@PathVariable Long id, Model model) {
        model.addAttribute("customer", customerService.getCustomer(id));
        model.addAttribute("bookings", bookingService.getBookingsForCustomer(id));
        return "customer/detail";
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("customerForm", new CustomerForm());
        return "customer/form";
    }

    @PostMapping
    public String createCustomer(@Valid @ModelAttribute("customerForm") CustomerForm customerForm,
                                 BindingResult bindingResult, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "customer/form";
        }
        try {
            Customer saved = customerService.createCustomer(customerForm);
            redirectAttributes.addFlashAttribute("successMessage", saved.getFullName() + " added");
            return "redirect:/customers/" + saved.getId();
        } catch (BusinessRuleException ex) {
            FormErrors.apply(ex, bindingResult);
            return "customer/form";
        }
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable Long id, Model model) {
        model.addAttribute("customerForm", CustomerForm.fromEntity(customerService.getCustomer(id)));
        model.addAttribute("customerId", id);
        return "customer/form";
    }

    @PostMapping("/{id}")
    public String updateCustomer(@PathVariable Long id,
                                 @Valid @ModelAttribute("customerForm") CustomerForm customerForm,
                                 BindingResult bindingResult, Model model,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("customerId", id);
            return "customer/form";
        }
        try {
            customerService.updateCustomer(id, customerForm);
            redirectAttributes.addFlashAttribute("successMessage", "Customer details updated");
            return "redirect:/customers/" + id;
        } catch (BusinessRuleException ex) {
            FormErrors.apply(ex, bindingResult);
            model.addAttribute("customerId", id);
            return "customer/form";
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/delete")
    public String deleteCustomer(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            customerService.deleteCustomer(id);
            redirectAttributes.addFlashAttribute("successMessage", "Customer deleted");
            return "redirect:/customers";
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/customers/" + id;
        }
    }
}
