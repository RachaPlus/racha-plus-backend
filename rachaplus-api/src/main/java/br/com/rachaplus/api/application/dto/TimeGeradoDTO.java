package br.com.rachaplus.api.application.dto;

import java.util.List;

public record TimeGeradoDTO(
        String nome,
        float mediaNota,
        boolean travado,
        List<JogadorTimeDTO> jogadores
) {
}
