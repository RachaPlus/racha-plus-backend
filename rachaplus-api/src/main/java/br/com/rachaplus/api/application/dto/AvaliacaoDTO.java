package br.com.rachaplus.api.application.dto;

import br.com.rachaplus.api.domain.TipoAvaliacao;

import java.util.Map;

public record AvaliacaoDTO(
        TipoAvaliacao tipo,
        Float nota,
        Map<String, Float> atributos
) {
    public AvaliacaoDTO(Float nota) {
        this(TipoAvaliacao.GERAL, nota, null);
    }
}
