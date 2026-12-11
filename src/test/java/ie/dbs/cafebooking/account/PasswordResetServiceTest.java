package ie.dbs.cafebooking.account;

import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.user.AppUser;
import ie.dbs.cafebooking.user.AppUserRepository;
import ie.dbs.cafebooking.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.*;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the forgot-password rules (Arrange - Act - Assert).
 * Repositories and the notifier are Mockito mocks; the clock is fixed.
 */
@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final ZoneId DUBLIN = ZoneId.of("Europe/Dublin");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Mock private AppUserRepository userRepository;
    @Mock private PasswordResetTokenRepository tokenRepository;
    @Mock private PasswordResetNotifier notifier;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private PasswordResetService service;
    private AppUser staff;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(DUBLIN).toInstant(), DUBLIN);
        service = new PasswordResetService(userRepository, tokenRepository, encoder, notifier, clock,
                "http://localhost:8080");
        staff = new AppUser("staff", encoder.encode("OldPassword1"), "Front of House", Role.STAFF);
        staff.setEmail("staff@example.com");
    }

    @Test
    void requestStoresOnlyAHashAndSendsTheRawTokenInTheLink() {
        // Arrange
        when(userRepository.findByEmailIgnoreCase("staff@example.com")).thenReturn(Optional.of(staff));
        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);

        // Act
        service.requestReset("staff@example.com");

        // Assert
        verify(tokenRepository).save(saved.capture());
        verify(notifier).sendResetLink(eq(staff), link.capture(), eq(PasswordResetService.TOKEN_VALID_MINUTES));
        String rawToken = link.getValue().substring(link.getValue().indexOf("token=") + 6);

        assertThat(link.getValue()).startsWith("http://localhost:8080/reset-password?token=");
        assertThat(saved.getValue().getTokenHash())
                .isEqualTo(PasswordResetService.sha256(rawToken))
                .isNotEqualTo(rawToken);                                  // raw token never stored
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plusMinutes(30));
    }

    @Test
    void unknownAccountGetsNoTokenAndNoEmail() {
        when(userRepository.findByUsernameIgnoreCase("nobody")).thenReturn(Optional.empty());

        service.requestReset("nobody");

        verify(tokenRepository, never()).save(any());
        verifyNoInteractions(notifier);
    }

    @Test
    void disabledAccountGetsNoEmail() {
        staff.setEnabled(false);
        when(userRepository.findByUsernameIgnoreCase("staff")).thenReturn(Optional.of(staff));

        service.requestReset("staff");

        verifyNoInteractions(notifier);
    }

    @Test
    void validTokenChangesPasswordAndCanOnlyBeUsedOnce() {
        // Arrange
        PasswordResetToken token = new PasswordResetToken(staff, PasswordResetService.sha256("abc123"),
                NOW.minusMinutes(5), NOW.plusMinutes(25));
        when(tokenRepository.findByTokenHash(PasswordResetService.sha256("abc123"))).thenReturn(Optional.of(token));

        // Act
        service.resetPassword("abc123", "NewPassword9");

        // Assert
        assertThat(encoder.matches("NewPassword9", staff.getPasswordHash())).isTrue();
        assertThat(token.getUsedAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> service.resetPassword("abc123", "Another1234"))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        // Boundary: expiry time has been reached
        PasswordResetToken token = new PasswordResetToken(staff, PasswordResetService.sha256("old"),
                NOW.minusMinutes(30), NOW);
        when(tokenRepository.findByTokenHash(PasswordResetService.sha256("old"))).thenReturn(Optional.of(token));

        assertThat(service.isTokenValid("old")).isFalse();
        assertThatThrownBy(() -> service.resetPassword("old", "NewPassword9"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("expired");
        assertThat(encoder.matches("OldPassword1", staff.getPasswordHash())).isTrue();
    }

    @Test
    void tokenOneMinuteBeforeExpiryStillWorks() {
        // Boundary: just inside the 30 minutes
        PasswordResetToken token = new PasswordResetToken(staff, PasswordResetService.sha256("t"),
                NOW.minusMinutes(29), NOW.plusMinutes(1));
        when(tokenRepository.findByTokenHash(PasswordResetService.sha256("t"))).thenReturn(Optional.of(token));

        assertThat(service.isTokenValid("t")).isTrue();
    }

    @Test
    void missingTokenIsInvalid() {
        assertThat(service.isTokenValid(null)).isFalse();
        assertThat(service.isTokenValid("")).isFalse();
        verifyNoInteractions(tokenRepository);
    }
}
