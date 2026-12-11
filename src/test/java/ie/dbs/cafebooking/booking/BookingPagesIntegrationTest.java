package ie.dbs.cafebooking.booking;

import ie.dbs.cafebooking.customer.Customer;
import ie.dbs.cafebooking.customer.CustomerRepository;
import ie.dbs.cafebooking.table.CafeTable;
import ie.dbs.cafebooking.table.CafeTableRepository;
import ie.dbs.cafebooking.table.TableArea;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Renders the booking pages and submits the booking form.
 *
 * Regression test for the "New booking" 500 error: the template could not be
 * rendered because the page title passed to the layout fragment contained the word
 * "new", which Thymeleaf 3.1 forbids in fragment parameters. No earlier test rendered
 * this page, so the bug was only found in the browser.
 */
@SpringBootTest
@Transactional
class BookingPagesIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private CafeTableRepository tableRepository;
    @Autowired private BookingRepository bookingRepository;

    private MockMvc mvc;
    private Long customerId;
    private Long tableId;
    private final String date = LocalDate.now().plusDays(3).toString();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        customerId = customerRepository.save(new Customer("Form Tester", "form.tester@example.com", "0870000001")).getId();
        tableId = tableRepository.save(new CafeTable(80, 4, TableArea.WINDOW)).getId();
    }

    @Test
    void newBookingPageRenders() throws Exception {
        mvc.perform(get("/bookings/new").with(user("staff").roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/form"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Confirm booking")));
    }

    @Test
    void bookingSheetRenders() throws Exception {
        mvc.perform(get("/bookings").with(user("staff").roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/list"));
    }

    @Test
    void submittingTheFormCreatesABooking() throws Exception {
        long before = bookingRepository.count();

        mvc.perform(post("/bookings").with(csrf()).with(user("staff").roles("STAFF"))
                        .param("customerId", customerId.toString())
                        .param("tableId", tableId.toString())
                        .param("bookingDate", date)
                        .param("startTime", "12:30")
                        .param("partySize", "4"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/bookings?date=" + date))
                .andExpect(flash().attributeExists("successMessage"));

        assertThat(bookingRepository.count()).isEqualTo(before + 1);
    }

    @Test
    void doubleBookingIsShownAsAFormError() throws Exception {
        mvc.perform(post("/bookings").with(csrf()).with(user("staff").roles("STAFF"))
                .param("customerId", customerId.toString()).param("tableId", tableId.toString())
                .param("bookingDate", date).param("startTime", "12:00").param("partySize", "2"));

        mvc.perform(post("/bookings").with(csrf()).with(user("staff").roles("STAFF"))
                        .param("customerId", customerId.toString()).param("tableId", tableId.toString())
                        .param("bookingDate", date).param("startTime", "13:00").param("partySize", "2"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/form"))
                .andExpect(model().attributeHasFieldErrors("bookingForm", "startTime"));
    }

    @Test
    void emptyFormShowsErrors() throws Exception {
        mvc.perform(post("/bookings").with(csrf()).with(user("staff").roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("bookingForm", "customerId", "tableId", "startTime"));
    }
}
