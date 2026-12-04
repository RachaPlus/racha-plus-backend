package br.com.rachaplus.api.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "votos_mvp",
        uniqueConstraints = @UniqueConstraint(columnNames = {"votacao_id", "eleitor_user_id"})
)
@Getter
@Setter
public class VotoMvp {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "votacao_id", nullable = false)
    private VotacaoMvp votacao;

    @ManyToOne(optional = false)
    @JoinColumn(name = "eleitor_user_id", nullable = false)
    private Usuario eleitor;

    @ManyToOne(optional = false)
    @JoinColumn(name = "candidato_member_id", nullable = false)
    private RachaMember candidato;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;
}
