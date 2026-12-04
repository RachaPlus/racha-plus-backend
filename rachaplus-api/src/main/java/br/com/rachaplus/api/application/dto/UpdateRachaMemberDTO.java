package br.com.rachaplus.api.application.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateRachaMemberDTO(
        String nome,

        @NotBlank(message = "A posição é obrigatória")
        String posicao
) {
    public UpdateRachaMemberDTO(String posicao) {
        this(null, posicao);
    }
}
