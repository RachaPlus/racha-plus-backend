package br.com.rachaplus.api.application.dto;

import br.com.rachaplus.api.domain.StatusVotacaoMvp;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record VotacaoMvpResponseDTO(
        UUID id,
        UUID rachaId,
        String titulo,
        StatusVotacaoMvp status,
        String abertaPorNome,
        LocalDateTime abertaEm,
        LocalDateTime encerradaEm,
        int totalVotos,
        boolean jaVotei,
        UUID meuVotoMemberId,
        ApuracaoMvpItemDTO vencedor,
        List<ApuracaoMvpItemDTO> apuracao
) {}
