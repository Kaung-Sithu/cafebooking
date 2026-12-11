package ie.dbs.cafebooking.account;

import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.FormErrors;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Public pages (no login needed): /forgot-password and /reset-password.
 * Permitted in SecurityConfig.
 */
@Controller
public class PasswordResetController {

    private final PasswordResetService resetService;

    public PasswordResetController(PasswordResetService resetService) {
        this.resetService = resetService;
    }

    @GetMapping("/forgot-password")
    public String showForgotForm(Model model) {
        model.addAttribute("forgotPasswordForm", new ForgotPasswordForm());
        return "account/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String requestReset(@Valid @ModelAttribute("forgotPasswordForm") ForgotPasswordForm form,
                               BindingResult bindingResult, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "account/forgot-password";
        }
        resetService.requestReset(form.getIdentifier());
        // Identical message whether or not the account exists (no account enumeration).
        redirectAttributes.addFlashAttribute("successMessage",
                "If an account matches those details, we have sent a password reset link to its email address. "
                        + "The link expires in " + PasswordResetService.TOKEN_VALID_MINUTES + " minutes.");
        return "redirect:/login";
    }

    @GetMapping("/reset-password")
    public String showResetForm(@RequestParam(required = false) String token, Model model) {
        if (!resetService.isTokenValid(token)) {
            model.addAttribute("invalidLink", true);
            return "account/reset-password";
        }
        ResetPasswordForm form = new ResetPasswordForm();
        form.setToken(token);
        model.addAttribute("resetPasswordForm", form);
        return "account/reset-password";
    }

    @PostMapping("/reset-password")
    public String resetPassword(@Valid @ModelAttribute("resetPasswordForm") ResetPasswordForm form,
                                BindingResult bindingResult, RedirectAttributes redirectAttributes) {
        if (form.getPassword() != null && !form.getPassword().equals(form.getConfirmPassword())) {
            bindingResult.rejectValue("confirmPassword", "mismatch", "The two passwords do not match");
        }
        if (bindingResult.hasErrors()) {
            return "account/reset-password";
        }
        try {
            resetService.resetPassword(form.getToken(), form.getPassword());
        } catch (BusinessRuleException ex) {
            FormErrors.apply(ex, bindingResult);
            return "account/reset-password";
        }
        redirectAttributes.addFlashAttribute("successMessage", "Your password has been changed. You can now log in.");
        return "redirect:/login";
    }
}
