package br.com.rachaplus.api.application.dto;

import br.com.rachaplus.api.domain.PrioridadeEquilibrio;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EquilibrarTimesRequestDTO(
        @JsonAlias({"memberIds", "membrosIds", "jogadoresIds", "playerIds"})
        List<UUID> jogadoresConfirmadosIds,

        @JsonAlias({"tamanhoTime", "playersPerTeam"})
        Integer jogadoresPorTime,

        List<List<UUID>> timesTravados,

        Map<UUID, Integer> partidasJogadas,

        PrioridadeEquilibrio prioridadeEquilibrio,

        Map<UUID, String> posicoesTemporarias
) {
    public EquilibrarTimesRequestDTO(List<UUID> jogadoresConfirmadosIds, Integer jogadoresPorTime) {
        this(jogadoresConfirmadosIds, jogadoresPorTime, null, null, null, null);
    }

    public EquilibrarTimesRequestDTO(
            List<UUID> jogadoresConfirmadosIds,
            Integer jogadoresPorTime,
            List<List<UUID>> timesTravados,
            Map<UUID, Integer> partidasJogadas
    ) {
        this(jogadoresConfirmadosIds, jogadoresPorTime, timesTravados, partidasJogadas, null, null);
    }

    public EquilibrarTimesRequestDTO(
            List<UUID> jogadoresConfirmadosIds,
            Integer jogadoresPorTime,
            List<List<UUID>> timesTravados,
            Map<UUID, Integer> partidasJogadas,
            PrioridadeEquilibrio prioridadeEquilibrio
    ) {
        this(jogadoresConfirmadosIds, jogadoresPorTime, timesTravados, partidasJogadas, prioridadeEquilibrio, null);
    }
}
