package ar.edu.uai.lia.lookiate.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/** Pedido de alternativa para una propuesta todavía no guardada (CU-002 "Pedir alternativa"). */
@Getter
@Setter
public class OutfitAlternativeRequest {

    private String userId;
    private String context;
    private List<String> currentGarmentIds;
}
