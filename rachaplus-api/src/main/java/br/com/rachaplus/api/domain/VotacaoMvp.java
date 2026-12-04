package br.com.rachaplus.api.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "votacoes_mvp")
@Getter
@Setter
public class VotacaoMvp {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "racha_id", nullable = false)
    private Racha racha;

    @ManyToOne(optional = false)
    @JoinColumn(name = "aberta_por_id", nullable = false)
    private Usuario abertaPor;

    @Column(name = "titulo", length = 120)
    private String titulo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StatusVotacaoMvp status = StatusVotacaoMvp.ABERTA;

    @ManyToOne
    @JoinColumn(name = "vencedor_member_id")
    private RachaMember vencedor;

    @Column(name = "vencedor_nome", length = 120)
    private String vencedorNome;

    @Column(name = "vencedor_votos")
    private Integer vencedorVotos;

    @Column(name = "vencedor_nota")
    private Float vencedorNota;

    @CreationTimestamp
    @Column(name = "aberta_em", nullable = false, updatable = false)
    private LocalDateTime abertaEm;

    @Column(name = "encerrada_em")
    private LocalDateTime encerradaEm;
}
