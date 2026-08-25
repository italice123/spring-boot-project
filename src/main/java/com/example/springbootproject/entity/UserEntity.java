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
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Table app_user — named app_user because "user" is a reserved word in SQL Server.
 *
 * The id uses the app_user_seq sequence instead of IDENTITY: migrating the data from
 * users.json inserts ids 1-10 directly, which an IDENTITY column rejects unless
 * IDENTITY_INSERT is turned on (something Liquibase cannot issue).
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

    /**
     * Soft delete — null means still active, a value means when the row was deleted.
     * Every query exposed to clients must filter on deletedAt IS NULL.
     */
    @Column(name = "deleted_at")
    private Instant deletedAt;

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
        // name collides with UserEntity.name, so every column here is named explicitly
        @Column(name = "company_name")
        private String name;

        @Column(name = "company_catch_phrase")
        private String catchPhrase;

        @Column(name = "company_bs")
        private String bs;
    }
}
