package ie.dbs.cafebooking.account;

import ie.dbs.cafebooking.user.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    /** Must be called inside a @Transactional service method. */
    void deleteByUser(AppUser user);
}
