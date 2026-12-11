package ar.edu.uai.lia.lookiate.security.dto;

import jakarta.validation.constraints.NotBlank;

/** POST /auth/login */
public record LoginRequest(
        @NotBlank(message = "El email es obligatorio") String email,
        @NotBlank(message = "La contraseña es obligatoria") String password) {
}
