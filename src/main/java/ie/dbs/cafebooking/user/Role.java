package ie.dbs.cafebooking.user;

/**
 * STAFF  - front-of-house: manage customers and bookings.
 * ADMIN  - manager: everything staff can do, plus manage tables, users,
 *          and permanently delete records.
 *
 * Spring Security adds the "ROLE_" prefix, so ADMIN becomes ROLE_ADMIN.
 */
public enum Role {
    STAFF,
    ADMIN
}
