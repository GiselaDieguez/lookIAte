package ar.edu.uai.lia.lookiate.service.impl;

import ar.edu.uai.lia.lookiateia.client.AIClient;
import ar.edu.uai.lia.lookiateia.client.AIServiceException;
import ar.edu.uai.lia.lookiateia.dto.GarmentCandidate;
import ar.edu.uai.lia.lookiateia.dto.OutfitGenerationRequest;
import ar.edu.uai.lia.lookiateia.dto.OutfitGenerationResponse;
import ar.edu.uai.lia.lookiateia.model.OutfitRecommendation;
import ar.edu.uai.lia.lookiate.dto.LikeResult;
import ar.edu.uai.lia.lookiate.dto.OutfitGenerationResult;
import ar.edu.uai.lia.lookiate.dto.SaveOutfitRequest;
import ar.edu.uai.lia.lookiate.model.Garment;
import ar.edu.uai.lia.lookiate.model.Like;
import ar.edu.uai.lia.lookiate.model.Outfit;
import ar.edu.uai.lia.lookiate.model.OutfitSlot;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.GarmentRepository;
import ar.edu.uai.lia.lookiate.repository.LikeRepository;
import ar.edu.uai.lia.lookiate.repository.OutfitRepository;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import ar.edu.uai.lia.lookiate.service.OutfitService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class OutfitServiceImpl implements OutfitService {

    static final String NO_GARMENTS_MESSAGE =
            "No tenés prendas registradas. Cargá algunas prendas para poder generar outfits.";
    static final String NEEDS_DETAILS_MESSAGE =
            "¿Podés dar más detalles? Por ejemplo la ocasión, el estilo o el clima.";
    static final String NOT_POSSIBLE_MESSAGE =
            "No fue posible armar un outfit coherente con las prendas de tu armario.";
    static final String OUTFIT_LIMIT_MESSAGE =
            "Alcanzaste el límite de %d outfits guardados del plan gratuito. "
                    + "Eliminá un outfit existente o pasate a Premium.";
    static final String GENERATION_LIMIT_MESSAGE =
            "Usaste las %d generaciones con IA de hoy del plan gratuito. "
                    + "Volvé a intentar mañana o pasate a Premium.";

    /** Los días se cuentan en hora de Argentina; los tests pueden reemplazar el reloj. */
    Clock clock = Clock.system(ZoneId.of("America/Argentina/Buenos_Aires"));

    private final OutfitRepository outfitRepository;
    private final LikeRepository likeRepository;
    private final GarmentRepository garmentRepository;
    private final UserRepository userRepository;
    private final AIClient aiClient;

    public OutfitServiceImpl(OutfitRepository outfitRepository,
                             LikeRepository likeRepository,
                             GarmentRepository garmentRepository,
                             UserRepository userRepository,
                             AIClient aiClient) {
        this.outfitRepository = outfitRepository;
        this.likeRepository = likeRepository;
        this.garmentRepository = garmentRepository;
        this.userRepository = userRepository;
        this.aiClient = aiClient;
    }

    @Override
    public OutfitGenerationResult generateOutfit(String userId, String context) {
        User user = getUserOrThrow(userId);
        return requestOutfit(user, context, List.of());
    }

    @Override
    public OutfitGenerationResult getAlternative(String userId, String context, List<String> currentGarmentIds) {
        User user = getUserOrThrow(userId);
        return requestOutfit(user, context, currentGarmentIds == null ? List.of() : currentGarmentIds);
    }

    @Override
    @Transactional
    public Outfit saveOutfit(SaveOutfitRequest request) {
        if (request == null || request.getUserId() == null || request.getUserId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El usuario es obligatorio");
        }
        User user = getUserOrThrow(request.getUserId());
        List<Garment> garments = resolveOwnGarments(user, request.getGarmentIds());
        checkComplete(garments);
        checkCanSaveOutfit(user);

        Outfit outfit = new Outfit();
        outfit.setOutfitId(UUID.randomUUID().toString());
        outfit.setUserId(user.getUserId());
        outfit.setCreatedAt(new Date());
        outfit.setLikesCount(0);
        outfit.setIsFavorite(false);
        outfit.setVisibility(Boolean.TRUE.equals(request.getVisibility()));
        outfit.setOccasion(request.getOccasion());
        outfit.setOutfitStyle(request.getOutfitStyle());
        outfit.setWeather(request.getWeather());
        outfit.setGarments(garments);
        outfit.saveOutfit();
        return outfitRepository.save(outfit);
    }

    /** RF iteración 2: un usuario FREE puede tener como máximo 12 outfits guardados. */
    void checkCanSaveOutfit(User user) {
        Integer max = user.plan().getMaxSavedOutfits();
        if (max != null && outfitRepository.countByUser(user.getUserId()) >= max) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, String.format(OUTFIT_LIMIT_MESSAGE, max));
        }
    }

    /** Outfit completo: (arriba + abajo, o vestido) + calzado. El abrigo es opcional. */
    static void checkComplete(List<Garment> garments) {
        List<String> missing = OutfitSlot.missingFor(garments);
        if (!missing.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Para que el outfit esté completo falta " + joinSpanish(missing)
                            + ". Elegí parte de arriba, parte de abajo y calzado, o vestido y calzado.");
        }
    }

    private static String joinSpanish(List<String> items) {
        if (items.size() == 1) return items.get(0);
        return String.join(", ", items.subList(0, items.size() - 1)) + " y " + items.get(items.size() - 1);
    }

    /** Las prendas deben existir y pertenecer al armario del usuario. */
    private List<Garment> resolveOwnGarments(User user, List<String> garmentIds) {
        if (garmentIds == null || garmentIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El outfit debe tener al menos una prenda");
        }
        List<Garment> garments = selectGarments(garmentIds, garmentRepository.findByUser(user.getUserId()));
        if (garments.size() != garmentIds.stream().distinct().count()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Todas las prendas del outfit deben pertenecer a tu armario");
        }
        return garments;
    }

    @Override
    @Transactional
    public void deleteOutfit(String outfitId) {
        getOutfitOrThrow(outfitId);
        for (Like like : likeRepository.findByOutfitId(outfitId)) {
            likeRepository.delete(like.getLikeId());
        }
        outfitRepository.delete(outfitId);
    }

    @Override
    public void markAsFavorite(String outfitId) {
        Outfit outfit = getOutfitOrThrow(outfitId);
        outfit.markAsFavorite();
        outfitRepository.save(outfit);
    }

    @Override
    public OutfitGenerationResult getAlternative(String outfitId) {
        Outfit current = getOutfitOrThrow(outfitId);
        User user = getUserOrThrow(current.getUserId());
        String context = Stream.of(current.getOccasion(), current.getOutfitStyle())
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.joining(" "));
        if (context.isBlank()) {
            context = "Otro outfit para la misma ocasión";
        }
        List<String> currentGarmentIds = current.getGarments() == null ? List.of()
                : current.getGarments().stream().map(Garment::getGarmentId).toList();
        return requestOutfit(user, context, currentGarmentIds);
    }

    @Override
    public List<Outfit> getUserOutfits(String userId) {
        return outfitRepository.findByUser(userId);
    }

    @Override
    public void changeVisibility(String outfitId, Boolean visibility) {
        Outfit outfit = getOutfitOrThrow(outfitId);
        outfit.setVisibility(visibility);
        outfitRepository.save(outfit);
    }

    @Override
    @Transactional
    public LikeResult likeOutfit(String userId, String outfitId) {
        Outfit outfit = getPublicOutfitOrThrow(outfitId);
        Like existing = likeRepository.findByUserIdAndOutfitId(userId, outfitId);
        boolean liked;
        if (existing != null) {
            // CU-008 curso alternativo 2.1: si ya había "Me gusta", se quita.
            likeRepository.delete(existing.getLikeId());
            outfit.decrementLikes();
            liked = false;
        } else {
            User user = getUserOrThrow(userId);
            Like like = new Like();
            like.setLikeId(UUID.randomUUID().toString());
            like.setCreatedAt(new Date());
            like.setUser(user);
            like.setOutfit(outfit);
            likeRepository.save(like);
            outfit.incrementLikes();
            liked = true;
        }
        outfitRepository.save(outfit);
        return new LikeResult(liked, outfit.getLikesCount());
    }

    @Override
    @Transactional
    public Outfit copyPublicOutfit(String userId, String outfitId) {
        Outfit original = getPublicOutfitOrThrow(outfitId);
        User user = getUserOrThrow(userId);
        if (userId.equals(original.getUserId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El outfit ya pertenece a tu colección");
        }
        checkCanSaveOutfit(user);
        Outfit copy = original.copyFor(userId, UUID.randomUUID().toString(), new Date());
        return outfitRepository.save(copy);
    }

    /** Un outfit privado se trata como inexistente para los demás usuarios (no se revela que existe). */
    private Outfit getPublicOutfitOrThrow(String outfitId) {
        Outfit outfit = getOutfitOrThrow(outfitId);
        if (!outfit.isPublic()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Outfit not found: " + outfitId);
        }
        return outfit;
    }

    @Override
    public List<Outfit> getPublicOutfits() {
        return outfitRepository.findByVisibility(true);
    }

    @Override
    public Outfit getPublicOutfit(String outfitId) {
        return getPublicOutfitOrThrow(outfitId);
    }

    /**
     * CU-002: arma el pedido con las prendas del usuario como candidatas, consulta a lookIAte-IA
     * y traduce la respuesta a un outfit propio o a un curso alternativo.
     */
    private OutfitGenerationResult requestOutfit(User user, String context, List<String> excludeGarmentIds) {
        List<Garment> userGarments = garmentRepository.findByUser(user.getUserId());
        if (userGarments.isEmpty()) {
            return OutfitGenerationResult.notPossible(NO_GARMENTS_MESSAGE);
        }

        LocalDate today = LocalDate.now(clock);
        checkCanGenerateOutfit(user, today);

        OutfitGenerationRequest request = new OutfitGenerationRequest(context, user.getUserId(), user.getUserLocation());
        request.setGarments(userGarments.stream().map(this::toCandidate).toList());
        request.setExcludeGarmentIds(excludeGarmentIds);

        OutfitGenerationResponse response = aiClient.generateOutfit(request);
        if (response == null) {
            throw new AIServiceException("La IA no devolvió una recomendación de outfit");
        }
        if (response.isNeedsDetails()) {
            return OutfitGenerationResult.needsDetails(NEEDS_DETAILS_MESSAGE);
        }

        OutfitRecommendation recommendation = response.getRecommendation();
        List<Garment> selected = recommendation == null ? List.of()
                : selectGarments(recommendation.getGarments(), userGarments);
        if (selected.isEmpty()) {
            String explanation = recommendation != null ? recommendation.getExplanation() : null;
            return OutfitGenerationResult.notPossible(
                    explanation != null && !explanation.isBlank() ? explanation : NOT_POSSIBLE_MESSAGE);
        }

        // Propuesta SIN persistir: se guarda recién cuando el usuario elige "Guardar" (saveOutfit),
        // así puede editarla, pedir otra alternativa o elegir la visibilidad.
        Outfit proposal = new Outfit();
        proposal.setUserId(user.getUserId());
        proposal.setLikesCount(0);
        proposal.setIsFavorite(false);
        proposal.setVisibility(false);
        proposal.setOccasion(response.getOccasion());
        proposal.setOutfitStyle(response.getStyle());
        proposal.setWeather(response.getWeather());
        proposal.setGarments(selected);

        // Solo cuenta para el límite diario una generación que produjo un outfit
        // (pedidos poco claros o sin outfit posible no consumen generaciones).
        user.registerAiGeneration(today);
        userRepository.save(user);
        return OutfitGenerationResult.generated(proposal, recommendation.getExplanation());
    }

    /** RF iteración 2: un usuario FREE puede generar hasta 5 outfits con IA por día. */
    void checkCanGenerateOutfit(User user, LocalDate today) {
        if (!user.canGenerateWithAi(today)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    String.format(GENERATION_LIMIT_MESSAGE, user.plan().getMaxDailyAiGenerations()));
        }
    }

    /** Devuelve las prendas del usuario cuyos ids se pidieron (sin duplicados); ignora ids ajenos. */
    private List<Garment> selectGarments(List<String> garmentIds, List<Garment> userGarments) {
        if (garmentIds == null) {
            return List.of();
        }
        Map<String, Garment> byId = new LinkedHashMap<>();
        userGarments.forEach(garment -> byId.put(garment.getGarmentId(), garment));
        return garmentIds.stream()
                .distinct()
                .map(byId::get)
                .filter(Objects::nonNull)
                .toList();
    }

    /** Describe la prenda a partir de sus tags, p. ej. "tipo: remera, color: blanco". */
    private GarmentCandidate toCandidate(Garment garment) {
        String description = garment.getTags() == null || garment.getTags().isEmpty()
                ? "sin etiquetas"
                : garment.getTags().stream()
                        .map(tag -> tag.getTagType() + ": " + tag.getTagValue())
                        .collect(Collectors.joining(", "));
        return new GarmentCandidate(garment.getGarmentId(), description);
    }

    private User getUserOrThrow(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + userId));
    }

    private Outfit getOutfitOrThrow(String outfitId) {
        return outfitRepository.findById(outfitId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Outfit not found: " + outfitId));
    }
}
