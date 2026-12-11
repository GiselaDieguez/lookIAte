package ar.edu.uai.lia.lookiate;

import ar.edu.uai.lia.lookiateia.client.AIClient;
import ar.edu.uai.lia.lookiateia.dto.AIResponse;
import ar.edu.uai.lia.lookiateia.dto.GarmentCandidate;
import ar.edu.uai.lia.lookiateia.dto.OutfitGenerationRequest;
import ar.edu.uai.lia.lookiateia.dto.OutfitGenerationResponse;
import ar.edu.uai.lia.lookiateia.dto.RemoveBackgroundResponse;
import ar.edu.uai.lia.lookiateia.dto.SendMessageRequest;
import ar.edu.uai.lia.lookiateia.dto.TagGenerationResponse;
import ar.edu.uai.lia.lookiateia.model.OutfitRecommendation;
import ar.edu.uai.lia.lookiateia.model.TagSuggestion;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * IA simulada SOLO para el perfil "local" (./mvnw spring-boot:test-run).
 * Permite probar y ensayar la demo de la app sin Gemini ni remove.bg:
 * <ul>
 *   <li>Etiquetas: rota entre prendas de ejemplo (se pueden corregir en la app).</li>
 *   <li>Recorte de fondo: devuelve la misma imagen.</li>
 *   <li>Outfits: elige una prenda de cada tipo (arriba, abajo o vestido, calzado y a veces abrigo);
 *       la ocasión decide cuál, así cada evento da un look distinto.</li>
 * </ul>
 * Vive en src/test: nunca llega al jar de producción.
 */
@Configuration
@Profile("local")
public class LocalAiConfig {

    @Bean
    @Primary
    public AIClient localAiClient() {
        return new LocalAiClient();
    }

    static class LocalAiClient extends AIClient {

        private static final String[][] SAMPLES = {
                {"camisa", "celeste", "casual"},
                {"jean", "azul", "casual"},
                {"zapatillas", "blanco", "urbano"},
                {"sweater", "crudo", "casual"},
                {"pollera", "negro", "elegante"},
                {"abrigo", "camel", "clásico"},
                {"vestido", "rojo", "elegante"},
        };
        private int next = 0;

        @Override
        public synchronized TagGenerationResponse generateTags(String image) {
            String[] s = SAMPLES[next++ % SAMPLES.length];
            return new TagGenerationResponse(List.of(
                    tag("tipo de prenda", s[0]),
                    tag("color", s[1]),
                    tag("estilo", s[2])), 0.9f);
        }

        @Override
        public RemoveBackgroundResponse removeBackground(String image) {
            return new RemoveBackgroundResponse(image, false);
        }

        @Override
        public AIResponse sendMessage(SendMessageRequest request) {
            return new AIResponse("(IA local) Contame la ocasión y te armo un outfit.");
        }

        @Override
        public OutfitGenerationResponse generateOutfit(OutfitGenerationRequest request) {
            OutfitGenerationResponse response = new OutfitGenerationResponse();
            String context = request.getContext() == null ? "" : request.getContext().trim();
            if (context.length() < 3) {
                response.setNeedsDetails(true);
                return response;
            }
            Set<String> excluded = request.getExcludeGarmentIds() == null
                    ? Set.of() : Set.copyOf(request.getExcludeGarmentIds());

            // Prendas por lugar del outfit. Para "Otra opción" se prefieren las que no
            // estaban en la propuesta anterior; si para un lugar no hay otra, se repite.
            String ctx = context.toLowerCase(Locale.ROOT);
            // Estilo que pide el evento: se prefieren prendas con ese estilo en sus etiquetas.
            String wanted = ctx.matches(".*(entrevista|trabajo|oficina|reuni|formal|casamiento|boda|gala|elegante|teatro).*")
                    ? "(elegante|cl[aá]sico|formal)"
                    : ctx.matches(".*(amig|playa|parque|paseo|casual|finde|fin de semana|facu|caf[eé]|asado).*")
                    ? "(casual|urbano|deportivo)" : null;
            Map<String, List<GarmentCandidate>> fresh = new LinkedHashMap<>();
            Map<String, List<GarmentCandidate>> any = new LinkedHashMap<>();
            for (GarmentCandidate c : request.getGarments()) {
                String slot = slotOf(c.getDescription());
                any.computeIfAbsent(slot, k -> new ArrayList<>()).add(c);
                if (!excluded.contains(c.getId())) {
                    fresh.computeIfAbsent(slot, k -> new ArrayList<>()).add(c);
                }
            }
            // Cada evento elige distinto: primero por estilo y, entre las que quedan,
            // la ocasión decide cuál usar.
            int seed = ctx.hashCode();
            Map<String, String> bySlot = new LinkedHashMap<>();
            for (String slot : any.keySet()) {
                List<GarmentCandidate> options = fresh.getOrDefault(slot, any.get(slot));
                if (wanted != null) {
                    List<GarmentCandidate> styled = options.stream()
                            .filter(c -> c.getDescription() != null
                                    && c.getDescription().toLowerCase(Locale.ROOT).matches(".*" + wanted + ".*"))
                            .toList();
                    if (!styled.isEmpty()) options = styled;
                }
                bySlot.put(slot, options.get(Math.floorMod(seed + slot.hashCode(), options.size())).getId());
            }

            boolean canDress = bySlot.containsKey("dress");
            boolean canTopBottom = bySlot.containsKey("top") && bySlot.containsKey("bottom");
            boolean useDress;
            if (canDress && canTopBottom) {
                boolean dressIsNew = fresh.containsKey("dress");
                boolean topBottomIsNew = fresh.containsKey("top") || fresh.containsKey("bottom");
                useDress = dressIsNew == topBottomIsNew ? Math.floorMod(seed, 2) == 0 : dressIsNew;
            } else {
                useDress = canDress;
            }
            List<String> chosen = new ArrayList<>();
            if (useDress) {
                chosen.add(bySlot.get("dress"));
            } else {
                if (bySlot.containsKey("top")) chosen.add(bySlot.get("top"));
                if (bySlot.containsKey("bottom")) chosen.add(bySlot.get("bottom"));
            }
            boolean cold = ctx.matches(".*(fr[ií]o|invierno|lluvia|noche|oto[ñn]o).*");
            if (bySlot.containsKey("layer") && (cold || Math.floorMod(seed / 2, 2) == 0)) {
                chosen.add(bySlot.get("layer"));
            }
            if (bySlot.containsKey("shoes")) chosen.add(bySlot.get("shoes"));

            OutfitRecommendation recommendation = new OutfitRecommendation();
            recommendation.setGarments(chosen);
            recommendation.setExplanation(chosen.isEmpty()
                    ? "No encontré prendas para combinar. Cargá una parte de arriba, una de abajo y calzado."
                    : "(IA local de prueba) Para \"" + context + "\" combiné una prenda de cada tipo de tu armario.");
            recommendation.setConfidence(0.8f);
            response.setRecommendation(recommendation);
            response.setOccasion(context);
            response.setStyle("Casual");
            response.setWeather("Templado · 18°C (simulado)");
            return response;
        }

        private static String slotOf(String description) {
            String d = description == null ? "" : description.toLowerCase(Locale.ROOT);
            if (d.contains("vestido")) return "dress";
            if (d.matches(".*(abrigo|campera|tapado|blazer|saco).*")) return "layer";
            if (d.matches(".*(pantal|jean|pollera|falda|short).*")) return "bottom";
            if (d.matches(".*(zapat|calzado|bota|sandalia).*")) return "shoes";
            return "top";
        }

        private static TagSuggestion tag(String type, String value) {
            TagSuggestion t = new TagSuggestion();
            t.setTagType(type);
            t.setTagValue(value);
            t.setConfidence(0.9f);
            return t;
        }
    }
}
