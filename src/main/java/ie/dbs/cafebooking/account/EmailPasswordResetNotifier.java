package ie.dbs.cafebooking.account;

import ie.dbs.cafebooking.user.AppUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * PRODUCTION: emails the reset link using the SMTP server configured with
 * SPRING_MAIL_HOST, SPRING_MAIL_PORT, SPRING_MAIL_USERNAME and SPRING_MAIL_PASSWORD.
 * Active when app.mail.enabled=true.
 */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class EmailPasswordResetNotifier implements PasswordResetNotifier {

    private static final Logger log = LoggerFactory.getLogger(EmailPasswordResetNotifier.class);

    /** Spring Boot only creates a JavaMailSender when spring.mail.host is set. */
    private final ObjectProvider<JavaMailSender> mailSender;

    @Value("${app.mail.from:no-reply@cafebooking.local}")
    private String from;

    public EmailPasswordResetNotifier(ObjectProvider<JavaMailSender> mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void sendResetLink(AppUser user, String resetLink, int validMinutes) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.error("Cannot send password reset email: no mail server configured (set SPRING_MAIL_HOST)");
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(user.getEmail());
        message.setSubject("Reset your Café Booking password");
        message.setText("Hello " + user.getFullName() + ",\n\n"
                + "Someone asked to reset the password for your Café Booking account (" + user.getUsername() + ").\n"
                + "Open this link within " + validMinutes + " minutes to choose a new password:\n\n"
                + resetLink + "\n\n"
                + "If you did not ask for this, you can ignore this email. Your password has not been changed.\n");
        try {
            sender.send(message);
            log.info("Password reset email sent for user '{}'", user.getUsername());
        } catch (MailException ex) {
            // Never include the link/token in the log.
            log.error("Failed to send password reset email for user '{}': {}", user.getUsername(), ex.getMessage());
        }
    }
}
