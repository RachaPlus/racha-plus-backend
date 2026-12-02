package br.com.rachaplus.api.application.dto;

import br.com.rachaplus.api.domain.TipoSolicitacao;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SolicitarEntradaDTO(
        TipoSolicitacao tipo,
        UUID memberId,
        String nome,
        String posicao
) {
}
