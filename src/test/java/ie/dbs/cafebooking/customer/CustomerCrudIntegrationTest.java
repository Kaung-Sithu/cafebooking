package ie.dbs.cafebooking.customer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end CRUD + validation test: controller -> service -> repository -> H2 database.
 * @Transactional rolls the database back after each test.
 */
@SpringBootTest
@Transactional
class CustomerCrudIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private CustomerRepository customerRepository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void validCustomerIsSavedAndUserIsRedirected() throws Exception {
        mvc.perform(post("/customers").with(csrf()).with(user("staff").roles("STAFF"))
                        .param("fullName", "Niamh Kelly")
                        .param("email", "Niamh.Kelly@Example.com")
                        .param("phone", "087 765 4321"))
                .andExpect(status().is3xxRedirection());

        assertThat(customerRepository.existsByEmailIgnoreCase("niamh.kelly@example.com")).isTrue();
    }

    @Test
    void invalidCustomerShowsErrorsAndIsNotSaved() throws Exception {
        long before = customerRepository.count();

        mvc.perform(post("/customers").with(csrf()).with(user("staff").roles("STAFF"))
                        .param("fullName", " ")
                        .param("email", "not-an-email")
                        .param("phone", "abc"))
                .andExpect(status().isOk())
                .andExpect(view().name("customer/form"))
                .andExpect(model().attributeHasFieldErrors("customerForm", "fullName", "email", "phone"));

        assertThat(customerRepository.count()).isEqualTo(before);
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        customerRepository.save(new Customer("Existing", "dup@example.com", "0870000000"));

        mvc.perform(post("/customers").with(csrf()).with(user("staff").roles("STAFF"))
                        .param("fullName", "Someone Else")
                        .param("email", "DUP@example.com")
                        .param("phone", "0871111111"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode("customerForm", "email", "business.rule"));
    }

    @Test
    void customerCanBeUpdatedAndDeletedByAdmin() throws Exception {
        Customer c = customerRepository.save(new Customer("Old Name", "edit@example.com", "0872222222"));

        mvc.perform(post("/customers/{id}", c.getId()).with(csrf()).with(user("staff").roles("STAFF"))
                        .param("fullName", "New Name")
                        .param("email", "edit@example.com")
                        .param("phone", "0872222222"))
                .andExpect(status().is3xxRedirection());
        assertThat(customerRepository.findById(c.getId())).get()
                .extracting(Customer::getFullName).isEqualTo("New Name");

        mvc.perform(post("/customers/{id}/delete", c.getId()).with(csrf()).with(user("admin").roles("ADMIN")))
                .andExpect(status().is3xxRedirection());
        assertThat(customerRepository.findById(c.getId())).isEmpty();
    }

    @Test
    void unknownCustomerShowsFriendly404() throws Exception {
        mvc.perform(get("/customers/999999").with(user("staff").roles("STAFF")))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"));
    }
}
