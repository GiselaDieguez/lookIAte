package ar.edu.uai.lia.lookiate.controller;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.LogActivity;
import ar.edu.uai.lia.lookiate.model.Garment;
import ar.edu.uai.lia.lookiate.model.Wardrobe;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import ar.edu.uai.lia.lookiate.service.WardrobeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(value = "/wardrobe")
public class WardrobeController {

    private final WardrobeService wardrobeService;
    private final AccessGuard accessGuard;

    public WardrobeController(WardrobeService wardrobeService, AccessGuard accessGuard) {
        this.wardrobeService = wardrobeService;
        this.accessGuard = accessGuard;
    }

    /** El armario nuevo siempre es del usuario logueado (se ignora el user del body). */
    @LogActivity(Activity.ALTA_ARMARIO)
    @PostMapping
    public ResponseEntity<Wardrobe> create(@RequestBody Wardrobe wardrobe) {
        wardrobe.setUser(accessGuard.currentUser());
        return ResponseEntity.ok(wardrobeService.createWardrobe(wardrobe));
    }

    @GetMapping("/{wardrobeId}")
    public ResponseEntity<Wardrobe> getDetails(@PathVariable String wardrobeId) {
        accessGuard.requireWardrobeOwner(wardrobeId);
        return ResponseEntity.ok(wardrobeService.getDetails(wardrobeId));
    }

    @GetMapping("/{wardrobeId}/garments")
    public ResponseEntity<List<Garment>> listGarments(@PathVariable String wardrobeId) {
        accessGuard.requireWardrobeOwner(wardrobeId);
        return ResponseEntity.ok(wardrobeService.listGarments(wardrobeId));
    }

    /** Mueve una prenda propia a otro armario propio. */
    @LogActivity(Activity.PRENDA_A_ARMARIO)
    @PostMapping("/{wardrobeId}/garments/{garmentId}")
    public ResponseEntity<Void> addGarment(@PathVariable String wardrobeId, @PathVariable String garmentId) {
        accessGuard.requireWardrobeOwner(wardrobeId);
        accessGuard.requireGarmentOwner(garmentId);
        wardrobeService.addGarment(wardrobeId, garmentId);
        return ResponseEntity.noContent().build();
    }

    @LogActivity(Activity.PRENDA_FUERA_DE_ARMARIO)

    @DeleteMapping("/{wardrobeId}/garments/{garmentId}")
    public ResponseEntity<Void> removeGarment(@PathVariable String wardrobeId, @PathVariable String garmentId) {
        accessGuard.requireWardrobeOwner(wardrobeId);
        accessGuard.requireGarmentOwner(garmentId);
        wardrobeService.removeGarment(wardrobeId, garmentId);
        return ResponseEntity.noContent().build();
    }
}
