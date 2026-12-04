package br.com.rachaplus.api.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CriarPartidaSessaoDTO(
        Integer ordem,
        String nomeTimeA,
        String nomeTimeB,
        Integer placarA,
        Integer placarB,
        List<JogadorPartidaSnapshotDTO> jogadoresTimeA,
        List<JogadorPartidaSnapshotDTO> jogadoresTimeB
) {}
