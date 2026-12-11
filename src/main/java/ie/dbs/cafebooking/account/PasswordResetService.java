package ie.dbs.cafebooking.account;

import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.user.AppUser;
import ie.dbs.cafebooking.user.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * "Forgot password" flow:
 *
 *  1. requestReset(): user gives their username or email. If an enabled account
 *     with an email matches, a random token is created, its SHA-256 hash is stored
 *     with a 30-minute expiry, and a link containing the token is sent to the
 *     account's email. The caller always shows the same message, so the page does
 *     not reveal which usernames/emails exist.
 *  2. resetPassword(): the user opens the link and chooses a new password. The token
 *     must exist, be unused and not expired. The new password is BCrypt-hashed and
 *     the token is marked as used (single use).
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    public static final int TOKEN_VALID_MINUTES = 30;
    private static final int TOKEN_BYTES = 32;   // 256 bits of randomness

    private final AppUserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetNotifier notifier;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Base address used to build the link, from configuration - NOT from the
     * request's Host header, which an attacker could forge to send victims a link
     * to their own site (host header injection).
     */
    private final String baseUrl;

    public PasswordResetService(AppUserRepository userRepository,
                                PasswordResetTokenRepository tokenRepository,
                                PasswordEncoder passwordEncoder,
                                PasswordResetNotifier notifier,
                                Clock clock,
                                @Value("${app.base-url:http://localhost:8080}") String baseUrl) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.notifier = notifier;
        this.clock = clock;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Transactional
    public void requestReset(String usernameOrEmail) {
        String identifier = usernameOrEmail.trim();
        Optional<AppUser> match = identifier.contains("@")
                ? userRepository.findByEmailIgnoreCase(identifier)
                : userRepository.findByUsernameIgnoreCase(identifier);

        if (match.isEmpty() || !match.get().isEnabled() || match.get().getEmail() == null) {
            // Same outcome for the user either way; only the log records it.
            log.info("Password reset requested for an unknown, disabled or email-less account");
            return;
        }
        AppUser user = match.get();

        // Only the newest link should work.
        tokenRepository.deleteByUser(user);

        String rawToken = generateToken();
        LocalDateTime now = now();
        tokenRepository.save(new PasswordResetToken(user, sha256(rawToken), now, now.plusMinutes(TOKEN_VALID_MINUTES)));

        notifier.sendResetLink(user, baseUrl + "/reset-password?token=" + rawToken, TOKEN_VALID_MINUTES);
        log.info("Password reset link issued for user '{}'", user.getUsername());
    }

    @Transactional(readOnly = true)
    public boolean isTokenValid(String rawToken) {
        return findUsableToken(rawToken).isPresent();
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        PasswordResetToken token = findUsableToken(rawToken)
                .orElseThrow(() -> new BusinessRuleException(
                        "This reset link is invalid, has expired or has already been used. Please request a new one."));

        AppUser user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        token.setUsedAt(now());
        tokenRepository.save(token);
        log.info("Password reset completed for user '{}'", user.getUsername());
    }

    private Optional<PasswordResetToken> findUsableToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 100) {
            return Optional.empty();
        }
        LocalDateTime now = now();
        return tokenRepository.findByTokenHash(sha256(rawToken))
                .filter(t -> t.isUsable(now))
                .filter(t -> t.getUser().isEnabled());
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        // URL-safe Base64 so the token can go straight into a link.
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
