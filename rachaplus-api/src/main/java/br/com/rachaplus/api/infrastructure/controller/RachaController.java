package br.com.rachaplus.api.infrastructure.controller;

import br.com.rachaplus.api.application.dto.AvaliacaoDTO;
import br.com.rachaplus.api.application.dto.CreateRachaDTO;
import br.com.rachaplus.api.application.dto.CreateRachaMemberDTO;
import br.com.rachaplus.api.application.dto.RachaMemberResponseDTO;
import br.com.rachaplus.api.application.dto.RachaResponseDTO;
import br.com.rachaplus.api.application.dto.UpdateMemberRoleDTO;
import br.com.rachaplus.api.application.dto.UpdateRachaDTO;
import br.com.rachaplus.api.application.dto.UpdateRachaMemberDTO;
import br.com.rachaplus.api.application.service.RachaService;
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

@Tag(name = "Rachas", description = "Endpoints para criação, gestão e consulta de grupos de partida (Rachas)")
@RestController
@RequestMapping("/api/v1/rachas")
public class RachaController {

    private final RachaService rachaService;

    public RachaController(RachaService rachaService) {
        this.rachaService = rachaService;
    }

    @Operation(summary = "Criar Racha", description = "Cria um novo grupo de racha vinculando o usuário autenticado como organizador")
    @PostMapping
    public ResponseEntity<RachaResponseDTO> create(@RequestBody @Valid CreateRachaDTO newRachaData, UriComponentsBuilder uriBuilder) {
        var user = (Usuario) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        var racha = (newRachaData.data() == null && newRachaData.horario() == null)
                ? rachaService.create(
                        newRachaData.nome(),
                        newRachaData.descricao(),
                        newRachaData.esporte(),
                        user
                )
                : rachaService.create(
                        newRachaData.nome(),
                        newRachaData.descricao(),
                        newRachaData.esporte(),
                        newRachaData.data(),
                        newRachaData.horario(),
                        user
                );
        var confirmados = rachaService.contarMembros(racha.getId());

        var uri = uriBuilder.path("/api/v1/rachas/{id}").buildAndExpand(racha.getId()).toUri();
        return ResponseEntity.created(uri).body(new RachaResponseDTO(racha, confirmados));
    }

    @Operation(summary = "Listar meus Rachas", description = "Lista todos os rachas em que o usuário autenticado é membro ou organizador")
    @GetMapping
    public ResponseEntity<List<RachaResponseDTO>> listMyRachas() {
        var user = (Usuario) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        var response = rachaService.listarRachasDoUsuario(user);

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Detalhar Racha", description = "Retorna os dados de um racha. O usuário autenticado precisa ser membro")
    @GetMapping("/{id}")
    public ResponseEntity<RachaResponseDTO> detail(@PathVariable UUID id) {
        var user = usuarioLogado();
        return ResponseEntity.ok(rachaService.buscarRacha(id, user));
    }

    @Operation(summary = "Editar Racha", description = "Atualiza nome e descrição de um racha (apenas admin)")
    @PutMapping("/{id}")
    public ResponseEntity<RachaResponseDTO> update(
            @PathVariable UUID id,
            @RequestBody @Valid UpdateRachaDTO dto) {
        var user = usuarioLogado();
        return ResponseEntity.ok(rachaService.atualizarRacha(id, dto, user));
    }

    @Operation(summary = "Excluir Racha", description = "Remove definitivamente o racha e todos os seus dados vinculados (apenas admin)")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        var user = usuarioLogado();
        rachaService.excluirRacha(id, user);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Listar membros do Racha", description = "Lista os membros do racha com OVR (nota), minhaNota e totalAvaliacoes")
    @GetMapping("/{id}/members")
    public ResponseEntity<List<RachaMemberResponseDTO>> listMembers(@PathVariable UUID id) {
        var user = usuarioLogado();
        return ResponseEntity.ok(rachaService.listMembers(id, user));
    }

    @Operation(summary = "Adicionar jogador", description = "Adiciona um jogador avulso com posição do esporte do racha e nota inicial opcional (apenas admin)")
    @PostMapping("/{id}/members")
    public ResponseEntity<RachaMemberResponseDTO> addMember(
            @PathVariable UUID id,
            @RequestBody @Valid CreateRachaMemberDTO newMemberData,
            UriComponentsBuilder uriBuilder) {
        var user = usuarioLogado();
        var savedMember = rachaService.adicionarJogador(id, newMemberData, user);

        var uri = uriBuilder.path("/api/v1/rachas/{id}/members/{memberId}")
                .buildAndExpand(id, savedMember.id()).toUri();

        return ResponseEntity.created(uri).body(savedMember);
    }

    @Operation(summary = "Editar jogador", description = "Atualiza nome e posição de um jogador (admin) ou a própria posição oficial do usuário vinculado")
    @PutMapping("/{id}/members/{memberId}")
    public ResponseEntity<RachaMemberResponseDTO> updateMember(
            @PathVariable UUID id,
            @PathVariable UUID memberId,
            @RequestBody @Valid UpdateRachaMemberDTO dto) {
        var user = usuarioLogado();
        return ResponseEntity.ok(rachaService.atualizarJogador(id, memberId, dto, user));
    }

    @Operation(summary = "Remover jogador", description = "Remove um jogador do racha e as avaliações que ele recebeu (apenas admin)")
    @DeleteMapping("/{id}/members/{memberId}")
    public ResponseEntity<Void> removeMember(@PathVariable UUID id, @PathVariable UUID memberId) {
        var user = usuarioLogado();
        rachaService.removerJogador(id, memberId, user);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Alterar papel do membro", description = "Promove um membro com conta vinculada para ADMIN ou rebaixa para PLAYER (apenas admin)")
    @PatchMapping("/{id}/members/{memberId}/papel")
    public ResponseEntity<RachaMemberResponseDTO> updateMemberRole(
            @PathVariable UUID id,
            @PathVariable UUID memberId,
            @RequestBody @Valid UpdateMemberRoleDTO dto) {
        var user = usuarioLogado();
        return ResponseEntity.ok(rachaService.alterarPapelMembro(id, memberId, dto, user));
    }

    @Operation(summary = "Avaliar jogador", description = "Cria ou atualiza a avaliação (GERAL ou AVANCADA por atributos) do usuário logado para o jogador e recalcula o OVR")
    @PutMapping("/{id}/members/{memberId}/avaliacao")
    public ResponseEntity<RachaMemberResponseDTO> rateMember(
            @PathVariable UUID id,
            @PathVariable UUID memberId,
            @RequestBody @Valid AvaliacaoDTO dto) {
        var user = usuarioLogado();
        return ResponseEntity.ok(rachaService.avaliarJogador(id, memberId, dto, user));
    }

    private Usuario usuarioLogado() {
        return (Usuario) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
