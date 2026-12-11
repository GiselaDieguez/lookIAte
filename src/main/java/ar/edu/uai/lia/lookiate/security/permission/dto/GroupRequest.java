package ar.edu.uai.lia.lookiate.security.permission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Alta o modificación de un grupo: nombre, descripción y miembros (permisos y/o grupos). */
public record GroupRequest(
        @NotBlank(message = "El nombre del grupo es obligatorio")
        @Size(max = 60, message = "El nombre puede tener hasta 60 caracteres")
        String name,
        @Size(max = 200, message = "La descripción puede tener hasta 200 caracteres")
        String description,
        List<String> memberIds) {
}
