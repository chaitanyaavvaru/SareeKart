package com.sareekart;

import com.sareekart.util.NullSafety;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full-context integration test against a real MySQL database.
 *
 * Requires a reachable database via standard Spring datasource environment
 * variables (SPRING_DATASOURCE_URL / USERNAME / PASSWORD). CI provisions a
 * MySQL service container; locally export them before running `mvnw test`.
 *
 * Deliberately asserts the routing rules that previously regressed:
 * public catalog access, protected cart access, and seeded admin login.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SareeKartApplicationTests {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
        new ParameterizedTypeReference<>() {};

    @Autowired
    private TestRestTemplate rest;

    @Test
    @DisplayName("context loads and health endpoint is public")
    void contextLoadsAndHealthIsPublic() {
        ResponseEntity<Map<String, Object>> response =
            rest.exchange("/health", HttpMethod.GET, null, MAP_TYPE);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(Objects.requireNonNull(response.getBody())).containsEntry("status", "UP");
    }

    @Test
    @DisplayName("product catalog is publicly readable without a token")
    void catalogIsPublic() {
        // NOTE: context-path=/api means security matchers must NOT carry the
        // /api prefix. This assertion guards that invariant.
        ResponseEntity<String> products =
            rest.getForEntity("/products?page=0&size=1", String.class);
        assertThat(products.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("cart requires authentication")
    void cartIsProtected() {
        ResponseEntity<String> response = rest.getForEntity("/cart", String.class);
        assertThat(response.getStatusCode()).isIn(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("admin endpoints reject anonymous callers")
    void adminRequiresAuth() {
        ResponseEntity<String> response = rest.getForEntity("/admin/dashboard", String.class);
        assertThat(response.getStatusCode()).isIn(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("seeded admin can authenticate and read the dashboard")
    void seededAdminLoginAndDashboard() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<Map<String, Object>> login = rest.exchange(
            "/auth/login",
            HttpMethod.POST,
            new HttpEntity<>(Map.of(
                "email", "admin@sareekart.com",
                "password", "admin123"), headers),
            MAP_TYPE);

        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> loginBody = Objects.requireNonNull(login.getBody());
        String token = ((Map<?, ?>) Objects.requireNonNull(loginBody.get("data"))).get("token").toString();
        assertThat(token).isNotBlank();

        HttpHeaders authed = new HttpHeaders();
        authed.setBearerAuth(NullSafety.requirePresent(token, "token"));
        ResponseEntity<Map<String, Object>> dashboard = rest.exchange(
            "/admin/dashboard", HttpMethod.GET, new HttpEntity<>(authed), MAP_TYPE);

        assertThat(dashboard.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(Objects.requireNonNull(dashboard.getBody()).get("success")).isEqualTo(true);
    }
}