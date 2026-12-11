package ar.edu.uai.lia.lookiate.audit.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/** Página de resultados (sin exponer la clase Page de Spring en el JSON). */
public record PageView<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    public static <T> PageView<T> of(Page<T> page) {
        return new PageView<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
