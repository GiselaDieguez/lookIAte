package ar.edu.uai.lia.lookiate.security.permission.dto;

import java.util.List;

/** Perfiles (grupos y/o permisos) que se asignan a un usuario. */
public record ProfilesRequest(List<String> profileIds) {
}
