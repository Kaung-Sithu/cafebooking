package ie.dbs.cafebooking.customer;

import ie.dbs.cafebooking.booking.BookingRepository;
import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CustomerService {

    private static final Logger log = LoggerFactory.getLogger(CustomerService.class);

    private final CustomerRepository customerRepository;
    private final BookingRepository bookingRepository;

    public CustomerService(CustomerRepository customerRepository, BookingRepository bookingRepository) {
        this.customerRepository = customerRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional(readOnly = true)
    public List<Customer> getCustomers(String search) {
        if (search == null || search.isBlank()) {
            return customerRepository.findAllByOrderByFullNameAsc();
        }
        return customerRepository.findByFullNameContainingIgnoreCaseOrderByFullNameAsc(search.trim());
    }

    @Transactional(readOnly = true)
    public Customer getCustomer(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", id));
    }

    @Transactional
    public Customer createCustomer(CustomerForm form) {
        String email = normaliseEmail(form.getEmail());
        if (customerRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessRuleException("email", "A customer with this email already exists");
        }
        Customer saved = customerRepository.save(
                new Customer(form.getFullName().trim(), email, form.getPhone().trim()));
        log.info("Created customer id={}", saved.getId());
        return saved;
    }

    @Transactional
    public Customer updateCustomer(Long id, CustomerForm form) {
        Customer customer = getCustomer(id);
        String email = normaliseEmail(form.getEmail());
        if (customerRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new BusinessRuleException("email", "A customer with this email already exists");
        }
        customer.setFullName(form.getFullName().trim());
        customer.setEmail(email);
        customer.setPhone(form.getPhone().trim());
        log.info("Updated customer id={}", id);
        return customerRepository.save(customer);
    }

    @Transactional
    public void deleteCustomer(Long id) {
        Customer customer = getCustomer(id);
        if (bookingRepository.existsByCustomerId(id)) {
            throw new BusinessRuleException(
                    customer.getFullName() + " has bookings on record and cannot be deleted.");
        }
        customerRepository.delete(customer);
        log.info("Deleted customer id={}", id);
    }

    private String normaliseEmail(String email) {
        return email.trim().toLowerCase();
    }
}
