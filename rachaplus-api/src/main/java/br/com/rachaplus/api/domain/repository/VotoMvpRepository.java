package br.com.rachaplus.api.domain.repository;

import br.com.rachaplus.api.domain.VotoMvp;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VotoMvpRepository extends JpaRepository<VotoMvp, UUID> {
    Optional<VotoMvp> findByVotacaoIdAndEleitorId(UUID votacaoId, UUID eleitorId);

    List<VotoMvp> findAllByVotacaoId(UUID votacaoId);

    void deleteAllByCandidatoId(UUID candidatoId);

    void deleteAllByVotacaoId(UUID votacaoId);
}
