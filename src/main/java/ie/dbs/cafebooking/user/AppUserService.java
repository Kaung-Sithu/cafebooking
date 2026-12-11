package ie.dbs.cafebooking.user;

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
    private final PasswordEncoder passwordEncoder;

    public AppUserService(AppUserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<AppUser> getUsers() {
        return userRepository.findAllByOrderByUsernameAsc();
    }

    @Transactional
    public AppUser createUser(UserForm form) {
        String username = form.getUsername().trim().toLowerCase();
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new BusinessRuleException("username", "That username is already taken");
        }
        AppUser user = new AppUser(username, passwordEncoder.encode(form.getPassword()),
                form.getFullName().trim(), form.getRole());
        AppUser saved = userRepository.save(user);
        log.info("User account '{}' created with role {}", saved.getUsername(), saved.getRole());
        return saved;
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
        userRepository.delete(user);
        log.warn("User '{}' deleted by {}", user.getUsername(), currentUsername);
    }

    private AppUser getUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }
}
