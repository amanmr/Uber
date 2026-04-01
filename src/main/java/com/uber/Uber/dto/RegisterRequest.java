package com.uber.Uber.dto;

import com.uber.Uber.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank
    private String fullName;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String password;

    @NotBlank
    private String phone;

    @NotNull
    private Role role;

    // Driver-specific fields (optional)
    private String vehicleModel;
    private String vehiclePlate;
    private String vehicleColor;
}
