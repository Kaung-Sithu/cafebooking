package ie.dbs.cafebooking.account;

import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.FormErrors;
import ie.dbs.cafebooking.user.AppUser;
import ie.dbs.cafebooking.user.AppUserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/**
 * "My account" page for the logged-in user: update email, change password.
 * The username always comes from Principal (the authenticated session),
 * never from a form field, so users can only change their own account.
 */
@Controller
@RequestMapping("/account")
public class AccountController {

    private final AppUserService userService;

    public AccountController(AppUserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String showAccount(Principal principal, Model model) {
        AppUser user = userService.getByUsername(principal.getName());
        EmailForm emailForm = new EmailForm();
        emailForm.setEmail(user.getEmail());
        model.addAttribute("account", user);
        model.addAttribute("emailForm", emailForm);
        model.addAttribute("changePasswordForm", new ChangePasswordForm());
        return "account/account";
    }

    @PostMapping("/email")
    public String updateEmail(@Valid @ModelAttribute("emailForm") EmailForm emailForm, BindingResult bindingResult,
                              Principal principal, Model model, RedirectAttributes redirectAttributes) {
        if (!bindingResult.hasErrors()) {
            try {
                userService.updateEmail(principal.getName(), emailForm.getEmail());
                redirectAttributes.addFlashAttribute("successMessage", "Email address updated");
                return "redirect:/account";
            } catch (BusinessRuleException ex) {
                FormErrors.apply(ex, bindingResult);
            }
        }
        model.addAttribute("account", userService.getByUsername(principal.getName()));
        model.addAttribute("changePasswordForm", new ChangePasswordForm());
        return "account/account";
    }

    @PostMapping("/password")
    public String changePassword(@Valid @ModelAttribute("changePasswordForm") ChangePasswordForm form,
                                 BindingResult bindingResult, Principal principal, Model model,
                                 RedirectAttributes redirectAttributes) {
        if (form.getNewPassword() != null && !form.getNewPassword().equals(form.getConfirmPassword())) {
            bindingResult.rejectValue("confirmPassword", "mismatch", "The two passwords do not match");
        }
        if (!bindingResult.hasErrors()) {
            try {
                userService.changePassword(principal.getName(), form.getCurrentPassword(), form.getNewPassword());
                redirectAttributes.addFlashAttribute("successMessage", "Password changed");
                return "redirect:/account";
            } catch (BusinessRuleException ex) {
                FormErrors.apply(ex, bindingResult);
            }
        }
        AppUser user = userService.getByUsername(principal.getName());
        EmailForm emailForm = new EmailForm();
        emailForm.setEmail(user.getEmail());
        model.addAttribute("account", user);
        model.addAttribute("emailForm", emailForm);
        return "account/account";
    }
}
