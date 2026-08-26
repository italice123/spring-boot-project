package com.example.springbootproject.dto;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Shared by UserRequest and UserResponse — an address looks the same in both directions. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddressDTO {

    private String street;
    private String suite;
    private String city;
    private String zipcode;

    @Valid
    private GeoDTO geo;
}
