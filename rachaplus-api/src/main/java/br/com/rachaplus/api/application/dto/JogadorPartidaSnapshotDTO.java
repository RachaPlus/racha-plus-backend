package br.com.rachaplus.api.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record JogadorPartidaSnapshotDTO(
        UUID membroId,
        String nome,
        String posicao,
        Float nota
) {}
