package br.com.rachaplus.api.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RegistrarVotoMvpDTO(
        @NotNull(message = "Informe o jogador candidato")
        UUID candidatoMemberId
) {}
