package br.com.rachaplus.api.infrastructure.controller;

import br.com.rachaplus.api.application.dto.CriarSessaoRachaDTO;
import br.com.rachaplus.api.application.dto.SessaoRachaResponseDTO;
import br.com.rachaplus.api.application.service.SessaoRachaService;
import br.com.rachaplus.api.domain.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.UUID;

@Tag(name = "Sessões de Racha", description = "Endpoints para registro, histórico e remoção de sessões de racha finalizadas")
@RestController
@RequestMapping("/api/v1/rachas/{id}/sessoes")
public class SessaoRachaController {

    private final SessaoRachaService sessaoRachaService;

    public SessaoRachaController(SessaoRachaService sessaoRachaService) {
        this.sessaoRachaService = sessaoRachaService;
    }

    @Operation(summary = "Salvar sessão finalizada", description = "Persiste uma sessão de racha no histórico (com ou sem partidas registradas) para todos os membros visualizarem")
    @PostMapping
    public ResponseEntity<SessaoRachaResponseDTO> salvar(
            @PathVariable UUID id,
            @RequestBody @Valid CriarSessaoRachaDTO dto,
            UriComponentsBuilder uriBuilder) {
        var user = usuarioLogado();
        SessaoRachaResponseDTO response = sessaoRachaService.salvarSessao(id, dto, user);
        var uri = uriBuilder.path("/api/v1/rachas/{id}/sessoes/{sessaoId}")
                .buildAndExpand(id, response.id()).toUri();
        return ResponseEntity.created(uri).body(response);
    }

    @Operation(summary = "Listar histórico de sessões", description = "Lista todas as sessões finalizadas do racha em ordem decrescente para qualquer membro")
    @GetMapping
    public ResponseEntity<List<SessaoRachaResponseDTO>> listar(@PathVariable UUID id) {
        var user = usuarioLogado();
        return ResponseEntity.ok(sessaoRachaService.listarSessoes(id, user));
    }

    @Operation(summary = "Excluir sessão", description = "Remove uma sessão do histórico (permitido apenas para o admin do racha ou para quem a registrou)")
    @DeleteMapping("/{sessaoId}")
    public ResponseEntity<Void> excluir(@PathVariable UUID id, @PathVariable UUID sessaoId) {
        var user = usuarioLogado();
        sessaoRachaService.excluirSessao(id, sessaoId, user);
        return ResponseEntity.noContent().build();
    }

    private Usuario usuarioLogado() {
        return (Usuario) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
