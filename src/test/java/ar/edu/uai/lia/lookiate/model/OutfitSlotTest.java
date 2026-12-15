package ar.edu.uai.lia.lookiate.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OutfitSlotTest {

    private static Garment garment(String type) {
        Garment g = new Garment();
        Tag color = new Tag();
        color.setTagType("color");
        color.setTagValue("negro");
        Tag tipo = new Tag();
        tipo.setTagType("tipo de prenda");
        tipo.setTagValue(type);
        g.updateTags(List.of(color, tipo));
        return g;
    }

    @Test
    void classifiesByGarmentTypeTag() {
        assertThat(OutfitSlot.of(garment("Camisa"))).isEqualTo(OutfitSlot.TOP);
        assertThat(OutfitSlot.of(garment("jean"))).isEqualTo(OutfitSlot.BOTTOM);
        assertThat(OutfitSlot.of(garment("Pollera"))).isEqualTo(OutfitSlot.BOTTOM);
        assertThat(OutfitSlot.of(garment("vestido"))).isEqualTo(OutfitSlot.DRESS);
        assertThat(OutfitSlot.of(garment("enterito"))).isEqualTo(OutfitSlot.DRESS);
        assertThat(OutfitSlot.of(garment("campera"))).isEqualTo(OutfitSlot.LAYER);
        assertThat(OutfitSlot.of(garment("botas"))).isEqualTo(OutfitSlot.SHOES);
    }

    @Test
    void completeOutfits() {
        assertThat(OutfitSlot.missingFor(List.of(garment("remera"), garment("jean"), garment("zapatillas")))).isEmpty();
        assertThat(OutfitSlot.missingFor(List.of(garment("vestido"), garment("sandalias")))).isEmpty();
        assertThat(OutfitSlot.missingFor(List.of(garment("vestido"), garment("tapado"), garment("botas")))).isEmpty();
    }

    @Test
    void incompleteOutfitsSayWhatIsMissing() {
        assertThat(OutfitSlot.missingFor(List.of(garment("remera"), garment("jean"))))
                .containsExactly("calzado");
        assertThat(OutfitSlot.missingFor(List.of(garment("pollera"), garment("zapatos"))))
                .containsExactly("una parte de arriba");
        assertThat(OutfitSlot.missingFor(List.of(garment("abrigo"))))
                .containsExactly("una parte de arriba", "una parte de abajo", "calzado");
    }
}
