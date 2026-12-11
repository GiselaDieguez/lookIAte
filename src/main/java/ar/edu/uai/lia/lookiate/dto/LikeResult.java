package ar.edu.uai.lia.lookiate.dto;

/** Estado del "Me gusta" después del toggle (CU-008): si quedó marcado y el total del outfit. */
public record LikeResult(boolean liked, int likesCount) {
}
