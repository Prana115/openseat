package io.github.prana115.openseat;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OpenSeatApplication {

    public static void main(String[] args) {
        SpringApplication.run(OpenSeatApplication.class, args);
    }

    /** All time comes from here, so tests can move the clock instead of sleeping. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
