package br.com.rachaplus.api.application.dto;

import java.util.List;
import java.util.UUID;

public record ConviteDetalhesDTO(
        UUID rachaId,
        String nomeRacha,
        String esporte,
        boolean jaEMembro,
        boolean solicitacaoPendente,
        List<PerfilDisponivelDTO> perfisDisponiveis
) {
}
