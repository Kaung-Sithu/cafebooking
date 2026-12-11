package ie.dbs.cafebooking.account;

import ie.dbs.cafebooking.user.AppUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end: forgot password -> link -> new password -> log in, plus "My account".
 * The notifier is replaced with a mock so the test can read the link that
 * would have been emailed.
 */
@SpringBootTest
@Transactional
class PasswordResetFlowIntegrationTest {

    @Autowired private WebApplicationContext context;
    @MockitoBean private PasswordResetNotifier notifier;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String requestLinkFor(String identifier) throws Exception {
        mvc.perform(post("/forgot-password").with(csrf()).param("identifier", identifier))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attributeExists("successMessage"));
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier).sendResetLink(any(AppUser.class), link.capture(), anyInt());
        return link.getValue().substring(link.getValue().indexOf("token=") + 6);
    }

    @Test
    void fullResetFlowLetsUserLogInWithNewPassword() throws Exception {
        String token = requestLinkFor("staff@cafebooking.local");

        mvc.perform(get("/reset-password").param("token", token))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("resetPasswordForm"));

        mvc.perform(post("/reset-password").with(csrf())
                        .param("token", token).param("password", "BrandNew2026").param("confirmPassword", "BrandNew2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mvc.perform(formLogin().user("staff").password("BrandNew2026")).andExpect(authenticated());
        mvc.perform(formLogin().user("staff").password("Staff12345")).andExpect(unauthenticated());

        // The same link cannot be used twice
        mvc.perform(get("/reset-password").param("token", token))
                .andExpect(model().attribute("invalidLink", true));
    }

    @Test
    void unknownUserSeesTheSameMessageButNoEmailIsSent() throws Exception {
        mvc.perform(post("/forgot-password").with(csrf()).param("identifier", "nobody@example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attributeExists("successMessage"));
        verifyNoInteractions(notifier);
    }

    @Test
    void mismatchedOrWeakPasswordIsRejected() throws Exception {
        String token = requestLinkFor("staff");

        mvc.perform(post("/reset-password").with(csrf())
                        .param("token", token).param("password", "BrandNew2026").param("confirmPassword", "Different1"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("resetPasswordForm", "confirmPassword"));

        mvc.perform(post("/reset-password").with(csrf())
                        .param("token", token).param("password", "short").param("confirmPassword", "short"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("resetPasswordForm", "password"));
    }

    @Test
    void forgedTokenIsRejected() throws Exception {
        mvc.perform(post("/reset-password").with(csrf())
                        .param("token", "made-up-token").param("password", "BrandNew2026").param("confirmPassword", "BrandNew2026"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors());
        mvc.perform(formLogin().user("staff").password("Staff12345")).andExpect(authenticated());
    }

    @Test
    void changePasswordNeedsTheCurrentPassword() throws Exception {
        mvc.perform(post("/account/password").with(csrf()).with(user("staff").roles("STAFF"))
                        .param("currentPassword", "wrong-one").param("newPassword", "Changed2026").param("confirmPassword", "Changed2026"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("changePasswordForm", "currentPassword"));

        mvc.perform(post("/account/password").with(csrf()).with(user("staff").roles("STAFF"))
                        .param("currentPassword", "Staff12345").param("newPassword", "Changed2026").param("confirmPassword", "Changed2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/account"));

        mvc.perform(formLogin().user("staff").password("Changed2026")).andExpect(authenticated());
    }

    @Test
    void accountPageLoads() throws Exception {
        mvc.perform(get("/account").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("account/account"));
    }
}
