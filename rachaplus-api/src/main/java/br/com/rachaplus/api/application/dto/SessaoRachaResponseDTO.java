package br.com.rachaplus.api.application.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record SessaoRachaResponseDTO(
        UUID id,
        UUID rachaId,
        String esporte,
        String formato,
        LocalDateTime iniciadoEm,
        LocalDateTime finalizadoEm,
        int totalJogadores,
        int totalPartidas,
        UUID criadoPorId,
        String criadoPorNome,
        List<JogadorPartidaSnapshotDTO> jogadoresPresentes,
        List<PartidaSessaoResponseDTO> partidas
) {}
