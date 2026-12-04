package br.com.rachaplus.api.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UpdateMemberRoleDTO(
        @NotBlank(message = "O papel do membro é obrigatório")
        String papel
) {}
