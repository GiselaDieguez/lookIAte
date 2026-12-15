package ar.edu.uai.lia.lookiate.controller;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.LogActivity;
import ar.edu.uai.lia.lookiate.dto.LikeResult;
import ar.edu.uai.lia.lookiate.dto.OutfitAlternativeRequest;
import ar.edu.uai.lia.lookiate.dto.OutfitGenerationResult;
import ar.edu.uai.lia.lookiate.dto.SaveOutfitRequest;
import ar.edu.uai.lia.lookiate.model.Outfit;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import ar.edu.uai.lia.lookiate.service.OutfitService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(value = "/outfit")
public class OutfitController {

    private final OutfitService outfitService;
    private final AccessGuard accessGuard;

    public OutfitController(OutfitService outfitService, AccessGuard accessGuard) {
        this.outfitService = outfitService;
        this.accessGuard = accessGuard;
    }

    @LogActivity(Activity.GENERACION_OUTFIT_IA)

    @PostMapping("/generate")
    public ResponseEntity<OutfitGenerationResult> generate(@RequestParam String userId, @RequestParam String context) {
        accessGuard.requireSelf(userId);
        return ResponseEntity.ok(outfitService.generateOutfit(userId, context));
    }

    /** Alternativa para una propuesta todavía no guardada. El usuario sale del token. */
    @LogActivity(Activity.ALTERNATIVA_OUTFIT_IA)
    @PostMapping("/alternative")
    public ResponseEntity<OutfitGenerationResult> alternative(@RequestBody OutfitAlternativeRequest request) {
        request.setUserId(accessGuard.currentUserId());
        return ResponseEntity.ok(outfitService.getAlternative(
                request.getUserId(), request.getContext(), request.getCurrentGarmentIds()));
    }

    /** Guarda la propuesta (o la versión editada) con la visibilidad elegida. El dueño sale del token. */
    @LogActivity(Activity.ALTA_OUTFIT)
    @PostMapping
    public ResponseEntity<Outfit> save(@RequestBody SaveOutfitRequest request) {
        request.setUserId(accessGuard.currentUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(outfitService.saveOutfit(request));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Outfit>> getUserOutfits(@PathVariable String userId) {
        accessGuard.requireSelf(userId);
        return ResponseEntity.ok(outfitService.getUserOutfits(userId));
    }

    @LogActivity(Activity.BAJA_OUTFIT)

    @DeleteMapping("/{outfitId}")
    public ResponseEntity<Void> delete(@PathVariable String outfitId) {
        accessGuard.requireOutfitOwner(outfitId);
        outfitService.deleteOutfit(outfitId);
        return ResponseEntity.noContent().build();
    }

    @LogActivity(Activity.FAVORITO_OUTFIT)

    @PatchMapping("/{outfitId}/favorite")
    public ResponseEntity<Void> markFavorite(@PathVariable String outfitId) {
        accessGuard.requireOutfitOwner(outfitId);
        outfitService.markAsFavorite(outfitId);
        return ResponseEntity.noContent().build();
    }

    @LogActivity(Activity.ALTERNATIVA_OUTFIT_IA)

    @GetMapping("/{outfitId}/alternative")
    public ResponseEntity<OutfitGenerationResult> getAlternative(@PathVariable String outfitId) {
        accessGuard.requireOutfitOwner(outfitId);
        return ResponseEntity.ok(outfitService.getAlternative(outfitId));
    }

    /** CU-006 / R9: solo el dueño cambia la visibilidad. */
    @LogActivity(Activity.VISIBILIDAD_OUTFIT)
    @PatchMapping("/{outfitId}/visibility")
    public ResponseEntity<Void> setVisibility(@PathVariable String outfitId, @RequestParam Boolean visibility) {
        accessGuard.requireOutfitOwner(outfitId);
        outfitService.changeVisibility(outfitId, visibility);
        return ResponseEntity.noContent().build();
    }

    /** CU-008: marca o quita el "Me gusta" y devuelve el estado resultante. */
    @LogActivity(Activity.ME_GUSTA_OUTFIT)
    @PostMapping("/{outfitId}/like")
    public ResponseEntity<LikeResult> toggleLike(@RequestParam String userId, @PathVariable String outfitId) {
        accessGuard.requireSelf(userId);
        return ResponseEntity.ok(outfitService.likeOutfit(userId, outfitId));
    }

    /** CU-009: guarda en la colección del usuario una copia independiente de un outfit público. */
    @LogActivity(Activity.COPIA_OUTFIT)
    @PostMapping("/{outfitId}/copy")
    public ResponseEntity<Outfit> copy(@RequestParam String userId, @PathVariable String outfitId) {
        accessGuard.requireSelf(userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(outfitService.copyPublicOutfit(userId, outfitId));
    }

    /** Público (sin token). */
    @GetMapping("/public")
    public ResponseEntity<List<Outfit>> getPublicOutfits() {
        return ResponseEntity.ok(outfitService.getPublicOutfits());
    }

    /** CU-007: detalle de un outfit público con sus prendas. Público (sin token). */
    @GetMapping("/public/{outfitId}")
    public ResponseEntity<Outfit> getPublicOutfit(@PathVariable String outfitId) {
        return ResponseEntity.ok(outfitService.getPublicOutfit(outfitId));
    }
}
