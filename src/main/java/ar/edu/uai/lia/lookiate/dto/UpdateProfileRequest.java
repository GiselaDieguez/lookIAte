package ar.edu.uai.lia.lookiate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Datos editables del perfil. La ciudad se usa para el clima al generar outfits;
 * vacía = sin ciudad.
 */
public record UpdateProfileRequest(
        @NotBlank(message = "Ingresá tu nombre")
        @Size(max = 60, message = "El nombre puede tener hasta 60 caracteres")
        String userName,
        @Size(max = 80, message = "La ciudad puede tener hasta 80 caracteres")
        String userLocation) {
}
