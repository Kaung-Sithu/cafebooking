package ie.dbs.cafebooking.user;

import ie.dbs.cafebooking.account.PasswordResetTokenRepository;
import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AppUserService {

    private static final Logger log = LoggerFactory.getLogger(AppUserService.class);

    private final AppUserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;

    public AppUserService(AppUserRepository userRepository, PasswordResetTokenRepository tokenRepository,
                          PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<AppUser> getUsers() {
        return userRepository.findAllByOrderByUsernameAsc();
    }

    @Transactional(readOnly = true)
    public AppUser getByUsername(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new BusinessRuleException("Account not found"));
    }

    @Transactional
    public AppUser createUser(UserForm form) {
        String username = form.getUsername().trim().toLowerCase();
        String email = normaliseEmail(form.getEmail());
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new BusinessRuleException("username", "That username is already taken");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessRuleException("email", "Another account already uses this email");
        }
        // encode() produces a salted BCrypt hash; the raw password is never stored.
        AppUser user = new AppUser(username, passwordEncoder.encode(form.getPassword()),
                form.getFullName().trim(), form.getRole());
        user.setEmail(email);
        AppUser saved = userRepository.save(user);
        log.info("User account '{}' created with role {}", saved.getUsername(), saved.getRole());
        return saved;
    }

    /**
     * A logged-in user changes their own password. The current password must be
     * checked with matches() - a new encode() of the same text gives a different
     * hash because of the random salt, so hashes cannot be compared directly.
     */
    @Transactional
    public void changePassword(String username, String currentPassword, String newPassword) {
        AppUser user = getByUsername(username);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            log.warn("Password change for '{}' rejected: wrong current password", username);
            throw new BusinessRuleException("currentPassword", "Current password is incorrect");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new BusinessRuleException("newPassword", "The new password must be different from the current one");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        // Any reset link requested earlier must no longer work.
        tokenRepository.deleteByUser(user);
        log.info("User '{}' changed their password", username);
    }

    @Transactional
    public void updateEmail(String username, String newEmail) {
        AppUser user = getByUsername(username);
        String email = normaliseEmail(newEmail);
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, user.getId())) {
            throw new BusinessRuleException("email", "Another account already uses this email");
        }
        user.setEmail(email);
        userRepository.save(user);
        log.info("User '{}' updated their email address", username);
    }

    @Transactional
    public AppUser toggleEnabled(Long id, String currentUsername) {
        AppUser user = getUser(id);
        if (user.getUsername().equalsIgnoreCase(currentUsername)) {
            throw new BusinessRuleException("You cannot disable your own account");
        }
        user.setEnabled(!user.isEnabled());
        log.info("User '{}' {} by {}", user.getUsername(), user.isEnabled() ? "enabled" : "disabled", currentUsername);
        return userRepository.save(user);
    }

    @Transactional
    public void deleteUser(Long id, String currentUsername) {
        AppUser user = getUser(id);
        if (user.getUsername().equalsIgnoreCase(currentUsername)) {
            throw new BusinessRuleException("You cannot delete your own account");
        }
        // Remove the user's reset tokens first (they reference the user with a foreign key).
        tokenRepository.deleteByUser(user);
        userRepository.delete(user);
        log.warn("User '{}' deleted by {}", user.getUsername(), currentUsername);
    }

    private AppUser getUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    private String normaliseEmail(String email) {
        return email.trim().toLowerCase();
    }
}
