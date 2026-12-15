package ar.edu.uai.lia.lookiate.security;

import ar.edu.uai.lia.lookiate.model.Garment;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.model.Wardrobe;
import ar.edu.uai.lia.lookiate.repository.GarmentRepository;
import ar.edu.uai.lia.lookiate.repository.OutfitRepository;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.repository.WardrobeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;

/**
 * Autorización por recurso (Fase 6.2 / 6.3, requisito R9): el usuario siempre sale
 * del JWT y solo puede ver o modificar lo propio.
 * <ul>
 *   <li>401: no hay usuario autenticado.</li>
 *   <li>403: el recurso es de otro usuario.</li>
 *   <li>404: el recurso no existe.</li>
 * </ul>
 */
@Component
public class AccessGuard {

    static final String DEFAULT_WARDROBE_NAME = "Mi armario";

    private final UserRepository userRepository;
    private final GarmentRepository garmentRepository;
    private final OutfitRepository outfitRepository;
    private final WardrobeRepository wardrobeRepository;

    public AccessGuard(UserRepository userRepository, GarmentRepository garmentRepository,
                       OutfitRepository outfitRepository, WardrobeRepository wardrobeRepository) {
        this.userRepository = userRepository;
        this.garmentRepository = garmentRepository;
        this.outfitRepository = outfitRepository;
        this.wardrobeRepository = wardrobeRepository;
    }

    /** userId del token de la request actual. */
    public String currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
            return user.userId();
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Necesitás iniciar sesión");
    }

    public User currentUser() {
        return userRepository.findById(currentUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario inexistente"));
    }

    /** Para endpoints que reciben el userId en la URL o como parámetro. */
    public void requireSelf(String userId) {
        if (!currentUserId().equals(userId)) {
            throw forbidden();
        }
    }

    public void requireGarmentOwner(String garmentId) {
        Garment garment = garmentRepository.findById(garmentId)
                .orElseThrow(() -> notFound("Prenda", garmentId));
        Wardrobe wardrobe = garment.getWardrobe();
        requireOwner(wardrobe == null ? null : ownerOf(wardrobe));
    }

    public void requireOutfitOwner(String outfitId) {
        String owner = outfitRepository.findById(outfitId)
                .orElseThrow(() -> notFound("Outfit", outfitId))
                .getUserId();
        requireOwner(owner);
    }

    public void requireWardrobeOwner(String wardrobeId) {
        Wardrobe wardrobe = wardrobeRepository.findById(wardrobeId)
                .orElseThrow(() -> notFound("Armario", wardrobeId));
        requireOwner(ownerOf(wardrobe));
    }

    /**
     * Armario donde se guardan las prendas nuevas del usuario logueado.
     * Si todavía no tiene (usuarios anteriores a la Fase 6), se crea "Mi armario".
     */
    public Wardrobe defaultWardrobe() {
        User user = currentUser();
        return wardrobeRepository.findByUser(user.getUserId()).stream()
                .findFirst()
                .orElseGet(() -> wardrobeRepository.save(newWardrobe(user)));
    }

    public static Wardrobe newWardrobe(User user) {
        Wardrobe wardrobe = new Wardrobe();
        wardrobe.setWardrobeId(UUID.randomUUID().toString());
        wardrobe.setName(DEFAULT_WARDROBE_NAME);
        wardrobe.setUser(user);
        wardrobe.setGarments(new ArrayList<>());
        return wardrobe;
    }

    private void requireOwner(String ownerId) {
        if (!Objects.equals(currentUserId(), ownerId)) {
            throw forbidden();
        }
    }

    private static String ownerOf(Wardrobe wardrobe) {
        return wardrobe.getUser() == null ? null : wardrobe.getUser().getUserId();
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "No tenés permiso para este recurso");
    }

    private static ResponseStatusException notFound(String what, String id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " no encontrado: " + id);
    }
}
