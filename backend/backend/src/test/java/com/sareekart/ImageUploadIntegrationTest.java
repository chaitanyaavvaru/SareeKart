package com.sareekart;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "app.storage.provider=local")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ImageUploadIntegrationTest {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
        new ParameterizedTypeReference<>() {};

    @Autowired private TestRestTemplate rest;
    private static String customerToken, adminToken;
    private static long productId;

    private static Map<String, Object> bodyOf(ResponseEntity<Map<String, Object>> res) {
        return Objects.requireNonNull(res.getBody(), "Response body must not be null");
    }

    private static Map<?, ?> dataMap(ResponseEntity<Map<String, Object>> res) {
        Object data = bodyOf(res).get("data");
        assertThat(data).isInstanceOf(Map.class);
        return (Map<?, ?>) data;
    }

    private String login(String email, String password) {
        var res = rest.exchange("/auth/login", HttpMethod.POST,
            new HttpEntity<>(Map.of("email", email, "password", password), json(null)), MAP_TYPE);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        return Objects.requireNonNull(dataMap(res).get("token"), "token must not be null").toString();
    }

    private @NonNull HttpHeaders json(@Nullable String token) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        if (token != null && !token.isBlank()) h.setBearerAuth(token);
        return h;
    }

    private ResponseEntity<Map<String, Object>> upload(long pid, byte[] content,
                                                     String contentType, String originalFilename,
                                                     String token) {
        var filePart = new org.springframework.mock.web.MockMultipartFile(
            "files", originalFilename, contentType, content);

        var parts = new org.springframework.util.LinkedMultiValueMap<String, Object>();
        parts.add("files", filePart.getResource());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        if (token != null && !token.isBlank()) headers.setBearerAuth(token);

        var requestEntity = new HttpEntity<>(parts, headers);
        return rest.exchange("/products/" + pid + "/images", HttpMethod.POST,
            requestEntity, MAP_TYPE);
    }

    private long createProduct(String skuSuffix) {
        HttpHeaders adminAuth = json(adminToken);
        var res = rest.exchange("/admin/products", HttpMethod.POST,
            new HttpEntity<>(Map.of("name", "Image Test Saree", "categoryId", 1,
                "basePrice", 1000, "sku", "SK-IMG-" + skuSuffix), adminAuth), MAP_TYPE);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        return ((Number) Objects.requireNonNull(dataMap(res).get("id"), "id must not be null")).longValue();
    }

    // ── flow ─────────────────────────────────────────────────────────────────

    @Test
    @Order(1)
    void setup() {
        customerToken = login("customer@sareekart.com", "customer123");
        adminToken = login("admin@sareekart.com", "admin123");
        productId = createProduct(String.valueOf(System.nanoTime() % 1_000_000_000L));
    }

    @Test
    @Order(2)
    @DisplayName("valid JPEG upload succeeds")
    void validUpload() {
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        var res = upload(productId, jpeg, "image/jpeg", "saree.jpg", adminToken);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
    }

    @Test
    @Order(3)
    @DisplayName("unsupported MIME rejected")
    void unsupportedMimeRejected() {
        var res = upload(productId, "malicious".getBytes(), "application/pdf", "evil.pdf", adminToken);
        assertThat(res.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    @Order(4)
    @DisplayName("executable magic-bytes rejected even with image Content-Type")
    void executableRejected() {
        byte[] elf = {0x7F, 'E', 'L', 'F', 0x02};
        var res = upload(productId, elf, "image/jpeg", "trojan.jpg", adminToken);
        assertThat(res.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    @Order(5)
    @DisplayName("empty file rejected")
    void emptyFileRejected() {
        var res = upload(productId, new byte[0], "image/png", "empty.png", adminToken);
        assertThat(res.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    @Order(6)
    @DisplayName("customer and anonymous uploads rejected")
    void authorizationBoundaries() {
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

        ResponseEntity<Map<String, Object>> anon = upload(productId, jpeg, "image/jpeg", "a.jpg", null);
        assertThat(anon.getStatusCode().value()).isIn(401, 403);

        ResponseEntity<Map<String, Object>> cust = upload(productId, jpeg, "image/jpeg", "b.jpg", customerToken);
        assertThat(cust.getStatusCode().value()).isEqualTo(403);
    }

    @Test
    @Order(7)
    @DisplayName("delete idempotent — nonexistent URL doesn't throw")
    void deleteIdempotent() {
        ResponseEntity<Map<String, Object>> res = rest.exchange(
            "/products/" + productId + "/images?url=/uploads/products/nonexistent.png",
            HttpMethod.DELETE, new HttpEntity<>(json(adminToken)), MAP_TYPE);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
    }

    @Test
    @Order(8)
    @DisplayName("product retrieval regression after image ops")
    void productRetrievalRegression() {
        ResponseEntity<Map<String, Object>> res = rest.exchange(
            "/products/" + productId, HttpMethod.GET, null, MAP_TYPE);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        Map<?, ?> product = dataMap(res);
        assertThat(product.get("name")).isEqualTo("Image Test Saree");
    }

    @Test
    @Order(9)
    @DisplayName("updating product with images and variants retains Hibernate orphanRemoval collections")
    void updateProductWithVariants_preservesOrphanRemovalCollections() {
        String variantSku = "SK-VAR-" + productId;
        Map<String, Object> updateBody = Map.of(
            "name", "Image Test Saree Updated",
            "categoryId", 1,
            "basePrice", 1200,
            "sku", "SK-UPD-" + productId,
            "active", true,
            "images", List.of(Map.of(
                "url", "/uploads/products/sample.png",
                "altText", "Front drape",
                "isPrimary", true,
                "sortOrder", 0
            )),
            "variants", List.of(Map.of(
                "size", "Free Size",
                "color", "Crimson",
                "stockQuantity", 12,
                "priceAdjustment", 0,
                "sku", variantSku,
                "active", true
            ))
        );

        ResponseEntity<Map<String, Object>> firstUpdate = rest.exchange(
            "/admin/products/" + productId, HttpMethod.PUT,
            new HttpEntity<>(updateBody, json(adminToken)), MAP_TYPE);
        assertThat(firstUpdate.getStatusCode().value()).isEqualTo(200);
        assertThat(dataMap(firstUpdate).get("name")).isEqualTo("Image Test Saree Updated");

        // Re-updating with the same variant SKU exercises orphanRemoval flush prior to SKU uniqueness check
        ResponseEntity<Map<String, Object>> secondUpdate = rest.exchange(
            "/admin/products/" + productId, HttpMethod.PUT,
            new HttpEntity<>(updateBody, json(adminToken)), MAP_TYPE);
        assertThat(secondUpdate.getStatusCode().value()).isEqualTo(200);
        assertThat(dataMap(secondUpdate).get("totalStock")).isEqualTo(12);
    }
}