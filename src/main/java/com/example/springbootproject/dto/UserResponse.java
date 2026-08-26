package com.example.springbootproject.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * What every endpoint returns. The id is here and only here — this is where a client
 * reads it before building the /api/users/{id} URL for a later PUT or DELETE.
 *
 * deletedAt is never exposed: as far as a client is concerned a deleted user is a 404.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {

    private Long id;

    private String name;
    private String username;
    private String email;

    private AddressDTO address;

    private String phone;
    private String website;

    private CompanyDTO company;
}
