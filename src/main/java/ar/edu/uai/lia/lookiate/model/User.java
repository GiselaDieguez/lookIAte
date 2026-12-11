package ar.edu.uai.lia.lookiate.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Entity
@Table(name = "users")
@Getter @Setter
@ToString
public class User {
    @Id
    private String userId;

    /** Email de login (Fase 6). Se guarda en minúsculas. */
    @Column(unique = true)
    private String email;

    /** Contraseña hasheada con BCrypt. Nunca se expone en JSON ni en logs. */
    @JsonIgnore
    @ToString.Exclude
    private String passwordHash;

    /** Fecha del último cambio de contraseña. */
    @JsonIgnore
    private Instant passwordChangedAt;

    /**
     * Versión de las credenciales: va dentro del JWT y sube con cada cambio de contraseña,
     * así los tokens emitidos antes dejan de valer (se cierran las otras sesiones).
     */
    @JsonIgnore
    private Integer credentialsVersion;

    /** true después de un blanqueo: hasta cambiarla, el usuario solo puede cambiar su contraseña. */
    private Boolean mustChangePassword;

    private String userName;
    private String userLocation;
    private String subscriptionType;
    private Date createdAt;
    private Boolean isActive;

    /** Generaciones con IA hechas en el día aiGenerationsDate (se reinicia al cambiar de día). */
    private Integer aiGenerationsCount;
    private LocalDate aiGenerationsDate;

    /**
     * Perfiles de seguridad asignados (Composite): grupos y/o permisos sueltos.
     * No se expone tal cual en JSON: la app recibe "permissions" y "profileNames".
     */
    @JsonIgnore
    @ToString.Exclude
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_profiles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "component_id"))
    private Set<PermissionComponent> profiles = new HashSet<>();

    /** Códigos de todos los permisos del usuario, recorriendo sus grupos recursivamente. */
    public Set<String> getPermissions() {
        Set<String> codes = new TreeSet<>();
        if (profiles != null) {
            profiles.forEach(p -> codes.addAll(p.permissionCodes()));
        }
        return codes;
    }

    public List<String> getProfileNames() {
        return profiles == null ? List.of()
                : profiles.stream().map(PermissionComponent::getName).sorted().toList();
    }

    public boolean hasPermission(String code) {
        return getPermissions().contains(code);
    }

    public void updateProfile(String userName, String userLocation) {
        this.userName = userName.trim();
        this.userLocation = userLocation == null || userLocation.isBlank() ? null : userLocation.trim();
    }

    /**
     * Guarda la nueva contraseña (ya hasheada).
     *
     * @param temporary true si la generó un administrador y el usuario debe cambiarla al entrar.
     */
    public void changePassword(String newHash, boolean temporary, Instant when) {
        this.passwordHash = newHash;
        this.passwordChangedAt = when;
        this.mustChangePassword = temporary;
        this.credentialsVersion = credentialsVersion() + 1;
    }

    public int credentialsVersion() {
        return credentialsVersion == null ? 0 : credentialsVersion;
    }

    public boolean requiresPasswordChange() {
        return Boolean.TRUE.equals(mustChangePassword);
    }

    public void deactivate() {
        this.isActive = false;
    }

    public boolean isActive() {
        return Boolean.TRUE.equals(isActive);
    }

    public void changeSubscription(String newType) {
        this.subscriptionType = SubscriptionType.from(newType).name();
    }

    /** Plan vigente; si el valor guardado no es válido se considera FREE. */
    public SubscriptionType plan() {
        try {
            return SubscriptionType.from(subscriptionType);
        } catch (IllegalArgumentException e) {
            return SubscriptionType.FREE;
        }
    }

    /** Cantidad de generaciones con IA usadas en el día indicado. */
    public int aiGenerationsUsedOn(LocalDate day) {
        return day.equals(aiGenerationsDate) && aiGenerationsCount != null ? aiGenerationsCount : 0;
    }

    /** true si el plan del usuario todavía le permite generar con IA en el día indicado. */
    public boolean canGenerateWithAi(LocalDate day) {
        Integer max = plan().getMaxDailyAiGenerations();
        return max == null || aiGenerationsUsedOn(day) < max;
    }

    public void registerAiGeneration(LocalDate day) {
        this.aiGenerationsCount = aiGenerationsUsedOn(day) + 1;
        this.aiGenerationsDate = day;
    }

}
