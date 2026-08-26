package com.example.springbootproject.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Shared by UserRequest and UserResponse. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeoDTO {

    private String lat;
    private String lng;
}
