package ie.dbs.cafebooking.config;

import ie.dbs.cafebooking.booking.Booking;
import ie.dbs.cafebooking.booking.BookingRepository;
import ie.dbs.cafebooking.booking.BookingStatus;
import ie.dbs.cafebooking.customer.Customer;
import ie.dbs.cafebooking.customer.CustomerRepository;
import ie.dbs.cafebooking.table.CafeTable;
import ie.dbs.cafebooking.table.CafeTableRepository;
import ie.dbs.cafebooking.table.TableArea;
import ie.dbs.cafebooking.user.AppUser;
import ie.dbs.cafebooking.user.AppUserRepository;
import ie.dbs.cafebooking.user.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Runs once at start-up.
 *  - If there are no user accounts, creates the first admin (and optionally a
 *    staff account) using passwords from configuration, never hard-coded.
 *  - If app.seed-sample-data=true and there are no tables yet, inserts demo data.
 * Safe to run on every start: it only inserts into empty tables.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final AppUserRepository userRepository;
    private final CafeTableRepository tableRepository;
    private final CustomerRepository customerRepository;
    private final BookingRepository bookingRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Value("${app.admin.username:admin}")
    private String adminUsername;

    @Value("${app.admin.password}")
    private String adminPassword;

    @Value("${app.admin.email:admin@cafebooking.local}")
    private String adminEmail;

    @Value("${app.staff.password:}")
    private String staffPassword;

    @Value("${app.seed-sample-data:false}")
    private boolean seedSampleData;

    public DataSeeder(AppUserRepository userRepository, CafeTableRepository tableRepository,
                      CustomerRepository customerRepository, BookingRepository bookingRepository,
                      PasswordEncoder passwordEncoder, Clock clock) {
        this.userRepository = userRepository;
        this.tableRepository = tableRepository;
        this.customerRepository = customerRepository;
        this.bookingRepository = bookingRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedUsers();
        if (seedSampleData) {
            seedSampleData();
        }
    }

    private void seedUsers() {
        if (userRepository.count() > 0) {
            addMissingAdminEmail();
            return;
        }
        AppUser admin = new AppUser(adminUsername, passwordEncoder.encode(adminPassword), "Café Manager", Role.ADMIN);
        admin.setEmail(adminEmail);
        userRepository.save(admin);
        log.info("Created initial admin account '{}'", adminUsername);

        if (staffPassword != null && !staffPassword.isBlank()) {
            AppUser staff = new AppUser("staff", passwordEncoder.encode(staffPassword), "Front of House", Role.STAFF);
            staff.setEmail("staff@cafebooking.local");
            userRepository.save(staff);
            log.info("Created initial staff account 'staff'");
        }
    }

    /**
     * Accounts created before the email column existed have no email, so they
     * could never receive a reset link. Give the first admin the configured email.
     */
    private void addMissingAdminEmail() {
        userRepository.findByUsernameIgnoreCase(adminUsername)
                .filter(admin -> admin.getEmail() == null)
                .filter(admin -> !userRepository.existsByEmailIgnoreCase(adminEmail))
                .ifPresent(admin -> {
                    admin.setEmail(adminEmail);
                    userRepository.save(admin);
                    log.info("Added email address to existing admin account '{}'", adminUsername);
                });
    }

    private void seedSampleData() {
        if (tableRepository.count() > 0) {
            return;
        }
        List<CafeTable> tables = tableRepository.saveAll(List.of(
                new CafeTable(1, 2, TableArea.WINDOW),
                new CafeTable(2, 2, TableArea.WINDOW),
                new CafeTable(3, 4, TableArea.INDOOR),
                new CafeTable(4, 4, TableArea.INDOOR),
                new CafeTable(5, 6, TableArea.INDOOR),
                new CafeTable(6, 4, TableArea.TERRACE),
                new CafeTable(7, 8, TableArea.TERRACE)));

        List<Customer> customers = customerRepository.saveAll(List.of(
                new Customer("Aoife Murphy", "aoife.murphy@example.com", "087 123 4567"),
                new Customer("Ciarán O'Brien", "ciaran.obrien@example.com", "086 555 0192"),
                new Customer("Sofia Rossi", "sofia.rossi@example.com", "085 222 7788"),
                new Customer("Liam Walsh", "liam.walsh@example.com", "+353 1 555 0101")));

        LocalDate today = LocalDate.now(clock);
        Booking b1 = booking(customers.get(0), tables.get(0), today, LocalTime.of(9, 0), 2, "Window seat requested");
        b1.setStatus(BookingStatus.COMPLETED);
        Booking b2 = booking(customers.get(1), tables.get(2), today, LocalTime.of(12, 30), 4, null);
        Booking b3 = booking(customers.get(2), tables.get(4), today, LocalTime.of(13, 0), 5, "Birthday - bring a candle");
        Booking b4 = booking(customers.get(3), tables.get(5), today.plusDays(1), LocalTime.of(10, 30), 3, null);
        Booking b5 = booking(customers.get(0), tables.get(1), today.plusDays(2), LocalTime.of(15, 0), 2, null);
        bookingRepository.saveAll(List.of(b1, b2, b3, b4, b5));

        log.info("Inserted sample data: {} tables, {} customers, 5 bookings", tables.size(), customers.size());
    }

    private Booking booking(Customer c, CafeTable t, LocalDate d, LocalTime time, int size, String notes) {
        Booking b = new Booking(c, t, d, time, size, notes);
        b.setCreatedBy("seed");
        return b;
    }
}
