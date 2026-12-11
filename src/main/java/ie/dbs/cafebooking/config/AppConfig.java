package ie.dbs.cafebooking.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class AppConfig {

    /**
     * The café runs on Dublin time regardless of the server's time zone
     * (cloud servers usually run on UTC). Services take a Clock so that
     * tests can replace it with a fixed time.
     */
    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Europe/Dublin"));
    }
}
