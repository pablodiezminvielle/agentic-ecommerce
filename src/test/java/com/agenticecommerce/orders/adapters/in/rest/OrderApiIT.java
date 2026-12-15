package com.agenticecommerce.orders.adapters.in.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class OrderApiIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17.12");

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void createsAndReadsAnOrderWithTheContractRepresentation() throws Exception {
        ResponseEntity<String> created = post("""
                {"customerId":"customer-123","lines":[
                  {"sku":"SKU-001","quantity":2,"unitPrice":12.50},
                  {"sku":"SKU-002","quantity":1,"unitPrice":0.00}
                ]}
                """);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        URI location = created.getHeaders().getLocation();
        assertThat(location).isNotNull();
        assertThat(location.toString()).matches("/api/v1/orders/[0-9a-f-]{36}");
        JsonNode body = json(created);
        assertThat(body.get("id").asText()).isEqualTo(location.getPath().substring("/api/v1/orders/".length()));
        assertThat(body.get("customerId").asText()).isEqualTo("customer-123");
        assertThat(body.get("status").asText()).isEqualTo("CREATED");
        assertThat(body.get("currency").asText()).isEqualTo("USD");
        assertThat(Instant.parse(body.get("createdAt").asText())).isNotNull();
        assertThat(body.get("lines")).hasSize(2);
        assertThat(body.at("/lines/0/sku").asText()).isEqualTo("SKU-001");
        assertThat(body.at("/lines/0/quantity").asInt()).isEqualTo(2);
        assertThat(body.at("/lines/0/unitPrice").decimalValue()).isEqualByComparingTo("12.50");
        assertThat(body.at("/lines/0/lineTotal").decimalValue()).isEqualByComparingTo("25.00");
        assertThat(body.at("/lines/1/lineTotal").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(body.get("total").decimalValue()).isEqualByComparingTo("25.00");

        ResponseEntity<String> fetched = http.getForEntity(location.toString(), String.class);
        assertThat(fetched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(fetched)).isEqualTo(body);
    }

    @Test
    void reportsMissingOrderAndInvalidIdAsProblems() throws Exception {
        String missingPath = "/api/v1/orders/" + UUID.randomUUID();
        assertProblem(http.getForEntity(missingPath, String.class), 404, missingPath);
        assertProblem(http.getForEntity("/api/v1/orders/not-a-uuid", String.class), 400,
                "/api/v1/orders/not-a-uuid");
    }

    @Test
    void reportsMalformedJsonAndMissingBodyAsProblems() throws Exception {
        assertProblem(post("{"), 400, "/api/v1/orders");
        assertProblem(post(""), 400, "/api/v1/orders");
    }

    @Test
    void preservesFrameworkHeadersOnMethodAndMediaTypeErrors() throws Exception {
        ResponseEntity<String> wrongMethod = http.exchange("/api/v1/orders", HttpMethod.PUT,
                HttpEntity.EMPTY, String.class);
        assertProblem(wrongMethod, 405, "/api/v1/orders");
        assertThat(wrongMethod.getHeaders().getAllow()).contains(HttpMethod.POST);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_PLAIN);
        ResponseEntity<String> wrongMediaType = http.postForEntity("/api/v1/orders",
                new HttpEntity<>("not json", headers), String.class);
        assertProblem(wrongMediaType, 415, "/api/v1/orders");
    }

    @Test
    void reportsBoundaryValidationWithFieldPaths() throws Exception {
        ResponseEntity<String> invalid = post("""
                {"customerId":" ","lines":[
                  {"sku":" ","quantity":0,"unitPrice":-1},
                  null
                ]}
                """);
        JsonNode body = assertProblem(invalid, 400, "/api/v1/orders");
        assertThat(body.get("errors")).hasSize(5);
        assertThat(body.get("errors").toString()).contains("customerId", "lines[0].sku",
                "lines[0].quantity", "lines[0].unitPrice", "lines[1]");
        assertThat(body.get("errors").get(0).has("message")).isTrue();
    }

    @Test
    void reportsBoundsAndMissingFields() throws Exception {
        assertValidationField(post("""
                {"customerId":"customer","lines":[]}
                """), "lines");
        assertValidationField(post("""
                {"customerId":"customer"}
                """), "lines");
        assertValidationField(post("""
                {"customerId":"%s","lines":[{"sku":"sku","quantity":1,"unitPrice":0}]}
                """.formatted("x".repeat(101))), "customerId");
        assertValidationField(post("""
                {"customerId":"customer","lines":[{"sku":"%s","quantity":10001,"unitPrice":0}]}
                """.formatted("x".repeat(65))), "lines[0].sku");
        assertValidationField(post("""
                {"customerId":"customer","lines":[{"sku":"sku","unitPrice":0}]}
                """), "lines[0].quantity");
    }

    @Test
    void reportsCurrencyPrecisionAndDatabaseRangeAsBadRequests() throws Exception {
        assertProblem(post("""
                {"customerId":"customer","lines":[{"sku":"sku","quantity":1,"unitPrice":1.001}]}
                """), 400, "/api/v1/orders");
        assertProblem(post("""
                {"customerId":"customer","lines":[{"sku":"sku","quantity":2,
                  "unitPrice":9999999999999999.99}]}
                """), 400, "/api/v1/orders");
    }

    @Test
    void hidesInternalDetailsFromUnexpectedFailures() throws Exception {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into orders (id, customer_id, status, currency, total, created_at) "
                        + "values (?, ?, ?, ?, ?, ?)", id, "customer", "CREATED", "USD", 0,
                Timestamp.from(Instant.now()));
        JsonNode body = assertProblem(http.getForEntity("/api/v1/orders/" + id, String.class),
                500, "/api/v1/orders/" + id);
        assertThat(body.get("detail").asText()).isEqualTo("An unexpected error occurred");
        assertThat(body.toString()).doesNotContain("Order must have");
    }

    private ResponseEntity<String> post(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return http.postForEntity("/api/v1/orders", new HttpEntity<>(body, headers), String.class);
    }

    private void assertValidationField(ResponseEntity<String> response, String field) throws Exception {
        JsonNode body = assertProblem(response, 400, "/api/v1/orders");
        assertThat(body.get("errors").toString()).contains(field);
    }

    private JsonNode assertProblem(ResponseEntity<String> response, int status, String path) throws Exception {
        assertThat(response.getStatusCode().value()).isEqualTo(status);
        assertThat(MediaType.APPLICATION_PROBLEM_JSON.isCompatibleWith(response.getHeaders().getContentType())).isTrue();
        JsonNode body = json(response);
        assertThat(body.get("type").asText()).isEqualTo("about:blank");
        assertThat(body.get("title").asText()).isEqualTo(HttpStatus.valueOf(status).getReasonPhrase());
        assertThat(body.get("status").asInt()).isEqualTo(status);
        assertThat(body.get("detail").asText()).isNotBlank();
        assertThat(body.get("instance").asText()).isEqualTo(path);
        return body;
    }

    private JsonNode json(ResponseEntity<String> response) throws Exception {
        return mapper.readTree(response.getBody());
    }
}
