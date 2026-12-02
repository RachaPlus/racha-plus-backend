package br.com.rachaplus.api.application.dto;

import br.com.rachaplus.api.domain.VencedorPartida;

import java.util.List;
import java.util.UUID;

public record PartidaSessaoResponseDTO(
        UUID id,
        int ordem,
        String nomeTimeA,
        String nomeTimeB,
        int placarA,
        int placarB,
        VencedorPartida vencedor,
        List<JogadorPartidaSnapshotDTO> jogadoresTimeA,
        List<JogadorPartidaSnapshotDTO> jogadoresTimeB
) {}
