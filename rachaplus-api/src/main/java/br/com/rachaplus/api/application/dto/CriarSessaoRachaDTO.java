package br.com.rachaplus.api.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CriarSessaoRachaDTO(
        @NotBlank(message = "O formato do racha é obrigatório")
        String formato,
        LocalDateTime iniciadoEm,
        LocalDateTime finalizadoEm,
        Integer totalJogadores,
        List<JogadorPartidaSnapshotDTO> jogadoresPresentes,
        List<CriarPartidaSessaoDTO> partidas
) {}
