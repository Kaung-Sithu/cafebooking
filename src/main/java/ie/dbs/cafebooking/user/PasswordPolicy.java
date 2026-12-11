package ie.dbs.cafebooking.user;

/**
 * One password rule for every form that sets a password
 * (new account, change password, reset password).
 * BCrypt only uses the first 72 bytes of a password, hence the maximum.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 72;
    public static final String LENGTH_MESSAGE = "Password must be between 8 and 72 characters";

    /** At least one letter and at least one digit. */
    public static final String PATTERN = "^(?=.*[A-Za-z])(?=.*[0-9]).+$";
    public static final String PATTERN_MESSAGE = "Password must contain at least one letter and one number";

    private PasswordPolicy() {
    }
}
