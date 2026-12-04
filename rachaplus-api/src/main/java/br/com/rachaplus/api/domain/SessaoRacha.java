package br.com.rachaplus.api.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "sessoes_racha")
@Getter
@Setter
public class SessaoRacha {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "racha_id", nullable = false)
    private Racha racha;

    @ManyToOne(optional = false)
    @JoinColumn(name = "criado_por_id", nullable = false)
    private Usuario criadoPor;

    @Column(name = "esporte", nullable = false, length = 30)
    private String esporte;

    @Column(name = "formato", nullable = false, length = 20)
    private String formato;

    @Column(name = "iniciado_em", nullable = false)
    private LocalDateTime iniciadoEm;

    @Column(name = "finalizado_em", nullable = false)
    private LocalDateTime finalizadoEm;

    @Column(name = "total_jogadores", nullable = false)
    private Integer totalJogadores;

    @Column(name = "jogadores_presentes_json", columnDefinition = "TEXT")
    private String jogadoresPresentesJson;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @OneToMany(mappedBy = "sessao", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem ASC")
    private List<PartidaSessao> partidas = new ArrayList<>();
}
