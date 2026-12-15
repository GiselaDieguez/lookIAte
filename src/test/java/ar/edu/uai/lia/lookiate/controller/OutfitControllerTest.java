package ar.edu.uai.lia.lookiate.controller;

import ar.edu.uai.lia.lookiate.dto.OutfitAlternativeRequest;
import ar.edu.uai.lia.lookiate.dto.LikeResult;
import ar.edu.uai.lia.lookiate.dto.OutfitGenerationResult;
import ar.edu.uai.lia.lookiate.dto.SaveOutfitRequest;
import ar.edu.uai.lia.lookiate.model.Outfit;
import ar.edu.uai.lia.lookiate.service.OutfitService;
import ar.edu.uai.lia.lookiate.security.AccessGuard;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutfitControllerTest {

    @Mock
    private OutfitService outfitService;

    @Mock
    private AccessGuard accessGuard;

    @InjectMocks
    private OutfitController outfitController;

    @Test
    void generateReturnsGeneratedOutfit() {
        Outfit outfit = new Outfit();
        outfit.setOutfitId("o1");
        OutfitGenerationResult result = OutfitGenerationResult.generated(outfit, "ok");
        when(outfitService.generateOutfit("u1", "ofi")).thenReturn(result);

        ResponseEntity<OutfitGenerationResult> response = outfitController.generate("u1", "ofi");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getOutfit()).isEqualTo(outfit);
    }

    @Test
    void saveReturnsCreatedOutfit() {
        SaveOutfitRequest request = new SaveOutfitRequest();
        request.setUserId("u1");
        request.setGarmentIds(List.of("g1"));
        Outfit saved = new Outfit();
        saved.setOutfitId("o1");
        when(accessGuard.currentUserId()).thenReturn("u1");
        when(outfitService.saveOutfit(request)).thenReturn(saved);

        ResponseEntity<Outfit> response = outfitController.save(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(saved);
    }

    @Test
    void saveIgnoresUserIdFromBodyAndUsesTokenUser() {
        SaveOutfitRequest request = new SaveOutfitRequest();
        request.setUserId("otro-usuario");
        when(accessGuard.currentUserId()).thenReturn("u1");

        outfitController.save(request);

        assertThat(request.getUserId()).isEqualTo("u1");
    }

    @Test
    void deleteChecksOwnershipFirst() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(accessGuard).requireOutfitOwner("o9");

        assertThatThrownBy(() -> outfitController.delete("o9")).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(outfitService);
    }

    @Test
    void alternativeDelegatesWithProposalData() {
        OutfitAlternativeRequest request = new OutfitAlternativeRequest();
        request.setUserId("u1");
        request.setContext("cena");
        request.setCurrentGarmentIds(List.of("g1"));
        when(accessGuard.currentUserId()).thenReturn("u1");
        OutfitGenerationResult result = OutfitGenerationResult.notPossible("sin opciones");
        when(outfitService.getAlternative("u1", "cena", List.of("g1"))).thenReturn(result);

        ResponseEntity<OutfitGenerationResult> response = outfitController.alternative(request);

        assertThat(response.getBody()).isSameAs(result);
    }

    @Test
    void getUserOutfitsReturnsList() {
        List<Outfit> outfits = List.of(new Outfit());
        when(outfitService.getUserOutfits("u1")).thenReturn(outfits);

        assertThat(outfitController.getUserOutfits("u1").getBody()).isEqualTo(outfits);
    }

    @Test
    void deleteReturnsNoContent() {
        ResponseEntity<Void> response = outfitController.delete("o1");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(outfitService).deleteOutfit("o1");
    }

    @Test
    void markFavoriteReturnsNoContent() {
        ResponseEntity<Void> response = outfitController.markFavorite("o1");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(outfitService).markAsFavorite("o1");
    }

    @Test
    void getAlternativeReturnsOutfit() {
        Outfit alternative = new Outfit();
        alternative.setOutfitId("o2");
        when(outfitService.getAlternative("o1")).thenReturn(OutfitGenerationResult.generated(alternative, "ok"));

        ResponseEntity<OutfitGenerationResult> response = outfitController.getAlternative("o1");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getOutfit()).isEqualTo(alternative);
    }

    @Test
    void setVisibilityReturnsNoContent() {
        ResponseEntity<Void> response = outfitController.setVisibility("o1", true);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(outfitService).changeVisibility("o1", true);
    }

    @Test
    void toggleLikeReturnsLikeState() {
        when(outfitService.likeOutfit("u1", "o1")).thenReturn(new LikeResult(true, 4));

        ResponseEntity<LikeResult> response = outfitController.toggleLike("u1", "o1");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(new LikeResult(true, 4));
    }

    @Test
    void copyReturnsCreatedCopy() {
        Outfit copy = new Outfit();
        copy.setOutfitId("o2");
        when(outfitService.copyPublicOutfit("u1", "o1")).thenReturn(copy);

        ResponseEntity<Outfit> response = outfitController.copy("u1", "o1");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(copy);
    }

    @Test
    void getPublicOutfitReturnsDetail() {
        Outfit outfit = new Outfit();
        when(outfitService.getPublicOutfit("o1")).thenReturn(outfit);

        assertThat(outfitController.getPublicOutfit("o1").getBody()).isSameAs(outfit);
    }

    @Test
    void getPublicOutfitsReturnsList() {
        List<Outfit> publics = List.of(new Outfit());
        when(outfitService.getPublicOutfits()).thenReturn(publics);

        ResponseEntity<List<Outfit>> response = outfitController.getPublicOutfits();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(publics);
    }
}
