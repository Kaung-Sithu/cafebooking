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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * REST API contract for /api/bookings (Week 7): status codes, JSON body,
 * validation, related-ID checks, and that the database really changed (or did not).
 */
@SpringBootTest
@Transactional
class BookingApiIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private CafeTableRepository tableRepository;
    @Autowired private BookingRepository bookingRepository;

    private MockMvc mvc;
    private Long customerId;
    private Long tableId;
    private final String date = LocalDate.now().plusDays(7).toString();

    private static final RequestPostProcessor ADMIN = user("admin").roles("ADMIN");
    private static final RequestPostProcessor STAFF = user("staff").roles("STAFF");

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        customerId = customerRepository.save(new Customer("Api Tester", "api.tester@example.com", "0871234567")).getId();
        tableId = tableRepository.save(new CafeTable(90, 4, TableArea.INDOOR)).getId();
    }

    private String json(Long customer, Long table, String time, Integer partySize) {
        return """
                {"customerId": %s, "tableId": %s, "bookingDate": "%s", "startTime": "%s", "partySize": %s, "notes": "via API"}
                """.formatted(customer, table, date, time, partySize);
    }

    private Long createViaApi(String time) throws Exception {
        MvcResult result = mvc.perform(post("/api/bookings").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(customerId, tableId, time, 2)))
                .andExpect(status().isCreated())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        return Long.valueOf(body.replaceAll("(?s).*?\"id\":(\\d+).*", "$1"));
    }

    // ----- Happy path -----

    @Test
    void postCreatesBookingAndReturns201WithLocation() throws Exception {
        long before = bookingRepository.count();

        mvc.perform(post("/api/bookings").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(customerId, tableId, "12:00", 4)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("/api/bookings/")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.customerName").value("Api Tester"))
                .andExpect(jsonPath("$.startTime").value("12:00"))
                .andExpect(jsonPath("$.endTime").value("13:30"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.createdBy").value("admin"));

        assertThat(bookingRepository.count()).isEqualTo(before + 1);
    }

    @Test
    void getCollectionAndGetOneReturn200() throws Exception {
        Long id = createViaApi("09:00");

        mvc.perform(get("/api/bookings").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[*].id", hasItem(id.intValue())));

        mvc.perform(get("/api/bookings").param("date", date).with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(id.intValue())));

        mvc.perform(get("/api/bookings/{id}", id).with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.tableNumber").value(90));
    }

    @Test
    void putUpdatesBookingAndReturns200() throws Exception {
        Long id = createViaApi("10:00");

        mvc.perform(put("/api/bookings/{id}", id).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(customerId, tableId, "10:30", 3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.partySize").value(3))
                .andExpect(jsonPath("$.startTime").value("10:30"));

        assertThat(bookingRepository.findById(id)).get().extracting(Booking::getPartySize).isEqualTo(3);
    }

    @Test
    void deleteReturns204AndThenGetReturns404() throws Exception {
        Long id = createViaApi("11:00");

        mvc.perform(delete("/api/bookings/{id}", id).with(ADMIN).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/bookings/{id}", id).with(ADMIN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());
        assertThat(bookingRepository.findById(id)).isEmpty();
    }

    // ----- Invalid requests: 400 and nothing saved -----

    @Test
    void missingRequiredFieldsReturn400WithFieldErrors() throws Exception {
        long before = bookingRepository.count();

        mvc.perform(post("/api/bookings").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"notes\": \"no other fields\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.customerId").exists())
                .andExpect(jsonPath("$.fieldErrors.tableId").exists())
                .andExpect(jsonPath("$.fieldErrors.startTime").exists());

        assertThat(bookingRepository.count()).isEqualTo(before);
    }

    @Test
    void unknownCustomerIdReturns400() throws Exception {
        long before = bookingRepository.count();

        mvc.perform(post("/api/bookings").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(999999L, tableId, "12:00", 2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.customerId").exists());

        assertThat(bookingRepository.count()).isEqualTo(before);
    }

    @Test
    void partyTooBigForTableReturns400() throws Exception {
        mvc.perform(post("/api/bookings").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(customerId, tableId, "12:00", 9)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("only seats 4")));
    }

    @Test
    void doubleBookingReturns400() throws Exception {
        createViaApi("14:00");

        mvc.perform(post("/api/bookings").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(customerId, tableId, "14:30", 2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("already booked")));
    }

    @Test
    void badTimeFormatReturns400() throws Exception {
        mvc.perform(post("/api/bookings").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(customerId, tableId, "lunch", 2)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownIdReturns404() throws Exception {
        mvc.perform(get("/api/bookings/999999").with(STAFF)).andExpect(status().isNotFound());
        mvc.perform(put("/api/bookings/999999").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(customerId, tableId, "12:00", 2)))
                .andExpect(status().isNotFound());
    }

    // ----- Security -----

    @Test
    void staffCanReadButNotChangeThroughTheApi() throws Exception {
        mvc.perform(get("/api/bookings").with(STAFF)).andExpect(status().isOk());
        mvc.perform(post("/api/bookings").with(STAFF).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(customerId, tableId, "12:00", 2)))
                .andExpect(status().isForbidden());
    }

    @Test
    void modifyingRequestWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/api/bookings").with(ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content(json(customerId, tableId, "12:00", 2)))
                .andExpect(status().isForbidden());
    }
}
