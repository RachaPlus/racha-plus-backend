package br.com.rachaplus.api.application.dto;

import br.com.rachaplus.api.domain.Posicao;

import java.util.UUID;

public record RankingMvpItemDTO(
        int posicaoRanking,
        UUID memberId,
        UUID usuarioId,
        String nomeJogador,
        Posicao posicao,
        float nota,
        long totalMvps
) {}
