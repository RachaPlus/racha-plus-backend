package br.com.rachaplus.api.application.dto;

import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.SolicitacaoEntrada;
import br.com.rachaplus.api.domain.StatusSolicitacao;
import br.com.rachaplus.api.domain.TipoSolicitacao;

import java.time.LocalDateTime;
import java.util.UUID;

public record SolicitacaoEntradaResponseDTO(
        UUID id,
        TipoSolicitacao tipo,
        StatusSolicitacao status,
        UUID usuarioId,
        String usernameSolicitante,
        UUID memberId,
        String nomePerfilAlvo,
        Posicao posicao,
        LocalDateTime criadoEm
) {
    public SolicitacaoEntradaResponseDTO(SolicitacaoEntrada s) {
        this(
                s.getId(),
                s.getTipo(),
                s.getStatus(),
                s.getSolicitante().getId(),
                s.getSolicitante().getNomeUsuario(),
                s.getMembroAlvo() != null ? s.getMembroAlvo().getId() : null,
                resolverNomeAlvo(s),
                resolverPosicao(s),
                s.getCriadoEm()
        );
    }

    private static String resolverNomeAlvo(SolicitacaoEntrada s) {
        if (s.getTipo() == TipoSolicitacao.REIVINDICAR && s.getMembroAlvo() != null) {
            return s.getMembroAlvo().getNome();
        }
        return s.getNomeSugerido();
    }

    private static Posicao resolverPosicao(SolicitacaoEntrada s) {
        if (s.getTipo() == TipoSolicitacao.REIVINDICAR && s.getMembroAlvo() != null) {
            return s.getMembroAlvo().getPosicao();
        }
        return s.getPosicao();
    }
}
