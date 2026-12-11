package ar.edu.uai.lia.lookiate.service.impl;

import ar.edu.uai.lia.lookiateia.client.AIClient;
import ar.edu.uai.lia.lookiateia.client.AIServiceException;
import ar.edu.uai.lia.lookiateia.dto.RemoveBackgroundResponse;
import ar.edu.uai.lia.lookiateia.dto.TagGenerationResponse;
import ar.edu.uai.lia.lookiateia.model.TagSuggestion;
import ar.edu.uai.lia.lookiate.model.Garment;
import ar.edu.uai.lia.lookiate.model.Tag;
import ar.edu.uai.lia.lookiate.repository.GarmentRepository;
import ar.edu.uai.lia.lookiate.repository.OutfitRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GarmentServiceImplTest {

    private static final String PNG = "iVBORw0KGgo=";
    private static final String PROCESSED_PNG = "iVBORw0KGgo=procesada";

    @Mock
    private GarmentRepository garmentRepository;

    @Mock
    private OutfitRepository outfitRepository;

    @Mock
    private AIClient aiClient;

    @InjectMocks
    private GarmentServiceImpl garmentService;

    @Test
    void createGarmentSetsDateAndTagsFromAi() {
        Garment garment = new Garment();
        garment.setGarmentId("g1");
        garment.setGarmentImg(PNG);
        when(aiClient.removeBackground(PNG))
                .thenReturn(new RemoveBackgroundResponse(PROCESSED_PNG, true));
        when(aiClient.generateTags(PROCESSED_PNG)).thenReturn(tagResponse("tipo", "remera"));
        when(garmentRepository.save(any(Garment.class))).thenAnswer(inv -> inv.getArgument(0));

        Garment created = garmentService.createGarment(garment);

        assertThat(created.getGarmentImg()).isEqualTo(PROCESSED_PNG);
        assertThat(created.getCreatedAt()).isNotNull();
        assertThat(created.getTags()).hasSize(1);
        assertThat(created.getTags().get(0).getTagType()).isEqualTo("tipo");
        assertThat(created.getTags().get(0).getTagValue()).isEqualTo("remera");
        assertThat(created.getConfidenceLevel()).isEqualTo(0.9f);
        verify(garmentRepository).save(garment);
    }

    @Test
    void createGarmentFallsBackToOriginalImageWhenRemoveBgFails() {
        Garment garment = new Garment();
        garment.setGarmentId("g1");
        garment.setGarmentImg(PNG);
        when(aiClient.removeBackground(PNG)).thenThrow(new AIServiceException("sin servicio"));
        when(aiClient.generateTags(PNG)).thenReturn(tagResponse("tipo", "remera"));
        when(garmentRepository.save(any(Garment.class))).thenAnswer(inv -> inv.getArgument(0));

        Garment created = garmentService.createGarment(garment);

        assertThat(created.getGarmentImg()).isEqualTo(PNG);
        assertThat(created.getTags()).hasSize(1);
    }

    @Test
    void createGarmentRejectsInvalidImage() {
        Garment garment = new Garment();
        garment.setGarmentImg("no-es-base64!!!");

        assertThatThrownBy(() -> garmentService.createGarment(garment))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("base64");
    }

    @Test
    void updateImageChangesImageAndRegeneratesTags() {
        Garment garment = new Garment();
        garment.setGarmentId("g1");
        garment.setGarmentImg("vieja");
        when(garmentRepository.findById("g1")).thenReturn(Optional.of(garment));
        when(aiClient.removeBackground(PNG))
                .thenReturn(new RemoveBackgroundResponse(PROCESSED_PNG, true));
        when(aiClient.generateTags(PROCESSED_PNG)).thenReturn(tagResponse("tipo", "pollera"));
        when(garmentRepository.save(any(Garment.class))).thenAnswer(inv -> inv.getArgument(0));

        garmentService.updateImage("g1", PNG);

        assertThat(garment.getGarmentImg()).isEqualTo(PROCESSED_PNG);
        assertThat(garment.getTags()).hasSize(1);
        assertThat(garment.getTags().get(0).getTagValue()).isEqualTo("pollera");
        assertThat(garment.getConfidenceLevel()).isEqualTo(0.9f);
        verify(garmentRepository).save(garment);
    }

    @Test
    void updateTagsReplacesTags() {
        Garment garment = new Garment();
        garment.setGarmentId("g1");
        List<Tag> newTags = List.of(tag("tipo", "pollera"));
        when(garmentRepository.findById("g1")).thenReturn(Optional.of(garment));
        when(garmentRepository.save(any(Garment.class))).thenAnswer(inv -> inv.getArgument(0));

        garmentService.updateTags("g1", newTags);

        assertThat(garment.getTags()).isEqualTo(newTags);
        verify(garmentRepository).save(garment);
    }

    @Test
    void updateTagsRejectsTagWithoutTypeOrValue() {
        Tag invalid = new Tag();
        invalid.setTagValue("remera");

        assertThatThrownBy(() -> garmentService.updateTags("g1", List.of(invalid)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("tipo y valor");
    }

    @Test
    void getGarmentDetailsReturnsGarment() {
        Garment garment = new Garment();
        garment.setGarmentId("g1");
        when(garmentRepository.findById("g1")).thenReturn(Optional.of(garment));

        assertThat(garmentService.getGarmentDetails("g1")).isEqualTo(garment);
    }

    @Test
    void getGarmentDetailsThrowsWhenNotFound() {
        when(garmentRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> garmentService.getGarmentDetails("missing"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void deleteRemovesGarment() {
        Garment garment = new Garment();
        garment.setGarmentId("g1");
        when(garmentRepository.findById("g1")).thenReturn(Optional.of(garment));

        garmentService.delete("g1");

        verify(garmentRepository).delete("g1");
    }

    @Test
    void getUserGarmentsReturnsGarmentsOfUser() {
        Garment garment = new Garment();
        garment.setGarmentId("g1");
        when(garmentRepository.findByUser("u1")).thenReturn(List.of(garment));

        assertThat(garmentService.getUserGarments("u1")).containsExactly(garment);
    }

    private TagGenerationResponse tagResponse(String type, String value) {
        TagSuggestion suggestion = new TagSuggestion();
        suggestion.setTagType(type);
        suggestion.setTagValue(value);
        suggestion.setConfidence(0.9f);
        return new TagGenerationResponse(List.of(suggestion), 0.9f);
    }

    private Tag tag(String type, String value) {
        Tag tag = new Tag();
        tag.setTagType(type);
        tag.setTagValue(value);
        return tag;
    }
}
