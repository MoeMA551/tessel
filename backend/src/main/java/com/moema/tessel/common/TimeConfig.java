package com.moema.tessel.common;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * "Today" comes from this Clock instead of LocalDate.now(),
 * so tests can pin the date and get the same result every day.
 * Also turns on @Scheduled jobs (missed-shift check, demo rota).
 */
@Configuration
@EnableScheduling
public class TimeConfig {

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
