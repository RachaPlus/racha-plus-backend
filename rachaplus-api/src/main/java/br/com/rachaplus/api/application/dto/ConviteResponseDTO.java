package br.com.rachaplus.api.application.dto;

import br.com.rachaplus.api.domain.Racha;

import java.util.UUID;

public record ConviteResponseDTO(
        String codigo,
        UUID rachaId,
        String nomeRacha,
        String esporte
) {
    public ConviteResponseDTO(Racha racha) {
        this(racha.getCodigoConvite(), racha.getId(), racha.getNome(), racha.getEsporte());
    }
}
