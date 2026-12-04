package br.com.rachaplus.api.domain.repository;

import br.com.rachaplus.api.domain.SessaoRacha;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SessaoRachaRepository extends JpaRepository<SessaoRacha, UUID> {
    List<SessaoRacha> findAllByRachaIdOrderByFinalizadoEmDescCriadoEmDesc(UUID rachaId);

    Optional<SessaoRacha> findByIdAndRachaId(UUID id, UUID rachaId);
}
