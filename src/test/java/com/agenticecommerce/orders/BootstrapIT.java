package com.agenticecommerce.orders;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
class BootstrapIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17.12");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void migratesTheOrderTablesAndValidatesJpaMappings() {
        assertThat(jdbcTemplate.queryForObject("select to_regclass('orders')", String.class))
                .isEqualTo("orders");
        assertThat(jdbcTemplate.queryForObject("select to_regclass('order_lines')", String.class))
                .isEqualTo("order_lines");
    }
}
