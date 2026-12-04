package br.com.rachaplus.api.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UpdateRachaDTO(
        @NotBlank(message = "O nome do racha é obrigatório")
        String nome,

        String descricao
) {}
