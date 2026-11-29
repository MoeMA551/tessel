package com.moema.tessel.health;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Integration test: starts the whole app against a real PostgreSQL
 * (docker compose up db, or the postgres service in GitHub Actions).
 * Runs with `mvn verify`, not `mvn test`.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HealthIT {

    @Autowired
    private TestRestTemplate rest;

    @Test
    void healthReportsDatabaseUp() {
        ResponseEntity<HealthResponse> response = rest.getForEntity("/api/health", HealthResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().database()).isEqualTo("up");
    }
}
