package br.com.rachaplus.api.domain.repository;

import br.com.rachaplus.api.domain.StatusVotacaoMvp;
import br.com.rachaplus.api.domain.VotacaoMvp;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VotacaoMvpRepository extends JpaRepository<VotacaoMvp, UUID> {
    Optional<VotacaoMvp> findFirstByRachaIdAndStatusOrderByAbertaEmDesc(UUID rachaId, StatusVotacaoMvp status);

    Optional<VotacaoMvp> findFirstByRachaIdAndStatusOrderByEncerradaEmDesc(UUID rachaId, StatusVotacaoMvp status);

    boolean existsByRachaIdAndStatus(UUID rachaId, StatusVotacaoMvp status);

    Optional<VotacaoMvp> findByIdAndRachaId(UUID id, UUID rachaId);

    List<VotacaoMvp> findAllByRachaIdAndStatus(UUID rachaId, StatusVotacaoMvp status);

    List<VotacaoMvp> findAllByRachaId(UUID rachaId);

    List<VotacaoMvp> findAllByVencedorId(UUID vencedorId);
}
