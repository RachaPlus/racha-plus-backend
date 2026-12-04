package br.com.rachaplus.api.application.dto;

import br.com.rachaplus.api.domain.Posicao;

import java.util.UUID;

public record ApuracaoMvpItemDTO(
        UUID memberId,
        String nomeJogador,
        Posicao posicao,
        float nota,
        int votos
) {}
