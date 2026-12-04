package br.com.rachaplus.api.application.dto;

public record EstadoVotacaoMvpResponseDTO(
        VotacaoMvpResponseDTO votacaoAberta,
        VotacaoMvpResponseDTO ultimaVotacaoEncerrada
) {}
