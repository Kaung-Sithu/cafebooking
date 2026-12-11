package ie.dbs.cafebooking.account;

import ie.dbs.cafebooking.user.AppUser;

/**
 * Delivers a password reset link to the account owner.
 * Two implementations: email (production) and console (development, no mail server).
 */
public interface PasswordResetNotifier {

    void sendResetLink(AppUser user, String resetLink, int validMinutes);
}
