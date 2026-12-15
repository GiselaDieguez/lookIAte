package ar.edu.uai.lia.lookiate.security.permission.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Alta de usuario hecha por un administrador. */
public record CreateUserRequest(
        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email no es válido")
        String email,
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
        String password,
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 80, message = "El nombre puede tener hasta 80 caracteres")
        String userName,
        List<String> profileIds) {
}
