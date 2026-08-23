package com.example.springbootproject;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * ยก context ธรรมดา ไม่ต้องใช้ Docker — ตอนนี้ยังไม่มี bean ไหนต้องการ database
 * ถ้าวันหลังมีของที่ต้องต่อ DB จริง ให้ extends {@link AbstractIntegrationTest} แทน
 */
@SpringBootTest
class SpringBootProjectApplicationTests {

    @Test
    void contextLoads() {
    }
}
