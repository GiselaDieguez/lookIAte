package ar.edu.uai.lia.lookiate.security.permission.dto;

/** Contraseña temporal generada por un blanqueo. Se muestra una sola vez al administrador. */
public record TemporaryPasswordResponse(String temporaryPassword) {
}
