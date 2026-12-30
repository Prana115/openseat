package io.github.prana115.openseat.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Tests switch this off and call the jobs directly. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "openseat.scheduling", matchIfMissing = true)
class SchedulingConfig {}
