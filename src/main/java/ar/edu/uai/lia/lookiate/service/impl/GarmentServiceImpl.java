package ar.edu.uai.lia.lookiate.service.impl;

import ar.edu.uai.lia.lookiateia.client.AIClient;
import ar.edu.uai.lia.lookiateia.client.AIServiceException;
import ar.edu.uai.lia.lookiateia.dto.RemoveBackgroundResponse;
import ar.edu.uai.lia.lookiateia.dto.TagGenerationResponse;
import ar.edu.uai.lia.lookiateia.model.TagSuggestion;
import ar.edu.uai.lia.lookiate.model.Garment;
import ar.edu.uai.lia.lookiate.model.Outfit;
import ar.edu.uai.lia.lookiate.model.Tag;
import ar.edu.uai.lia.lookiate.repository.GarmentRepository;
import ar.edu.uai.lia.lookiate.repository.OutfitRepository;
import ar.edu.uai.lia.lookiate.service.GarmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class GarmentServiceImpl implements GarmentService {

    private static final Logger log = LoggerFactory.getLogger(GarmentServiceImpl.class);
    private static final long MAX_IMAGE_BYTES = 5 * 1024 * 1024;

    private final GarmentRepository garmentRepository;
    private final OutfitRepository outfitRepository;
    private final AIClient aiClient;

    public GarmentServiceImpl(GarmentRepository garmentRepository, OutfitRepository outfitRepository, AIClient aiClient) {
        this.garmentRepository = garmentRepository;
        this.outfitRepository = outfitRepository;
        this.aiClient = aiClient;
    }

    @Override
    @Transactional
    public Garment createGarment(Garment garment) {
        validateImage(garment.getGarmentImg());
        garment.setGarmentImg(removeBackground(garment.getGarmentImg()));
        if (garment.getGarmentId() == null) {
            garment.setGarmentId(UUID.randomUUID().toString());
        }
        garment.setCreatedAt(new Date());
        TagGenerationResponse tagResponse = generateTags(garment.getGarmentImg());
        garment.updateTags(toTags(tagResponse));
        garment.setConfidenceLevel(tagResponse.getConfidence());
        return garmentRepository.save(garment);
    }

    @Override
    @Transactional
    public void updateImage(String garmentId, String newImage) {
        validateImage(newImage);
        Garment garment = getGarmentOrThrow(garmentId);
        String processed = removeBackground(newImage);
        garment.updateImage(processed);
        TagGenerationResponse tagResponse = generateTags(processed);
        garment.updateTags(toTags(tagResponse));
        garment.setConfidenceLevel(tagResponse.getConfidence());
        garmentRepository.save(garment);
    }

    @Override
    @Transactional
    public void updateTags(String garmentId, List<Tag> newTags) {
        validateTags(newTags);
        Garment garment = getGarmentOrThrow(garmentId);
        // Ids nuevos siempre: las etiquetas viejas se borran (orphanRemoval) y estas se insertan.
        // Reusar el id que manda el cliente chocaría con la etiqueta que se está borrando.
        newTags.forEach(tag -> tag.setTagId(UUID.randomUUID().toString()));
        garment.updateTags(newTags);
        garmentRepository.save(garment);
    }

    @Override
    public Garment getGarmentDetails(String garmentId) {
        return getGarmentOrThrow(garmentId);
    }

    @Override
    public List<Garment> getUserGarments(String userId) {
        return garmentRepository.findByUser(userId);
    }

    @Override
    @Transactional
    public void delete(String garmentId) {
        getGarmentOrThrow(garmentId);
        for (Outfit outfit : outfitRepository.findByGarment(garmentId)) {
            outfit.getGarments().removeIf(g -> g.getGarmentId().equals(garmentId));
            outfitRepository.save(outfit);
        }
        garmentRepository.delete(garmentId);
    }

    private void validateImage(String image) {
        if (image == null || image.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La imagen es obligatoria");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(stripDataUri(image));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La imagen debe ser base64 válido (jpg, png o webp)");
        }
        if (bytes.length > MAX_IMAGE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La imagen supera el máximo de 5 MB");
        }
        if (!isJpeg(bytes) && !isPng(bytes) && !isWebp(bytes)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Formato no soportado. Use jpg, png o webp");
        }
    }

    private void validateTags(List<Tag> newTags) {
        if (newTags == null || newTags.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Debe haber al menos un tag");
        }
        for (Tag tag : newTags) {
            if (tag == null || tag.getTagType() == null || tag.getTagType().isBlank()
                    || tag.getTagValue() == null || tag.getTagValue().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cada tag debe tener tipo y valor");
            }
        }
    }

    private String removeBackground(String image) {
        try {
            RemoveBackgroundResponse response = aiClient.removeBackground(image);
            if (response != null && response.getImage() != null && !response.getImage().isBlank()) {
                return response.getImage();
            }
        } catch (AIServiceException e) {
            log.warn("remove.bg no disponible, se usa la imagen original: {}", e.getMessage());
        }
        return image;
    }

    private String stripDataUri(String image) {
        int comma = image.indexOf(',');
        return image.startsWith("data:") && comma > 0 ? image.substring(comma + 1) : image;
    }

    private boolean isJpeg(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
    }

    private boolean isPng(byte[] bytes) {
        return bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
    }

    private boolean isWebp(byte[] bytes) {
        return bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
    }

    private TagGenerationResponse generateTags(String image) {
        return aiClient.generateTags(image);
    }

    private List<Tag> toTags(TagGenerationResponse response) {
        if (response.getTags() == null) {
            return List.of();
        }
        return response.getTags().stream()
                .map(this::toTag)
                .toList();
    }

    private Tag toTag(TagSuggestion suggestion) {
        Tag tag = new Tag();
        tag.setTagId(UUID.randomUUID().toString());
        tag.setTagType(suggestion.getTagType());
        tag.setTagValue(suggestion.getTagValue());
        return tag;
    }

    private Garment getGarmentOrThrow(String garmentId) {
        return garmentRepository.findById(garmentId)
                .orElseThrow(() -> new RuntimeException("Garment not found: " + garmentId));
    }
}
