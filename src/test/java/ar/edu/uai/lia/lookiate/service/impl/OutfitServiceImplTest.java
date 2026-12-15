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
import ar.edu.uai.lia.lookiate.model.Tag;
import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.GarmentRepository;
import ar.edu.uai.lia.lookiate.repository.LikeRepository;
import ar.edu.uai.lia.lookiate.repository.OutfitRepository;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutfitServiceImplTest {

    @Mock
    private OutfitRepository outfitRepository;
    @Mock
    private LikeRepository likeRepository;
    @Mock
    private GarmentRepository garmentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AIClient aiClient;

    @InjectMocks
    private OutfitServiceImpl outfitService;

    @Test
    void generateOutfitSendsUserGarmentsAndLocationAndReturnsUnsavedProposal() {
        Garment remera = garment("g1", "tipo", "remera");
        Garment jean = garment("g2", "tipo", "jean");
        givenUser("u1", "Rosario");
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(remera, jean));
        when(aiClient.generateOutfit(any(OutfitGenerationRequest.class)))
                .thenReturn(response("cena", "casual", "despejado 22.0°C", "Look relajado", "g2", "g1"));

        OutfitGenerationResult result = outfitService.generateOutfit("u1", "outfit casual para una cena");

        ArgumentCaptor<OutfitGenerationRequest> captor = ArgumentCaptor.forClass(OutfitGenerationRequest.class);
        verify(aiClient).generateOutfit(captor.capture());
        OutfitGenerationRequest request = captor.getValue();
        assertThat(request.getContext()).isEqualTo("outfit casual para una cena");
        assertThat(request.getLocation()).isEqualTo("Rosario");
        assertThat(request.getGarments()).extracting(GarmentCandidate::getId).containsExactly("g1", "g2");
        assertThat(request.getGarments().get(0).getDescription()).isEqualTo("tipo: remera");

        Outfit outfit = result.getOutfit();
        assertThat(result.isNeedsDetails()).isFalse();
        assertThat(result.getMessage()).isEqualTo("Look relajado");
        assertThat(outfit.getUserId()).isEqualTo("u1");
        assertThat(outfit.getOutfitId()).isNull();
        verify(outfitRepository, never()).save(any(Outfit.class));
        assertThat(outfit.getLikesCount()).isZero();
        assertThat(outfit.getVisibility()).isFalse();
        assertThat(outfit.getOccasion()).isEqualTo("cena");
        assertThat(outfit.getOutfitStyle()).isEqualTo("casual");
        assertThat(outfit.getWeather()).isEqualTo("despejado 22.0°C");
        assertThat(outfit.getGarments()).containsExactly(jean, remera);
    }

    @Test
    void generateOutfitIgnoresGarmentsThatAreNotFromTheUser() {
        Garment remera = garment("g1", "tipo", "remera");
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(remera));
        when(aiClient.generateOutfit(any(OutfitGenerationRequest.class)))
                .thenReturn(response(null, null, null, "ok", "g1", "ajena", "g1"));

        OutfitGenerationResult result = outfitService.generateOutfit("u1", "algo casual");

        assertThat(result.getOutfit().getGarments()).containsExactly(remera);
    }

    @Test
    void generateOutfitReturnsMessageWhenUserHasNoGarments() {
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of());

        OutfitGenerationResult result = outfitService.generateOutfit("u1", "cena");

        assertThat(result.getOutfit()).isNull();
        assertThat(result.isNeedsDetails()).isFalse();
        assertThat(result.getMessage()).isEqualTo(OutfitServiceImpl.NO_GARMENTS_MESSAGE);
        verify(aiClient, never()).generateOutfit(any(OutfitGenerationRequest.class));
    }

    @Test
    void generateOutfitAsksForDetailsWhenAiNeedsThem() {
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(garment("g1", "tipo", "remera")));
        OutfitGenerationResponse needsDetails = new OutfitGenerationResponse();
        needsDetails.setNeedsDetails(true);
        when(aiClient.generateOutfit(any(OutfitGenerationRequest.class))).thenReturn(needsDetails);

        OutfitGenerationResult result = outfitService.generateOutfit("u1", " ");

        assertThat(result.isNeedsDetails()).isTrue();
        assertThat(result.getMessage()).isEqualTo(OutfitServiceImpl.NEEDS_DETAILS_MESSAGE);
        verify(outfitRepository, never()).save(any(Outfit.class));
    }

    @Test
    void generateOutfitReturnsAiExplanationWhenNoCoherentOutfit() {
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(garment("g1", "tipo", "remera")));
        when(aiClient.generateOutfit(any(OutfitGenerationRequest.class)))
                .thenReturn(response(null, null, null, "Te falta una prenda de abajo"));

        OutfitGenerationResult result = outfitService.generateOutfit("u1", "cena formal");

        assertThat(result.getOutfit()).isNull();
        assertThat(result.getMessage()).isEqualTo("Te falta una prenda de abajo");
        verify(outfitRepository, never()).save(any(Outfit.class));
    }

    @Test
    void generateOutfitThrowsWhenUserNotFound() {
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> outfitService.generateOutfit("missing", "ofi"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void generateOutfitThrowsTypedExceptionWhenAiReturnsNull() {
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(garment("g1", "tipo", "remera")));
        when(aiClient.generateOutfit(any(OutfitGenerationRequest.class))).thenReturn(null);

        assertThatThrownBy(() -> outfitService.generateOutfit("u1", "ofi"))
                .isInstanceOf(AIServiceException.class)
                .hasMessageContaining("recomendación");
    }

    @Test
    void getAlternativeOfProposalUsesContextAndExcludesCurrentGarments() {
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(garment("g1", "tipo", "remera")));
        when(aiClient.generateOutfit(any(OutfitGenerationRequest.class)))
                .thenReturn(response(null, null, null, "otra", "g1"));

        outfitService.getAlternative("u1", "cena casual", List.of("g1"));

        ArgumentCaptor<OutfitGenerationRequest> captor = ArgumentCaptor.forClass(OutfitGenerationRequest.class);
        verify(aiClient).generateOutfit(captor.capture());
        assertThat(captor.getValue().getContext()).isEqualTo("cena casual");
        assertThat(captor.getValue().getExcludeGarmentIds()).containsExactly("g1");
    }

    @Test
    void saveOutfitPersistsEditedProposalWithVisibility() {
        Garment remera = garment("g1", "tipo", "remera");
        Garment jean = garment("g2", "tipo", "jean");
        Garment zapatillas = garment("g3", "tipo de prenda", "zapatillas");
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(remera, jean, zapatillas));
        when(outfitRepository.countByUser("u1")).thenReturn(3L);
        when(outfitRepository.save(any(Outfit.class))).thenAnswer(inv -> inv.getArgument(0));

        Outfit saved = outfitService.saveOutfit(saveRequest("u1", true, "g2", "g1", "g3"));

        assertThat(saved.getOutfitId()).isNotBlank();
        assertThat(saved.getUserId()).isEqualTo("u1");
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getVisibility()).isTrue();
        assertThat(saved.getLikesCount()).isZero();
        assertThat(saved.getOccasion()).isEqualTo("cena");
        assertThat(saved.getGarments()).containsExactly(jean, remera, zapatillas);
    }

    @Test
    void saveOutfitIsPrivateByDefault() {
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(completeDress());
        when(outfitRepository.save(any(Outfit.class))).thenAnswer(inv -> inv.getArgument(0));

        Outfit saved = outfitService.saveOutfit(saveRequest("u1", null, "g1", "g2"));

        assertThat(saved.getVisibility()).isFalse();
    }

    @Test
    void saveOutfitRejectsFreeUserWithTwelveOutfits() {
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(completeDress());
        when(outfitRepository.countByUser("u1")).thenReturn(12L);

        assertThatThrownBy(() -> outfitService.saveOutfit(saveRequest("u1", false, "g1", "g2")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("12")
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.FORBIDDEN));
        verify(outfitRepository, never()).save(any(Outfit.class));
    }

    @Test
    void saveOutfitAllowsPremiumUserWithoutLimit() {
        User premium = givenUser("u1", null);
        premium.setSubscriptionType("PREMIUM");
        when(garmentRepository.findByUser("u1")).thenReturn(completeDress());
        when(outfitRepository.save(any(Outfit.class))).thenAnswer(inv -> inv.getArgument(0));

        Outfit saved = outfitService.saveOutfit(saveRequest("u1", false, "g1", "g2"));

        assertThat(saved).isNotNull();
        verify(outfitRepository, never()).countByUser(anyString());
    }

    @Test
    void saveOutfitRejectsGarmentsFromAnotherUser() {
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(garment("g1", "tipo", "remera")));

        assertThatThrownBy(() -> outfitService.saveOutfit(saveRequest("u1", false, "g1", "ajena")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("armario");
        verify(outfitRepository, never()).save(any(Outfit.class));
    }

    @Test
    void saveOutfitRejectsOutfitWithoutGarments() {
        givenUser("u1", null);

        assertThatThrownBy(() -> outfitService.saveOutfit(saveRequest("u1", false)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("al menos una prenda");
    }

    @Test
    void deleteOutfitRemovesIt() {
        Outfit outfit = new Outfit();
        outfit.setOutfitId("o1");
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(outfit));

        outfitService.deleteOutfit("o1");

        verify(outfitRepository).delete("o1");
    }

    @Test
    void markAsFavoriteSetsFlagAndSaves() {
        Outfit outfit = new Outfit();
        outfit.setOutfitId("o1");
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(outfit));
        when(outfitRepository.save(any(Outfit.class))).thenAnswer(inv -> inv.getArgument(0));

        outfitService.markAsFavorite("o1");

        assertThat(outfit.getIsFavorite()).isTrue();
        verify(outfitRepository).save(outfit);
    }

    @Test
    void getAlternativeOfSavedOutfitExcludesCurrentCombination() {
        Garment remera = garment("g1", "tipo", "remera");
        Garment camisa = garment("g2", "tipo", "camisa");
        Garment jean = garment("g3", "tipo", "jean");
        Outfit current = new Outfit();
        current.setOutfitId("o1");
        current.setUserId("u1");
        current.setOccasion("trabajo");
        current.setOutfitStyle("casual");
        current.setGarments(List.of(remera, jean));
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(current));
        givenUser("u1", "Rosario");
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(remera, camisa, jean));
        when(aiClient.generateOutfit(any(OutfitGenerationRequest.class)))
                .thenReturn(response("trabajo", "casual", null, "Variante con camisa", "g2", "g3"));

        OutfitGenerationResult result = outfitService.getAlternative("o1");

        ArgumentCaptor<OutfitGenerationRequest> captor = ArgumentCaptor.forClass(OutfitGenerationRequest.class);
        verify(aiClient).generateOutfit(captor.capture());
        assertThat(captor.getValue().getContext()).isEqualTo("trabajo casual");
        assertThat(captor.getValue().getExcludeGarmentIds()).containsExactly("g1", "g3");
        assertThat(result.getOutfit().getOutfitId()).isNull();
        assertThat(result.getOutfit().getUserId()).isEqualTo("u1");
        assertThat(result.getOutfit().getGarments()).containsExactly(camisa, jean);
    }

    @Test
    void getUserOutfitsDelegatesToRepository() {
        List<Outfit> outfits = List.of(new Outfit(), new Outfit());
        when(outfitRepository.findByUser("u1")).thenReturn(outfits);

        assertThat(outfitService.getUserOutfits("u1")).isEqualTo(outfits);
    }

    @Test
    void changeVisibilityUpdatesOutfit() {
        Outfit outfit = new Outfit();
        outfit.setOutfitId("o1");
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(outfit));
        when(outfitRepository.save(any(Outfit.class))).thenAnswer(inv -> inv.getArgument(0));

        outfitService.changeVisibility("o1", true);

        assertThat(outfit.getVisibility()).isTrue();
        verify(outfitRepository).save(outfit);
    }

    @Test
    void likeOutfitCreatesLikeAndIncrementsLikes() {
        Outfit outfit = publicOutfit("o1", "owner");
        User user = new User();
        user.setUserId("u1");
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(outfit));
        when(likeRepository.findByUserIdAndOutfitId("u1", "o1")).thenReturn(null);
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(likeRepository.save(any(Like.class))).thenAnswer(inv -> inv.getArgument(0));
        when(outfitRepository.save(any(Outfit.class))).thenAnswer(inv -> inv.getArgument(0));

        LikeResult result = outfitService.likeOutfit("u1", "o1");

        assertThat(result).isEqualTo(new LikeResult(true, 1));
        assertThat(outfit.getLikesCount()).isEqualTo(1);
        verify(likeRepository).save(argThat(like ->
                "u1".equals(like.getUser().getUserId())
                        && "o1".equals(like.getOutfit().getOutfitId())
                        && like.getCreatedAt() != null
                        && like.getLikeId() != null));
        verify(outfitRepository).save(outfit);
    }

    @Test
    void likeOutfitRemovesLikeWhenAlreadyLiked() {
        Outfit outfit = publicOutfit("o1", "owner");
        outfit.setLikesCount(3);
        Like existing = new Like();
        existing.setLikeId("l1");
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(outfit));
        when(likeRepository.findByUserIdAndOutfitId("u1", "o1")).thenReturn(existing);

        LikeResult result = outfitService.likeOutfit("u1", "o1");

        assertThat(result).isEqualTo(new LikeResult(false, 2));
        verify(likeRepository).delete("l1");
        verify(likeRepository, never()).save(any(Like.class));
        verify(outfitRepository).save(outfit);
    }

    @Test
    void likeOutfitNeverLeavesNegativeCount() {
        Outfit outfit = publicOutfit("o1", "owner");
        outfit.setLikesCount(null);
        Like existing = new Like();
        existing.setLikeId("l1");
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(outfit));
        when(likeRepository.findByUserIdAndOutfitId("u1", "o1")).thenReturn(existing);

        assertThat(outfitService.likeOutfit("u1", "o1").likesCount()).isZero();
    }

    @Test
    void likeOutfitTreatsPrivateOutfitAsNotFound() {
        Outfit outfit = publicOutfit("o1", "owner");
        outfit.setVisibility(false);
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(outfit));

        assertThatThrownBy(() -> outfitService.likeOutfit("u1", "o1"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
        verify(likeRepository, never()).save(any(Like.class));
    }

    @Test
    void copyPublicOutfitCreatesIndependentPrivateCopy() {
        Garment remera = garment("g1", "tipo", "remera");
        Outfit original = publicOutfit("o1", "owner");
        original.setOccasion("cena");
        original.setOutfitStyle("casual");
        original.setLikesCount(7);
        original.setIsFavorite(true);
        original.setGarments(new java.util.ArrayList<>(List.of(remera)));
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(original));
        givenUser("u1", null);
        when(outfitRepository.countByUser("u1")).thenReturn(2L);
        when(outfitRepository.save(any(Outfit.class))).thenAnswer(inv -> inv.getArgument(0));

        Outfit copy = outfitService.copyPublicOutfit("u1", "o1");

        assertThat(copy.getOutfitId()).isNotBlank().isNotEqualTo("o1");
        assertThat(copy.getUserId()).isEqualTo("u1");
        assertThat(copy.getVisibility()).isFalse();
        assertThat(copy.getLikesCount()).isZero();
        assertThat(copy.getIsFavorite()).isFalse();
        assertThat(copy.getOccasion()).isEqualTo("cena");
        assertThat(copy.getOutfitStyle()).isEqualTo("casual");
        assertThat(copy.getGarments()).containsExactly(remera);

        copy.getGarments().clear();
        assertThat(original.getGarments()).containsExactly(remera);
        assertThat(original.getLikesCount()).isEqualTo(7);
        assertThat(original.getUserId()).isEqualTo("owner");
    }

    @Test
    void copyPublicOutfitRejectsFreeUserAtLimit() {
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(publicOutfit("o1", "owner")));
        givenUser("u1", null);
        when(outfitRepository.countByUser("u1")).thenReturn(12L);

        assertThatThrownBy(() -> outfitService.copyPublicOutfit("u1", "o1"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("12")
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.FORBIDDEN));
        verify(outfitRepository, never()).save(any(Outfit.class));
    }

    @Test
    void copyPublicOutfitRejectsOwnOutfit() {
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(publicOutfit("o1", "u1")));
        givenUser("u1", null);

        assertThatThrownBy(() -> outfitService.copyPublicOutfit("u1", "o1"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("ya pertenece");
    }

    @Test
    void copyPublicOutfitRejectsPrivateOutfit() {
        Outfit privateOutfit = publicOutfit("o1", "owner");
        privateOutfit.setVisibility(false);
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(privateOutfit));

        assertThatThrownBy(() -> outfitService.copyPublicOutfit("u1", "o1"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void getPublicOutfitReturnsOnlyPublicOnes() {
        Outfit outfit = publicOutfit("o1", "owner");
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(outfit));

        assertThat(outfitService.getPublicOutfit("o1")).isSameAs(outfit);
    }

    @Test
    void likeOutfitThrowsWhenUserNotFound() {
        Outfit outfit = publicOutfit("o1", "owner");
        when(outfitRepository.findById("o1")).thenReturn(Optional.of(outfit));
        when(likeRepository.findByUserIdAndOutfitId("missing", "o1")).thenReturn(null);
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> outfitService.likeOutfit("missing", "o1"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void getPublicOutfitsReturnsVisibleOnes() {
        List<Outfit> publics = List.of(new Outfit());
        when(outfitRepository.findByVisibility(true)).thenReturn(publics);

        assertThat(outfitService.getPublicOutfits()).isEqualTo(publics);
    }

    @Test
    void generateOutfitCountsSuccessfulGenerationForToday() {
        outfitService.clock = fixedClock(TODAY);
        User user = givenUser("u1", null);
        givenWardrobeAndAiProposal();

        outfitService.generateOutfit("u1", "cena");

        assertThat(user.aiGenerationsUsedOn(TODAY)).isEqualTo(1);
        verify(userRepository).save(user);
    }

    @Test
    void generateOutfitRejectsFreeUserAfterFiveGenerationsToday() {
        outfitService.clock = fixedClock(TODAY);
        User user = givenUser("u1", null);
        user.setAiGenerationsCount(5);
        user.setAiGenerationsDate(TODAY);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(garment("g1", "tipo", "remera")));

        assertThatThrownBy(() -> outfitService.generateOutfit("u1", "cena"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("5 generaciones")
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        verify(aiClient, never()).generateOutfit(any(OutfitGenerationRequest.class));
    }

    @Test
    void generateOutfitResetsCounterOnNewDay() {
        outfitService.clock = fixedClock(TODAY);
        User user = givenUser("u1", null);
        user.setAiGenerationsCount(5);
        user.setAiGenerationsDate(TODAY.minusDays(1));
        givenWardrobeAndAiProposal();

        OutfitGenerationResult result = outfitService.generateOutfit("u1", "cena");

        assertThat(result.getOutfit()).isNotNull();
        assertThat(user.getAiGenerationsCount()).isEqualTo(1);
        assertThat(user.getAiGenerationsDate()).isEqualTo(TODAY);
    }

    @Test
    void generateOutfitHasNoDailyLimitForPremium() {
        outfitService.clock = fixedClock(TODAY);
        User user = givenUser("u1", null);
        user.setSubscriptionType("PREMIUM");
        user.setAiGenerationsCount(50);
        user.setAiGenerationsDate(TODAY);
        givenWardrobeAndAiProposal();

        OutfitGenerationResult result = outfitService.generateOutfit("u1", "cena");

        assertThat(result.getOutfit()).isNotNull();
        assertThat(user.getAiGenerationsCount()).isEqualTo(51);
    }

    @Test
    void generateOutfitDoesNotCountWhenAiNeedsDetails() {
        outfitService.clock = fixedClock(TODAY);
        User user = givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(garment("g1", "tipo", "remera")));
        OutfitGenerationResponse needsDetails = new OutfitGenerationResponse();
        needsDetails.setNeedsDetails(true);
        when(aiClient.generateOutfit(any(OutfitGenerationRequest.class))).thenReturn(needsDetails);

        outfitService.generateOutfit("u1", "algo");

        assertThat(user.aiGenerationsUsedOn(TODAY)).isZero();
        verify(userRepository, never()).save(any(User.class));
    }

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 25);

    private Clock fixedClock(LocalDate day) {
        ZoneId zone = ZoneId.of("America/Argentina/Buenos_Aires");
        return Clock.fixed(day.atTime(12, 0).atZone(zone).toInstant(), zone);
    }

    private void givenWardrobeAndAiProposal() {
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(garment("g1", "tipo", "remera")));
        when(aiClient.generateOutfit(any(OutfitGenerationRequest.class)))
                .thenReturn(response(null, null, null, "ok", "g1"));
    }

    private Outfit publicOutfit(String outfitId, String ownerId) {
        Outfit outfit = new Outfit();
        outfit.setOutfitId(outfitId);
        outfit.setUserId(ownerId);
        outfit.setVisibility(true);
        outfit.setLikesCount(0);
        return outfit;
    }

    private User givenUser(String userId, String location) {
        User user = new User();
        user.setUserId(userId);
        user.setUserLocation(location);
        user.setSubscriptionType("free");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        return user;
    }

    private SaveOutfitRequest saveRequest(String userId, Boolean visibility, String... garmentIds) {
        SaveOutfitRequest request = new SaveOutfitRequest();
        request.setUserId(userId);
        request.setVisibility(visibility);
        request.setOccasion("cena");
        request.setGarmentIds(List.of(garmentIds));
        return request;
    }

    /** Vestido + calzado: el outfit completo más chico. */
    private List<Garment> completeDress() {
        return List.of(garment("g1", "tipo", "vestido"), garment("g2", "tipo", "zapatillas"));
    }

    @Test
    void saveOutfitRejectsIncompleteOutfitSayingWhatIsMissing() {
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(
                garment("g1", "tipo", "remera"), garment("g2", "tipo", "zapatillas")));

        assertThatThrownBy(() -> outfitService.saveOutfit(saveRequest("u1", false, "g1", "g2")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("falta una parte de abajo.")
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
        verify(outfitRepository, never()).save(any(Outfit.class));
    }

    @Test
    void saveOutfitWithoutShoesIsIncomplete() {
        givenUser("u1", null);
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(
                garment("g1", "tipo", "vestido"), garment("g2", "tipo", "abrigo")));

        assertThatThrownBy(() -> outfitService.saveOutfit(saveRequest("u1", false, "g1", "g2")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("falta calzado.");
    }

    private Garment garment(String id, String tagType, String tagValue) {
        Tag tag = new Tag();
        tag.setTagType(tagType);
        tag.setTagValue(tagValue);
        Garment garment = new Garment();
        garment.setGarmentId(id);
        garment.setTags(List.of(tag));
        return garment;
    }

    private OutfitGenerationResponse response(String occasion, String style, String weather,
                                              String explanation, String... garmentIds) {
        OutfitRecommendation recommendation = new OutfitRecommendation();
        recommendation.setGarments(List.of(garmentIds));
        recommendation.setExplanation(explanation);
        OutfitGenerationResponse response = new OutfitGenerationResponse();
        response.setOccasion(occasion);
        response.setStyle(style);
        response.setWeather(weather);
        response.setRecommendation(recommendation);
        return response;
    }
}
