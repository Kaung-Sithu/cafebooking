package ie.dbs.cafebooking.account;

import ie.dbs.cafebooking.user.AppUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * DEVELOPMENT ONLY: instead of sending an email, prints the reset link in the
 * IntelliJ Run console so the feature can be demonstrated without a mail server.
 *
 * Normally a token must never be logged. That is why this class is only active
 * when app.mail.enabled=false (dev and tests); production uses EmailPasswordResetNotifier.
 */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)
public class ConsolePasswordResetNotifier implements PasswordResetNotifier {

    private static final Logger log = LoggerFactory.getLogger(ConsolePasswordResetNotifier.class);

    @Override
    public void sendResetLink(AppUser user, String resetLink, int validMinutes) {
        log.info("""

                ==================== DEV EMAIL (not really sent) ====================
                To:      {}
                Subject: Reset your Café Booking password
                Open this link within {} minutes to choose a new password:
                {}
                =====================================================================""",
                user.getEmail(), validMinutes, resetLink);
    }
}
