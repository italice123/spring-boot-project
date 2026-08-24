package com.example.springbootproject.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * ตาราง app_user — ใช้ชื่อ app_user เพราะ user เป็น reserved word ของ SQL Server
 *
 * id ไม่ได้ใช้ IDENTITY แต่ใช้ sequence app_user_seq เพราะตอน migrate ข้อมูลจาก
 * users.json ต้อง insert id 1-10 ตรง ๆ ซึ่ง IDENTITY column ทำไม่ได้ถ้าไม่เปิด
 * IDENTITY_INSERT (Liquibase สั่งไม่ได้)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_user")
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "app_user_seq")
    @SequenceGenerator(name = "app_user_seq", sequenceName = "app_user_seq", allocationSize = 1)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private String email;

    @Embedded
    private Address address;

    private String phone;

    private String website;

    @Embedded
    private Company company;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Embeddable
    public static class Address {
        private String street;
        private String suite;
        private String city;
        private String zipcode;

        @Embedded
        private Geo geo;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Embeddable
    public static class Geo {
        private String lat;
        private String lng;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Embeddable
    public static class Company {
        // name ชนกับ UserEntity.name ต้องตั้งชื่อ column เองทั้งก้อน
        @Column(name = "company_name")
        private String name;

        @Column(name = "company_catch_phrase")
        private String catchPhrase;

        @Column(name = "company_bs")
        private String bs;
    }
}
