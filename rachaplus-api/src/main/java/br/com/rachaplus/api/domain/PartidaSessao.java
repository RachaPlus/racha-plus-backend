package br.com.rachaplus.api.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "partidas_sessao")
@Getter
@Setter
public class PartidaSessao {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sessao_id", nullable = false)
    private SessaoRacha sessao;

    @Column(name = "ordem", nullable = false)
    private Integer ordem;

    @Column(name = "nome_time_a", nullable = false, length = 80)
    private String nomeTimeA;

    @Column(name = "nome_time_b", nullable = false, length = 80)
    private String nomeTimeB;

    @Column(name = "placar_a", nullable = false)
    private Integer placarA;

    @Column(name = "placar_b", nullable = false)
    private Integer placarB;

    @Enumerated(EnumType.STRING)
    @Column(name = "vencedor", nullable = false, length = 20)
    private VencedorPartida vencedor;

    @Column(name = "jogadores_time_a_json", columnDefinition = "TEXT")
    private String jogadoresTimeAJson;

    @Column(name = "jogadores_time_b_json", columnDefinition = "TEXT")
    private String jogadoresTimeBJson;
}
