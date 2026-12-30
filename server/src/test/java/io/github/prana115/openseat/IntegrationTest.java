package io.github.prana115.openseat;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = {
        "openseat.scheduling=false",
        "openseat.token-secret=test-secret-test-secret-test-secret",
        "openseat.organizer-password=test-password"})
@AutoConfigureMockMvc
@Import(TestSetup.class)
@interface IntegrationTest {}
