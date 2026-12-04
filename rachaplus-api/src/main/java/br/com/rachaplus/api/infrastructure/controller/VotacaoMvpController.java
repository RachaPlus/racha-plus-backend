package br.com.rachaplus.api.infrastructure.controller;

import br.com.rachaplus.api.application.dto.AbrirVotacaoMvpDTO;
import br.com.rachaplus.api.application.dto.EstadoVotacaoMvpResponseDTO;
import br.com.rachaplus.api.application.dto.RankingMvpItemDTO;
import br.com.rachaplus.api.application.dto.RegistrarVotoMvpDTO;
import br.com.rachaplus.api.application.dto.VotacaoMvpResponseDTO;
import br.com.rachaplus.api.application.service.VotacaoMvpService;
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

@Tag(name = "Votação de MVP", description = "Endpoints para votação de MVP e ranking de MVPs do racha")
@RestController
@RequestMapping("/api/v1/rachas/{id}/mvp")
public class VotacaoMvpController {

    private final VotacaoMvpService votacaoMvpService;

    public VotacaoMvpController(VotacaoMvpService votacaoMvpService) {
        this.votacaoMvpService = votacaoMvpService;
    }

    @Operation(summary = "Abrir votação de MVP", description = "Abre uma nova votação de MVP para o racha (apenas admin)")
    @PostMapping("/votacoes")
    public ResponseEntity<VotacaoMvpResponseDTO> abrirVotacao(
            @PathVariable UUID id,
            @RequestBody(required = false) AbrirVotacaoMvpDTO dto,
            UriComponentsBuilder uriBuilder) {
        var user = usuarioLogado();
        VotacaoMvpResponseDTO response = votacaoMvpService.abrirVotacao(id, dto, user);
        var uri = uriBuilder.path("/api/v1/rachas/{id}/mvp/votacoes/{votacaoId}")
                .buildAndExpand(id, response.id()).toUri();
        return ResponseEntity.created(uri).body(response);
    }

    @Operation(summary = "Consultar estado atual de MVP", description = "Retorna a votação aberta (se houver) e a última votação encerrada para membros do racha")
    @GetMapping("/atual")
    public ResponseEntity<EstadoVotacaoMvpResponseDTO> obterEstadoAtual(@PathVariable UUID id) {
        var user = usuarioLogado();
        return ResponseEntity.ok(votacaoMvpService.obterEstadoAtual(id, user));
    }

    @Operation(summary = "Registrar ou alterar voto de MVP", description = "Registra ou atualiza o voto do membro autenticado na votação aberta (auto-voto permitido)")
    @PutMapping("/votacoes/{votacaoId}/voto")
    public ResponseEntity<VotacaoMvpResponseDTO> registrarVoto(
            @PathVariable UUID id,
            @PathVariable UUID votacaoId,
            @RequestBody @Valid RegistrarVotoMvpDTO dto) {
        var user = usuarioLogado();
        return ResponseEntity.ok(votacaoMvpService.registrarVoto(id, votacaoId, dto, user));
    }

    @Operation(summary = "Encerrar votação de MVP", description = "Encerra a votação em aberto, apura os votos com desempate por maior OVR e persiste o vencedor (apenas admin)")
    @PostMapping("/votacoes/{votacaoId}/encerrar")
    public ResponseEntity<VotacaoMvpResponseDTO> encerrarVotacao(
            @PathVariable UUID id,
            @PathVariable UUID votacaoId) {
        var user = usuarioLogado();
        return ResponseEntity.ok(votacaoMvpService.encerrarVotacao(id, votacaoId, user));
    }

    @Operation(summary = "Consultar ranking de MVPs", description = "Lista os jogadores do racha ordenados por quantidade de títulos de MVP e OVR")
    @GetMapping("/ranking")
    public ResponseEntity<List<RankingMvpItemDTO>> obterRanking(@PathVariable UUID id) {
        var user = usuarioLogado();
        return ResponseEntity.ok(votacaoMvpService.obterRanking(id, user));
    }

    private Usuario usuarioLogado() {
        return (Usuario) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
