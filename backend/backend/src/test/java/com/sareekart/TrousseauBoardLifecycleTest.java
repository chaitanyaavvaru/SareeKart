package com.sareekart;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.sareekart.client.RazorpayGateway;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full-stack integration test for Phase 11 — Trousseau Board & Ceremony Lifecycle.
 *
 * Covers:
 *  - Board create / get / update / archive
 *  - Ceremony add / remove
 *  - Item add (valid product, out-of-stock, non-existent)
 *  - Collaborator invite → share token returned
 *  - Public share view via token
 *  - Vote cast + duplicate vote idempotency
 *  - Cart conversion
 *  - Owner-auth enforcement (other customer → 403/404)
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class TrousseauBoardLifecycleTest {

    @Autowired private TestRestTemplate rest;
    @MockitoBean private RazorpayGateway razorpayGateway;

    private static String customerToken;
    private static String otherToken;
    private static String adminToken;
    private static Long boardId;
    private static Long ceremonyId;
    private static Long itemId;
    private static Long collaboratorId;
    private static String shareToken;
    private static Long productId;

    // ── helpers ──────────────────────────────────────────────────────────────

    private String login(String email, String password) {
        Map<?, ?> res = rest.postForObject("/auth/login",
                Map.of("email", email, "password", password), Map.class);
        Map<?, ?> data = (Map<?, ?>) res.get("data");
        return (String) data.get("token");
    }

    private String register(String email, String password, String firstName, String lastName) {
        Map<?, ?> res = rest.postForObject("/auth/register",
                Map.of("email", email, "password", password,
                       "firstName", firstName, "lastName", lastName),
                Map.class);
        if (res != null && Boolean.TRUE.equals(res.get("success"))) {
            Map<?, ?> data = (Map<?, ?>) res.get("data");
            return (String) data.get("token");
        }
        // Already registered — just login
        return login(email, password);
    }

    private HttpEntity<Object> auth(Object body, String token) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) h.setBearerAuth(token);
        return new HttpEntity<>(body, h);
    }

    private HttpEntity<Void> authGet(String token) {
        HttpHeaders h = new HttpHeaders();
        if (token != null) h.setBearerAuth(token);
        return new HttpEntity<>(h);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> data(Map<?, ?> response) {
        return (Map<String, Object>) response.get("data");
    }

    // ── setup ─────────────────────────────────────────────────────────────────

    @BeforeEach
    void ensureTokens() {
        if (customerToken == null)
            customerToken = login("customer@sareekart.com", "customer123");
        if (adminToken == null)
            adminToken = login("admin@sareekart.com", "admin123");
        if (otherToken == null)
            otherToken = register("trousseau.other@test.com", "Test1234!",
                    "Other", "Customer");
    }

    // ── Seed a product via admin API ──────────────────────────────────────────

    @Test @Order(0) @DisplayName("Seed a test product via admin API")
    void seedProduct() {
        ResponseEntity<Map> res = rest.exchange(
                "/admin/products", HttpMethod.POST,
                auth(Map.of(
                        "name", "Trousseau Test Saree",
                        "slug", "trousseau-test-saree-" + System.currentTimeMillis(),
                        "description", "A test saree for trousseau integration tests",
                        "basePrice", 4999,
                        "categoryId", 1,
                        "fabric", "Silk",
                        "occasion", "Wedding",
                        "sku", "TT-SAREE-" + System.currentTimeMillis(),
                        "active", true,
                        "variants", List.of(Map.of(
                                "color", "Red",
                                "size", "FREE",
                                "stockQuantity", 10,
                                "price", 4999,
                                "active", true
                        ))
                ), adminToken), Map.class);
        assertThat(res.getStatusCode().value()).isIn(200, 201);
        Map<String, Object> d = data(res.getBody());
        productId = ((Number) d.get("id")).longValue();
        assertThat(productId).isPositive();
    }

    // ── Board lifecycle ───────────────────────────────────────────────────────

    @Test @Order(1) @DisplayName("Create trousseau board")
    void createBoard() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards", HttpMethod.POST,
                auth(Map.of("title", "My Wedding Trousseau 2025"), customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(201);
        Map<String, Object> d = data(res.getBody());
        assertThat(d).containsKey("id");
        boardId = ((Number) d.get("id")).longValue();
        assertThat(d.get("title")).isEqualTo("My Wedding Trousseau 2025");
        assertThat(d.get("status")).isEqualTo("ACTIVE");
    }

    @Test @Order(2) @DisplayName("Cannot create a second active board")
    void cannotCreateDuplicateBoard() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards", HttpMethod.POST,
                auth(Map.of("title", "Duplicate Board"), customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(400);
    }

    @Test @Order(3) @DisplayName("Get my active board")
    void getMyBoard() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/mine", HttpMethod.GET, authGet(customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        Map<String, Object> d = data(res.getBody());
        assertThat(d.get("id")).isEqualTo(boardId.intValue());
    }

    @Test @Order(4) @DisplayName("Update board title")
    void updateBoard() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/" + boardId, HttpMethod.PUT,
                auth(Map.of("title", "Updated Trousseau 2025"), customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        assertThat(data(res.getBody()).get("title")).isEqualTo("Updated Trousseau 2025");
    }

    @Test @Order(5) @DisplayName("Other customer cannot update board (403 or 404)")
    void otherCustomerCannotUpdateBoard() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/" + boardId, HttpMethod.PUT,
                auth(Map.of("title", "Hijacked"), otherToken), Map.class);
        assertThat(res.getStatusCode().value()).isIn(403, 404);
    }

    @Test @Order(6) @DisplayName("Other customer cannot subscribe to another customer's SSE stream (403 or 404)")
    void otherCustomerCannotStreamBoard() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(otherToken);
        headers.setAccept(List.of(MediaType.TEXT_EVENT_STREAM));
        ResponseEntity<String> res = rest.exchange(
                "/trousseau/boards/" + boardId + "/stream", HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
        assertThat(res.getStatusCode().value()).isIn(403, 404);
    }

    // ── Ceremony ──────────────────────────────────────────────────────────────

    @Test @Order(10) @DisplayName("Add ceremony to board")
    void addCeremony() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/" + boardId + "/ceremonies", HttpMethod.POST,
                auth(Map.of("name", "Wedding Day", "ceremonyType", "WEDDING"), customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(201);
        Map<String, Object> d = data(res.getBody());
        assertThat(d).containsKey("id");
        ceremonyId = ((Number) d.get("id")).longValue();
        assertThat(d.get("ceremonyType")).isEqualTo("WEDDING");
    }

    // ── Items ─────────────────────────────────────────────────────────────────

    @Test @Order(20) @DisplayName("Add valid product to ceremony")
    void addValidItem() {
        assertThat(productId).as("productId must be seeded in @Order(0)").isNotNull();
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/" + boardId + "/ceremonies/" + ceremonyId + "/items",
                HttpMethod.POST,
                auth(Map.of("productId", productId, "quantity", 1), customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(201);
        Map<String, Object> d = data(res.getBody());
        assertThat(d).containsKey("id");
        itemId = ((Number) d.get("id")).longValue();
        assertThat(((Number) d.get("productId")).longValue()).isEqualTo(productId);
    }

    @Test @Order(21) @DisplayName("Cannot add same product twice to ceremony")
    void cannotAddDuplicateItem() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/" + boardId + "/ceremonies/" + ceremonyId + "/items",
                HttpMethod.POST,
                auth(Map.of("productId", productId, "quantity", 1), customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(400);
    }

    @Test @Order(22) @DisplayName("Non-existent product is rejected (404)")
    void nonExistentProductRejected() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/" + boardId + "/ceremonies/" + ceremonyId + "/items",
                HttpMethod.POST,
                auth(Map.of("productId", 999999, "quantity", 1), customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(404);
    }

    // ── Collaborators ─────────────────────────────────────────────────────────

    @Test @Order(30) @DisplayName("Add collaborator and receive share token")
    void addCollaborator() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/" + boardId + "/collaborators", HttpMethod.POST,
                auth(Map.of("name", "Amma", "phone", "+919876543210"), customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(201);
        Map<String, Object> d = data(res.getBody());
        collaboratorId = ((Number) d.get("id")).longValue();
        shareToken = (String) d.get("shareToken");
        assertThat(shareToken).isNotBlank().hasSize(64);
        assertThat(d.get("status")).isEqualTo("PENDING");
    }

    // ── Public Share View ─────────────────────────────────────────────────────

    @Test @Order(31) @DisplayName("Public share token returns board view (no auth required)")
    void publicShareView() {
        ResponseEntity<Map> res = rest.getForEntity(
                "/trousseau/share/" + shareToken, Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        assertThat(data(res.getBody()).get("id")).isEqualTo(boardId.intValue());
    }

    @Test @Order(32) @DisplayName("Invalid share token is rejected (400)")
    void invalidShareTokenRejected() {
        ResponseEntity<Map> res = rest.getForEntity(
                "/trousseau/share/invalid-token-xyz", Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(400);
    }

    // ── Voting ────────────────────────────────────────────────────────────────

    @Test @Order(40) @DisplayName("Cast LOVE vote via share token")
    void castVote() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/share/" + shareToken + "/vote/" + itemId, HttpMethod.POST,
                auth(Map.of("reaction", "LOVE"), null), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        @SuppressWarnings("unchecked")
        Map<String, Object> counts = (Map<String, Object>) data(res.getBody()).get("voteCounts");
        assertThat(((Number) counts.get("LOVE")).longValue()).isEqualTo(1L);
    }

    @Test @Order(41) @DisplayName("Duplicate vote updates reaction (idempotent upsert)")
    void duplicateVoteUpdatesReaction() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/share/" + shareToken + "/vote/" + itemId, HttpMethod.POST,
                auth(Map.of("reaction", "SKIP"), null), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        @SuppressWarnings("unchecked")
        Map<String, Object> counts = (Map<String, Object>) data(res.getBody()).get("voteCounts");
        assertThat(((Number) counts.get("LOVE")).longValue()).isEqualTo(0L);
        assertThat(((Number) counts.get("SKIP")).longValue()).isEqualTo(1L);
    }

    // ── Cart Conversion ───────────────────────────────────────────────────────

    @Test @Order(50) @DisplayName("Convert ceremony items to cart")
    void convertToCart() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/" + boardId + "/ceremonies/" + ceremonyId + "/cart",
                HttpMethod.POST,
                auth(Map.of("itemIds", List.of(itemId)), customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        Map<String, Object> d = data(res.getBody());
        assertThat(((Number) d.get("convertedCount")).intValue()).isGreaterThanOrEqualTo(1);
    }

    // ── Revoke Collaborator ───────────────────────────────────────────────────

    @Test @Order(60) @DisplayName("Revoke collaborator invalidates share token")
    void revokeCollaborator() {
        rest.exchange(
                "/trousseau/boards/" + boardId + "/collaborators/" + collaboratorId,
                HttpMethod.DELETE, authGet(customerToken), Map.class);
        // Revoked token returns 400
        ResponseEntity<Map> res = rest.getForEntity(
                "/trousseau/share/" + shareToken, Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(400);
    }

    // ── Archive Board ─────────────────────────────────────────────────────────

    @Test @Order(90) @DisplayName("Archive board")
    void archiveBoard() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/" + boardId, HttpMethod.DELETE,
                authGet(customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
    }

    @Test @Order(91) @DisplayName("After archive, getMyBoard returns 404")
    void archivedBoardNotFound() {
        ResponseEntity<Map> res = rest.exchange(
                "/trousseau/boards/mine", HttpMethod.GET, authGet(customerToken), Map.class);
        assertThat(res.getStatusCode().value()).isEqualTo(404);
    }
}
