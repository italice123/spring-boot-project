package com.example.springbootproject;

import org.junit.jupiter.api.Test;

/**
 * ตอนนี้ทุก bean ต่อ database จริงแล้ว จึงต้องยก context บน SQL Server ของ Testcontainers
 * (Liquibase จะสร้าง schema + migrate ข้อมูลจาก users.json ให้เหมือน production)
 */
class SpringBootProjectApplicationTests extends AbstractIntegrationTest {

    @Test
    void contextLoads() {
    }
}
