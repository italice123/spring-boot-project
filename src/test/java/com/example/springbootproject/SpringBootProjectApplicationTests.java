package com.example.springbootproject;

import org.junit.jupiter.api.Test;

/**
 * Every bean now talks to a real database, so the context has to boot against the
 * SQL Server started by Testcontainers (Liquibase creates the schema and migrates
 * the users.json data exactly as it does in production).
 */
class SpringBootProjectApplicationTests extends AbstractIntegrationTest {

    @Test
    void contextLoads() {
    }
}
