package br.com.rachaplus.api.domain.repository;

import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RachaMemberRepository extends JpaRepository<RachaMember, UUID> {
    List<RachaMember> findAllByUser(Usuario user);

    List<RachaMember> findAllByRachaId(UUID rachaId);

    long countByRachaId(UUID rachaId);

    long countByRachaIdAndRole(UUID rachaId, RachaRole role);

    boolean existsByRachaIdAndUserId(UUID rachaId, UUID userId);

    Optional<RachaMember> findByRachaIdAndUserId(UUID rachaId, UUID userId);

    List<RachaMember> findAllByUserAndRole(Usuario user, RachaRole role);

    void deleteAllByRachaId(UUID rachaId);
}
