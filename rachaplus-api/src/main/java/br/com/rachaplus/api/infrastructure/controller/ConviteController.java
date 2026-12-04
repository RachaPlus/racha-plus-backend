package br.com.rachaplus.api.infrastructure.controller;

import br.com.rachaplus.api.application.dto.ConviteDetalhesDTO;
import br.com.rachaplus.api.application.dto.ConviteResponseDTO;
import br.com.rachaplus.api.application.dto.RachaMemberResponseDTO;
import br.com.rachaplus.api.application.dto.SolicitacaoEntradaResponseDTO;
import br.com.rachaplus.api.application.dto.SolicitarEntradaDTO;
import br.com.rachaplus.api.application.service.ConviteService;
import br.com.rachaplus.api.domain.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Convites", description = "Endpoints para geração de link de convite, reivindicação de perfil virtual e aprovação pelo Admin")
@RestController
@RequestMapping("/api/v1")
public class ConviteController {

    private final ConviteService conviteService;

    public ConviteController(ConviteService conviteService) {
        this.conviteService = conviteService;
    }

    @Operation(summary = "Gerar ou obter convite", description = "Gera ou retorna o código único de convite do racha (apenas admin)")
    @PostMapping("/rachas/{id}/convite")
    public ResponseEntity<ConviteResponseDTO> gerarConvite(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean regenerar) {
        return ResponseEntity.ok(conviteService.gerarOuObterConvite(id, regenerar, usuarioLogado()));
    }

    @Operation(summary = "Consultar convite", description = "Retorna dados públicos do racha e perfis virtuais disponíveis para reivindicação")
    @GetMapping("/convites/{codigo}")
    public ResponseEntity<ConviteDetalhesDTO> detalharConvite(@PathVariable String codigo) {
        return ResponseEntity.ok(conviteService.obterDetalhesConvite(codigo, usuarioLogado()));
    }

    @Operation(summary = "Solicitar entrada", description = "Solicita reivindicação de perfil virtual ou criação de novo perfil com aprovação do admin")
    @PostMapping("/convites/{codigo}/solicitar")
    public ResponseEntity<SolicitacaoEntradaResponseDTO> solicitarEntrada(
            @PathVariable String codigo,
            @RequestBody SolicitarEntradaDTO dto) {
        var criada = conviteService.solicitarEntrada(codigo, dto, usuarioLogado());
        return ResponseEntity.status(HttpStatus.CREATED).body(criada);
    }

    @Operation(summary = "Listar solicitações pendentes", description = "Lista as solicitações pendentes de entrada no racha (apenas admin)")
    @GetMapping("/rachas/{id}/solicitacoes")
    public ResponseEntity<List<SolicitacaoEntradaResponseDTO>> listarSolicitacoes(@PathVariable UUID id) {
        return ResponseEntity.ok(conviteService.listarSolicitacoesPendentes(id, usuarioLogado()));
    }

    @Operation(summary = "Aprovar solicitação", description = "Aprova reivindicação de perfil ou entrada de novo jogador no racha (apenas admin)")
    @PostMapping("/rachas/{id}/solicitacoes/{solicitacaoId}/aprovar")
    public ResponseEntity<RachaMemberResponseDTO> aprovarSolicitacao(
            @PathVariable UUID id,
            @PathVariable UUID solicitacaoId) {
        return ResponseEntity.ok(conviteService.aprovarSolicitacao(id, solicitacaoId, usuarioLogado()));
    }

    @Operation(summary = "Recusar solicitação", description = "Recusa uma solicitação pendente de entrada no racha (apenas admin)")
    @PostMapping("/rachas/{id}/solicitacoes/{solicitacaoId}/recusar")
    public ResponseEntity<Void> recusarSolicitacao(
            @PathVariable UUID id,
            @PathVariable UUID solicitacaoId) {
        conviteService.recusarSolicitacao(id, solicitacaoId, usuarioLogado());
        return ResponseEntity.noContent().build();
    }

    private Usuario usuarioLogado() {
        return (Usuario) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
