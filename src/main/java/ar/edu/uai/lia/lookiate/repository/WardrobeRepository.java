package ar.edu.uai.lia.lookiate.repository;

import ar.edu.uai.lia.lookiate.model.Wardrobe;

import java.util.List;

public interface WardrobeRepository extends Repository<Wardrobe, String> {

    /** Armarios de un usuario (para asignar las prendas nuevas al usuario logueado). */
    List<Wardrobe> findByUser(String userId);
}
