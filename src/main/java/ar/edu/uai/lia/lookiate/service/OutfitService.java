package ar.edu.uai.lia.lookiate.service;

import ar.edu.uai.lia.lookiate.dto.LikeResult;
import ar.edu.uai.lia.lookiate.dto.OutfitGenerationResult;
import ar.edu.uai.lia.lookiate.dto.SaveOutfitRequest;
import ar.edu.uai.lia.lookiate.model.Outfit;

import java.util.List;

public interface OutfitService {
    OutfitGenerationResult generateOutfit(String userId, String context);
    OutfitGenerationResult getAlternative(String userId, String context, List<String> currentGarmentIds);
    Outfit saveOutfit(SaveOutfitRequest request);
    void deleteOutfit(String outfitId);
    void markAsFavorite(String outfitId);
    OutfitGenerationResult getAlternative(String outfitId);
    List<Outfit> getUserOutfits(String userId);
    void changeVisibility(String outfitId, Boolean visibility);
    LikeResult likeOutfit(String userId, String outfitId);
    Outfit copyPublicOutfit(String userId, String outfitId);
    List<Outfit> getPublicOutfits();
    Outfit getPublicOutfit(String outfitId);
}
