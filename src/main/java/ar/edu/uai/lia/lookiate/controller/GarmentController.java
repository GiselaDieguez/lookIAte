package ar.edu.uai.lia.lookiate.controller;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.LogActivity;
import ar.edu.uai.lia.lookiate.model.Garment;
import ar.edu.uai.lia.lookiate.model.Tag;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import ar.edu.uai.lia.lookiate.service.GarmentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(value = "/garment")
public class GarmentController {

    private final GarmentService garmentService;
    private final AccessGuard accessGuard;

    public GarmentController(GarmentService garmentService, AccessGuard accessGuard) {
        this.garmentService = garmentService;
        this.accessGuard = accessGuard;
    }

    /** La prenda nueva queda en el armario del usuario logueado. */
    @LogActivity(Activity.ALTA_PRENDA)
    @PostMapping
    public ResponseEntity<Garment> create(@RequestBody Garment garment) {
        garment.setWardrobe(accessGuard.defaultWardrobe());
        return ResponseEntity.ok(garmentService.createGarment(garment));
    }

    @LogActivity(Activity.MODIFICACION_PRENDA_IMAGEN)

    @PatchMapping("/{garmentId}/update-img")
    public ResponseEntity<Void> updateImage(@PathVariable String garmentId, @RequestBody String image) {
        accessGuard.requireGarmentOwner(garmentId);
        garmentService.updateImage(garmentId, image);
        return ResponseEntity.noContent().build();
    }

    @LogActivity(Activity.MODIFICACION_PRENDA_ETIQUETAS)

    @PatchMapping("/{garmentId}/update-tags")
    public ResponseEntity<Void> updateTags(@PathVariable String garmentId, @RequestBody List<Tag> newTags) {
        accessGuard.requireGarmentOwner(garmentId);
        garmentService.updateTags(garmentId, newTags);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{garmentId}")
    public ResponseEntity<Garment> getDetails(@PathVariable String garmentId) {
        accessGuard.requireGarmentOwner(garmentId);
        return ResponseEntity.ok(garmentService.getGarmentDetails(garmentId));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Garment>> getUserGarments(@PathVariable String userId) {
        accessGuard.requireSelf(userId);
        return ResponseEntity.ok(garmentService.getUserGarments(userId));
    }

    @LogActivity(Activity.BAJA_PRENDA)

    @DeleteMapping("/{garmentId}")
    public ResponseEntity<Void> delete(@PathVariable String garmentId) {
        accessGuard.requireGarmentOwner(garmentId);
        garmentService.delete(garmentId);
        return ResponseEntity.noContent().build();
    }
}
