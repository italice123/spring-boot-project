package com.example.springbootproject.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * What POST and PUT accept.
 *
 * There is deliberately no id: on POST the sequence hands it out, and on PUT the URL
 * already says which record is being replaced. Leaving it out means a body can never
 * contradict the path, so no runtime check has to defend against it.
 *
 * Every validation rule lives here rather than in UserResponse — there is nothing to
 * validate about data we are the ones sending.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserRequest {

    @NotBlank(message = "name must not be blank")
    private String name;

    @NotBlank(message = "username must not be blank")
    private String username;

    @NotBlank(message = "email must not be blank")
    @Email(message = "email format is invalid")
    private String email;

    @Valid
    private AddressDTO address;

    private String phone;
    private String website;

    @Valid
    private CompanyDTO company;
}
