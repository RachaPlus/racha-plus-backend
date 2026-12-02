package br.com.rachaplus.api.application.dto;

import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.RachaMember;

import java.util.UUID;

public record PerfilDisponivelDTO(
        UUID id,
        String nomeJogador,
        Posicao posicao,
        float nota
) {
    public PerfilDisponivelDTO(RachaMember member) {
        this(
                member.getId(),
                member.getNome(),
                member.getPosicao(),
                Math.round(member.getRachaRating() * 10f) / 10f
        );
    }
}
