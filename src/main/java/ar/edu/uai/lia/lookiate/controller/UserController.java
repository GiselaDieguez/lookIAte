package ar.edu.uai.lia.lookiate.controller;

import ar.edu.uai.lia.lookiate.audit.Activity;
import ar.edu.uai.lia.lookiate.audit.LogActivity;
import ar.edu.uai.lia.lookiate.dto.UpdateProfileRequest;
import ar.edu.uai.lia.lookiate.model.SubscriptionType;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import ar.edu.uai.lia.lookiate.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Perfil del usuario. El alta de cuentas se movió a POST /auth/register (Fase 6).
 * Cada usuario solo puede ver y modificar su propio perfil.
 */
@RestController
@RequestMapping(value = "/user")
public class UserController {

    private final UserService userService;
    private final AccessGuard accessGuard;

    /**
     * Pasarse a Premium sin pagar. Solo se habilita en el perfil "local" (demo);
     * en producción queda apagado hasta integrar los pagos (CU-005).
     */
    private final boolean premiumSelfService;

    public UserController(UserService userService, AccessGuard accessGuard,
                          @Value("${app.subscription.self-service:false}") boolean premiumSelfService) {
        this.userService = userService;
        this.accessGuard = accessGuard;
        this.premiumSelfService = premiumSelfService;
    }

    @LogActivity(Activity.MODIFICACION_PERFIL)

    @PatchMapping("/{userId}/profile")
    public ResponseEntity<Void> updateProfile(@PathVariable String userId,
                                              @Valid @RequestBody UpdateProfileRequest request) {
        accessGuard.requireSelf(userId);
        userService.updateProfile(userId, request.userName(), request.userLocation());
        return ResponseEntity.noContent().build();
    }

    @LogActivity(Activity.BAJA_CUENTA)

    @PatchMapping("/{userId}/deactivate")
    public ResponseEntity<Void> deactivate(@PathVariable String userId) {
        accessGuard.requireSelf(userId);
        userService.deactivateUser(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{userId}")
    public ResponseEntity<User> getDetails(@PathVariable String userId) {
        accessGuard.requireSelf(userId);
        return ResponseEntity.ok(userService.getUserDetails(userId));
    }

    /** Volver a FREE siempre se puede; pasar a PREMIUM solo con self-service (demo local). */
    @LogActivity(Activity.CAMBIO_PLAN)
    @PatchMapping("/{userId}/subscription")
    public ResponseEntity<Void> updateSubscription(@PathVariable String userId, @RequestParam String newType) {
        accessGuard.requireSelf(userId);
        if (!premiumSelfService && !SubscriptionType.FREE.name().equalsIgnoreCase(newType.trim())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "La suscripción Premium todavía no está disponible: falta integrar los pagos.");
        }
        userService.updateSubscription(userId, newType);
        return ResponseEntity.noContent().build();
    }
}
