package ie.dbs.cafebooking.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Starts the full application (with the H2 test database) and checks the
 * authentication and authorisation rules through real HTTP requests.
 */
@SpringBootTest
class SecurityIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void anonymousBrowserIsRedirectedToLogin() throws Exception {
        // A browser asks for HTML, so Spring Security redirects it to the login page.
        mvc.perform(get("/bookings").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void anonymousApiClientGets401() throws Exception {
        // A non-browser client (no HTML Accept header) gets 401 instead of a redirect.
        mvc.perform(get("/api/bookings"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forgotPasswordPagesArePublic() throws Exception {
        mvc.perform(get("/forgot-password")).andExpect(status().isOk());
        mvc.perform(get("/reset-password").param("token", "not-a-real-token")).andExpect(status().isOk());
    }

    @Test
    void healthCheckIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void loginPageAndCssArePublic() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/css/style.css")).andExpect(status().isOk());
    }

    @Test
    void seededAdminCanLogInWithCorrectPassword() throws Exception {
        mvc.perform(formLogin().user("admin").password("Admin12345"))
                .andExpect(authenticated().withUsername("admin").withRoles("ADMIN"));
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(formLogin().user("admin").password("wrong-password"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void staffCannotOpenStaffAccountAdmin() throws Exception {
        mvc.perform(get("/users").with(user("staff").roles("STAFF")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanOpenStaffAccountAdmin() throws Exception {
        mvc.perform(get("/users").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void staffCanViewTablesButNotAddThem() throws Exception {
        mvc.perform(get("/tables").with(user("staff").roles("STAFF")))
                .andExpect(status().isOk());
        mvc.perform(get("/tables/new").with(user("staff").roles("STAFF")))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffCannotPermanentlyDeleteABooking() throws Exception {
        // Blocked by @PreAuthorize on BookingController.deleteBooking
        mvc.perform(post("/bookings/1/delete").with(csrf()).with(user("staff").roles("STAFF")))
                .andExpect(status().isForbidden());
    }

    @Test
    void postWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/customers").with(user("staff").roles("STAFF"))
                        .param("fullName", "Test").param("email", "t@example.com").param("phone", "0871234567"))
                .andExpect(status().isForbidden());
    }

    @Test
    void securityHeadersArePresent() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void apiWorksWithBasicAuth() throws Exception {
        mvc.perform(get("/api/availability")
                        .param("date", "2099-01-01").param("time", "12:00").param("partySize", "2")
                        .with(httpBasic("staff", "Staff12345")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"));
    }

    @Test
    void apiReturnsJsonErrorForBadParameters() throws Exception {
        mvc.perform(get("/api/availability")
                        .param("date", "not-a-date").param("time", "12:00").param("partySize", "2")
                        .with(httpBasic("staff", "Staff12345")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }
}
