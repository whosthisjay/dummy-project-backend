package com.example.usermanagement.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class UpdateUserRequest {

    @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters")
    private String name;

    @Email(message = "Please provide a valid email address")
    private String email;

    @Pattern(regexp = "^[0-9+\\-\\s]{7,20}$", message = "Please provide a valid mobile number")
    private String mobile;

    @Size(min = 6, max = 100, message = "Password must be at least 6 characters")
    private String password;

    private String state;

    private String country;

    private List<String> hobbies;
}
