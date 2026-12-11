package ie.dbs.cafebooking.user;

import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.FormErrors;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/**
 * Staff account management. The whole /users/** path is ADMIN-only (see SecurityConfig).
 */
@Controller
@RequestMapping("/users")
public class AppUserController {

    private final AppUserService userService;

    public AppUserController(AppUserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String listUsers(Model model) {
        model.addAttribute("users", userService.getUsers());
        return "user/list";
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("userForm", new UserForm());
        model.addAttribute("roles", Role.values());
        return "user/form";
    }

    @PostMapping
    public String createUser(@Valid @ModelAttribute("userForm") UserForm userForm,
                             BindingResult bindingResult, Model model,
                             RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("roles", Role.values());
            return "user/form";
        }
        try {
            AppUser saved = userService.createUser(userForm);
            redirectAttributes.addFlashAttribute("successMessage", "Account '" + saved.getUsername() + "' created");
            return "redirect:/users";
        } catch (BusinessRuleException ex) {
            FormErrors.apply(ex, bindingResult);
            model.addAttribute("roles", Role.values());
            return "user/form";
        }
    }

    @PostMapping("/{id}/toggle")
    public String toggleEnabled(@PathVariable Long id, Principal principal,
                                RedirectAttributes redirectAttributes) {
        try {
            AppUser user = userService.toggleEnabled(id, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Account '" + user.getUsername() + "' " + (user.isEnabled() ? "enabled" : "disabled"));
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/users";
    }

    @PostMapping("/{id}/delete")
    public String deleteUser(@PathVariable Long id, Principal principal,
                             RedirectAttributes redirectAttributes) {
        try {
            userService.deleteUser(id, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Account deleted");
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/users";
    }
}
