package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.AvaliacaoDTO;
import br.com.rachaplus.api.application.dto.CreateRachaDTO;
import br.com.rachaplus.api.application.dto.CreateRachaMemberDTO;
import br.com.rachaplus.api.application.dto.RachaMemberResponseDTO;
import br.com.rachaplus.api.application.dto.RachaResponseDTO;
import br.com.rachaplus.api.application.dto.UpdateRachaMemberDTO;
import br.com.rachaplus.api.domain.AtributoEsporte;
import br.com.rachaplus.api.domain.Avaliacao;
import br.com.rachaplus.api.domain.Partida;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.SessaoRacha;
import br.com.rachaplus.api.domain.SolicitacaoEntrada;
import br.com.rachaplus.api.domain.TipoAvaliacao;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.VotacaoMvp;
import br.com.rachaplus.api.domain.VotoMvp;
import br.com.rachaplus.api.domain.StatusVotacaoMvp;
import br.com.rachaplus.api.domain.exception.AcessoNegadoException;
import br.com.rachaplus.api.domain.exception.RegraNegocioException;
import br.com.rachaplus.api.domain.repository.AvaliacaoRepository;
import br.com.rachaplus.api.domain.repository.PartidaRepository;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import br.com.rachaplus.api.domain.repository.SessaoRachaRepository;
import br.com.rachaplus.api.domain.repository.SolicitacaoEntradaRepository;
import br.com.rachaplus.api.domain.repository.VotacaoMvpRepository;
import br.com.rachaplus.api.domain.repository.VotoMvpRepository;
import br.com.rachaplus.api.infrastructure.controller.GlobalExceptionHandler;
import br.com.rachaplus.api.infrastructure.controller.RachaController;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RachaServiceTest {

    private final Map<UUID, Racha> rachasStore = new LinkedHashMap<>();
    private final List<RachaMember> membersStore = new ArrayList<>();
    private final List<Avaliacao> avaliacoesStore = new ArrayList<>();
    private final List<Partida> partidasStore = new ArrayList<>();
    private final List<SolicitacaoEntrada> solicitacoesStore = new ArrayList<>();
    private final List<SessaoRacha> sessoesStore = new ArrayList<>();
    private final List<VotacaoMvp> votacoesMvpStore = new ArrayList<>();
    private final List<VotoMvp> votosMvpStore = new ArrayList<>();

    private RachaService rachaService;
    private Validator validator;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        rachasStore.clear();
        membersStore.clear();
        avaliacoesStore.clear();
        partidasStore.clear();
        solicitacoesStore.clear();
        sessoesStore.clear();
        votacoesMvpStore.clear();
        votosMvpStore.clear();

        RachaRepository rachaRepository = (RachaRepository) Proxy.newProxyInstance(
                RachaRepository.class.getClassLoader(),
                new Class<?>[]{RachaRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "save", "saveAndFlush" -> {
                        Racha r = (Racha) args[0];
                        if (r.getId() == null) {
                            r.setId(UUID.randomUUID());
                        }
                        if (r.getDataCriacao() == null) {
                            r.setDataCriacao(LocalDateTime.of(2026, 11, 5, 19, 0, 0));
                        }
                        rachasStore.put(r.getId(), r);
                        yield r;
                    }
                    case "findById" -> Optional.ofNullable(rachasStore.get((UUID) args[0]));
                    case "delete" -> {
                        Racha r = (Racha) args[0];
                        rachasStore.remove(r.getId());
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        RachaMemberRepository rachaMemberRepository = (RachaMemberRepository) Proxy.newProxyInstance(
                RachaMemberRepository.class.getClassLoader(),
                new Class<?>[]{RachaMemberRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "save", "saveAndFlush" -> {
                        RachaMember m = (RachaMember) args[0];
                        if (m.getId() == null) {
                            m.setId(UUID.randomUUID());
                        }
                        membersStore.removeIf(existing -> existing.getId().equals(m.getId()));
                        membersStore.add(m);
                        yield m;
                    }
                    case "findAllByUser" -> {
                        Usuario u = (Usuario) args[0];
                        yield membersStore.stream()
                                .filter(m -> m.getUser() != null && m.getUser().getId().equals(u.getId()))
                                .toList();
                    }
                    case "countByRachaId" -> {
                        UUID rachaId = (UUID) args[0];
                        yield membersStore.stream()
                                .filter(m -> m.getRacha().getId().equals(rachaId))
                                .count();
                    }
                    case "countByRachaIdAndRole" -> {
                        UUID rachaId = (UUID) args[0];
                        RachaRole role = (RachaRole) args[1];
                        yield membersStore.stream()
                                .filter(m -> m.getRacha().getId().equals(rachaId) && m.getRole() == role)
                                .count();
                    }
                    case "findAllByRachaId" -> {
                        UUID rachaId = (UUID) args[0];
                        yield membersStore.stream()
                                .filter(m -> m.getRacha().getId().equals(rachaId))
                                .toList();
                    }
                    case "findById" -> membersStore.stream()
                            .filter(m -> m.getId().equals(args[0]))
                            .findFirst();
                    case "findByRachaIdAndUserId" -> membersStore.stream()
                            .filter(m -> m.getRacha().getId().equals(args[0])
                                    && m.getUser() != null && m.getUser().getId().equals(args[1]))
                            .findFirst();
                    case "existsByRachaIdAndUserId" -> membersStore.stream()
                            .anyMatch(m -> m.getRacha().getId().equals(args[0])
                                    && m.getUser() != null && m.getUser().getId().equals(args[1]));
                    case "delete" -> {
                        RachaMember m = (RachaMember) args[0];
                        membersStore.removeIf(existing -> existing.getId().equals(m.getId()));
                        yield null;
                    }
                    case "deleteAllByRachaId" -> {
                        membersStore.removeIf(m -> m.getRacha().getId().equals(args[0]));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        PartidaRepository partidaRepository = (PartidaRepository) Proxy.newProxyInstance(
                PartidaRepository.class.getClassLoader(),
                new Class<?>[]{PartidaRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "deleteAllByRachaId" -> {
                        partidasStore.removeIf(p -> p.getRacha().getId().equals(args[0]));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        AvaliacaoRepository avaliacaoRepository = (AvaliacaoRepository) Proxy.newProxyInstance(
                AvaliacaoRepository.class.getClassLoader(),
                new Class<?>[]{AvaliacaoRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "save", "saveAndFlush" -> {
                        Avaliacao a = (Avaliacao) args[0];
                        if (a.getId() == null) {
                            a.setId(UUID.randomUUID());
                        }
                        avaliacoesStore.removeIf(existing -> existing.getId().equals(a.getId()));
                        avaliacoesStore.add(a);
                        yield a;
                    }
                    case "findByAvaliadorIdAndAvaliadoId" -> avaliacoesStore.stream()
                            .filter(a -> a.getAvaliador().getId().equals(args[0]) && a.getAvaliado().getId().equals(args[1]))
                            .findFirst();
                    case "findAllByRachaId" -> avaliacoesStore.stream()
                            .filter(a -> a.getRacha().getId().equals(args[0]))
                            .toList();
                    case "findAllByAvaliadoId" -> avaliacoesStore.stream()
                            .filter(a -> a.getAvaliado().getId().equals(args[0]))
                            .toList();
                    case "countByAvaliadoId" -> avaliacoesStore.stream()
                            .filter(a -> a.getAvaliado().getId().equals(args[0]))
                            .count();
                    case "mediaPorAvaliado" -> {
                        OptionalDouble media = avaliacoesStore.stream()
                                .filter(a -> a.getAvaliado().getId().equals(args[0]))
                                .mapToDouble(Avaliacao::getNota)
                                .average();
                        yield media.isPresent() ? media.getAsDouble() : null;
                    }
                    case "deleteAllByAvaliadoId" -> {
                        avaliacoesStore.removeIf(a -> a.getAvaliado().getId().equals(args[0]));
                        yield null;
                    }
                    case "deleteAll" -> {
                        @SuppressWarnings("unchecked")
                        Iterable<Avaliacao> itens = (Iterable<Avaliacao>) args[0];
                        Set<UUID> ids = new HashSet<>();
                        for (Avaliacao a : itens) {
                            ids.add(a.getId());
                        }
                        avaliacoesStore.removeIf(a -> ids.contains(a.getId()));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        VotacaoMvpRepository votacaoMvpRepository = (VotacaoMvpRepository) Proxy.newProxyInstance(
                VotacaoMvpRepository.class.getClassLoader(),
                new Class<?>[]{VotacaoMvpRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findAllByVencedorId" -> votacoesMvpStore.stream()
                            .filter(v -> v.getVencedor() != null && v.getVencedor().getId().equals(args[0]))
                            .toList();
                    case "findAllByRachaId" -> votacoesMvpStore.stream()
                            .filter(v -> v.getRacha().getId().equals(args[0]))
                            .toList();
                    case "deleteAll" -> {
                        @SuppressWarnings("unchecked")
                        Iterable<VotacaoMvp> itens = (Iterable<VotacaoMvp>) args[0];
                        Set<UUID> ids = new HashSet<>();
                        for (VotacaoMvp v : itens) ids.add(v.getId());
                        votacoesMvpStore.removeIf(v -> ids.contains(v.getId()));
                        yield null;
                    }
                    case "save", "saveAndFlush" -> {
                        VotacaoMvp v = (VotacaoMvp) args[0];
                        if (v.getId() == null) v.setId(UUID.randomUUID());
                        votacoesMvpStore.removeIf(existing -> existing.getId().equals(v.getId()));
                        votacoesMvpStore.add(v);
                        yield v;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        VotoMvpRepository votoMvpRepository = (VotoMvpRepository) Proxy.newProxyInstance(
                VotoMvpRepository.class.getClassLoader(),
                new Class<?>[]{VotoMvpRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "deleteAllByCandidatoId" -> {
                        votosMvpStore.removeIf(v -> v.getCandidato() != null && v.getCandidato().getId().equals(args[0]));
                        yield null;
                    }
                    case "deleteAllByVotacaoId" -> {
                        votosMvpStore.removeIf(v -> v.getVotacao() != null && v.getVotacao().getId().equals(args[0]));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        SolicitacaoEntradaRepository solicitacaoEntradaRepository = (SolicitacaoEntradaRepository) Proxy.newProxyInstance(
                SolicitacaoEntradaRepository.class.getClassLoader(),
                new Class<?>[]{SolicitacaoEntradaRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "deleteAllByMembroAlvoId" -> {
                        solicitacoesStore.removeIf(s -> s.getMembroAlvo() != null && s.getMembroAlvo().getId().equals(args[0]));
                        yield null;
                    }
                    case "deleteAllByRachaId" -> {
                        solicitacoesStore.removeIf(s -> s.getRacha().getId().equals(args[0]));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        SessaoRachaRepository sessaoRachaRepository = (SessaoRachaRepository) Proxy.newProxyInstance(
                SessaoRachaRepository.class.getClassLoader(),
                new Class<?>[]{SessaoRachaRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findAllByRachaIdOrderByFinalizadoEmDescCriadoEmDesc" -> sessoesStore.stream()
                            .filter(s -> s.getRacha().getId().equals(args[0]))
                            .toList();
                    case "deleteAll" -> {
                        @SuppressWarnings("unchecked")
                        Iterable<SessaoRacha> itens = (Iterable<SessaoRacha>) args[0];
                        Set<UUID> ids = new HashSet<>();
                        for (SessaoRacha s : itens) ids.add(s.getId());
                        sessoesStore.removeIf(s -> ids.contains(s.getId()));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        AvaliacaoService avaliacaoService = new AvaliacaoService(avaliacaoRepository, rachaMemberRepository);
        rachaService = new RachaService(rachaRepository, rachaMemberRepository, partidaRepository, avaliacaoService,
                solicitacaoEntradaRepository, votacaoMvpRepository, votoMvpRepository, sessaoRachaRepository);
        validator = Validation.buildDefaultValidatorFactory().getValidator();
        mockMvc = MockMvcBuilders
                .standaloneSetup(new RachaController(rachaService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deveValidarCreateRachaDTOAceitandoApenasEsportesPermitidos() {
        assertTrue(validator.validate(new CreateRachaDTO("Pelada de Quinta", "Society às 20h", "FUTEBOL")).isEmpty());
        assertTrue(validator.validate(new CreateRachaDTO("Racha Quadra", null, "BASQUETE")).isEmpty());
        assertTrue(validator.validate(new CreateRachaDTO("Vôlei Sábado", "", "VOLEI")).isEmpty());

        assertFalse(validator.validate(new CreateRachaDTO("", "Desc", "FUTEBOL")).isEmpty());
        assertFalse(validator.validate(new CreateRachaDTO("Pelada", "Desc", "")).isEmpty());
        assertFalse(validator.validate(new CreateRachaDTO("Pelada", "Desc", "TENIS")).isEmpty());
    }

    @Test
    void deveCriarRachaComEsporteEListarComConfirmadosEmPortugues() {
        Usuario owner = new Usuario();
        owner.setId(UUID.randomUUID());
        owner.setUsername("admin_racha");
        owner.setEmail("admin@email.com");
        owner.setSenha("Senha123");

        Racha criado = rachaService.create("Pelada de Quinta", "Society toda quinta às 20h", "FUTEBOL", owner);

        assertEquals("Pelada de Quinta", criado.getNome());
        assertEquals("Society toda quinta às 20h", criado.getDescricao());
        assertEquals("FUTEBOL", criado.getEsporte());

        List<RachaResponseDTO> listagem = rachaService.listarRachasDoUsuario(owner);
        assertEquals(1, listagem.size());

        RachaResponseDTO dto = listagem.getFirst();
        assertEquals(criado.getId(), dto.id());
        assertEquals("Pelada de Quinta", dto.nome());
        assertEquals("Society toda quinta às 20h", dto.descricao());
        assertEquals("FUTEBOL", dto.esporte());
        assertEquals(1L, dto.confirmados());
        assertNotNull(dto.dataCriacao());
    }

    @Test
    void deveAdicionarJogadorAvulsoComRolePlayerESemNullPointerNoDTO() {
        Usuario owner = new Usuario();
        owner.setId(UUID.randomUUID());
        owner.setUsername("admin_racha");

        Racha racha = rachaService.create("Pelada de Quinta", "Society", "FUTEBOL", owner);

        RachaMemberResponseDTO responseDTO = assertDoesNotThrow(() ->
                rachaService.adicionarJogador(racha.getId(), new CreateRachaMemberDTO("Carlos", "ATACANTE", null), owner));

        RachaMember salvo = membersStore.stream()
                .filter(m -> m.getId().equals(responseDTO.id()))
                .findFirst()
                .orElseThrow();
        assertEquals(RachaRole.PLAYER, salvo.getRole());
        assertNull(salvo.getUser());
        assertEquals("Carlos", salvo.getNome());

        assertEquals(racha.getId(), responseDTO.rachaId());
        assertEquals("Pelada de Quinta", responseDTO.nomeRacha());
        assertNull(responseDTO.usuarioId());
        assertEquals("Carlos", responseDTO.nomeJogador());
        assertEquals(Posicao.ATACANTE, responseDTO.posicao());
        assertNull(responseDTO.minhaNota());
        assertEquals(0, responseDTO.totalAvaliacoes());
        assertEquals(RachaRole.PLAYER, responseDTO.papel());
    }

    @Test
    void deveAtenderFluxoHttpDeCriacaoListagemEJogadorAvulsoNoController() throws Exception {
        Usuario owner = new Usuario();
        owner.setId(UUID.randomUUID());
        owner.setUsername("admin_racha");
        owner.setEmail("admin@email.com");
        owner.setSenha("Senha123");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(owner, null, owner.getAuthorities())
        );

        mockMvc.perform(post("/api/v1/rachas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome": "Pelada de Quinta",
                                  "descricao": "Society toda quinta às 20h",
                                  "esporte": "FUTEBOL"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.nome").value("Pelada de Quinta"))
                .andExpect(jsonPath("$.descricao").value("Society toda quinta às 20h"))
                .andExpect(jsonPath("$.esporte").value("FUTEBOL"))
                .andExpect(jsonPath("$.confirmados").value(1));

        UUID rachaId = rachasStore.keySet().iterator().next();

        mockMvc.perform(get("/api/v1/rachas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(rachaId.toString()))
                .andExpect(jsonPath("$[0].nome").value("Pelada de Quinta"))
                .andExpect(jsonPath("$[0].descricao").value("Society toda quinta às 20h"))
                .andExpect(jsonPath("$[0].esporte").value("FUTEBOL"))
                .andExpect(jsonPath("$[0].confirmados").value(1))
                .andExpect(jsonPath("$[0].dataCriacao").exists());

        mockMvc.perform(post("/api/v1/rachas/" + rachaId + "/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome": "Carlos",
                                  "posicao": "ATACANTE"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.rachaId").value(rachaId.toString()))
                .andExpect(jsonPath("$.nomeRacha").value("Pelada de Quinta"))
                .andExpect(jsonPath("$.usuarioId").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.nomeJogador").value("Carlos"))
                .andExpect(jsonPath("$.papel").value("PLAYER"));

        mockMvc.perform(post("/api/v1/rachas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome": "Racha Inválido",
                                  "esporte": "TENIS"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    // ===================== Posições + Rating v1 & v2 =====================

    private Usuario logarAdmin() {
        Usuario admin = new Usuario();
        admin.setId(UUID.randomUUID());
        admin.setUsername("admin_racha");
        admin.setEmail("admin@email.com");
        admin.setSenha("Senha123");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, admin.getAuthorities())
        );
        return admin;
    }

    private UUID idDoJogador(String nome) {
        return membersStore.stream()
                .filter(m -> nome.equals(m.getNome()) && m.getRole() == RachaRole.PLAYER)
                .findFirst()
                .orElseThrow()
                .getId();
    }

    @Test
    void deveRetornar400AoAdicionarGoleiroEmRachaDeVolei() throws Exception {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Vôlei de Sábado", null, "VOLEI", admin);

        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Carlos", "posicao": "GOLEIRO" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].campo").value("posicao"));

        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Carlos", "posicao": "LEVANTADOR" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.posicao").value("LEVANTADOR"));
    }

    @Test
    void deveRegistrarNotaInicialComoAvaliacaoDoAdmin() throws Exception {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Pelada de Quinta", null, "FUTEBOL", admin);

        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Carlos", "posicao": "ATACANTE", "notaInicial": 3.5 }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuarioId").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.nota").value(3.5))
                .andExpect(jsonPath("$.minhaNota").value(3.5))
                .andExpect(jsonPath("$.meuTipoAvaliacao").value("GERAL"))
                .andExpect(jsonPath("$.totalAvaliacoes").value(1));

        mockMvc.perform(get("/api/v1/rachas/" + racha.getId() + "/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nomeJogador == 'Carlos')].nota").value(3.5))
                .andExpect(jsonPath("$[?(@.nomeJogador == 'Carlos')].minhaNota").value(3.5))
                .andExpect(jsonPath("$[?(@.nomeJogador == 'Carlos')].totalAvaliacoes").value(1));

        assertEquals(1, avaliacoesStore.size());
        assertEquals(admin.getId(), avaliacoesStore.getFirst().getAvaliador().getId());
    }

    @Test
    void deveRetornar400ParaNotaInicialForaDoPassoDeMeioPonto() throws Exception {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Pelada de Quinta", null, "FUTEBOL", admin);

        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Carlos", "posicao": "ATACANTE", "notaInicial": 4.3 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].campo").value("notaInicial"));

        assertEquals(1, membersStore.size());
    }

    @Test
    void deveAtualizarAvaliacaoSemDuplicarRegistro() throws Exception {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Pelada de Quinta", null, "FUTEBOL", admin);
        rachaService.adicionarJogador(racha.getId(), new CreateRachaMemberDTO("Carlos", "ATACANTE", 3.5f), admin);
        UUID carlosId = idDoJogador("Carlos");

        mockMvc.perform(put("/api/v1/rachas/" + racha.getId() + "/members/" + carlosId + "/avaliacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nota": 4.5 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota").value(4.5))
                .andExpect(jsonPath("$.minhaNota").value(4.5))
                .andExpect(jsonPath("$.meuTipoAvaliacao").value("GERAL"))
                .andExpect(jsonPath("$.totalAvaliacoes").value(1));

        assertEquals(1, avaliacoesStore.size());
        assertEquals(4.5f, avaliacoesStore.getFirst().getNota());
    }

    @Test
    void deveCalcularAvaliacaoAvancadaERecalcularAoTrocarPosicao() throws Exception {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Basquete de Domingo", null, "BASQUETE", admin);
        rachaService.adicionarJogador(racha.getId(), new CreateRachaMemberDTO("Rafael", "ARMADOR", null), admin);
        UUID rafaelId = idDoJogador("Rafael");

        // Pesos ARMADOR: FIN=0.15, ARR=0.20, CB=0.25, PAS=0.25, DEF=0.10, REB=0.05
        // 4.0*0.15 + 4.5*0.20 + 5.0*0.25 + 4.5*0.25 + 3.5*0.10 + 2.5*0.05 = 4.35 -> 4.4
        mockMvc.perform(put("/api/v1/rachas/" + racha.getId() + "/members/" + rafaelId + "/avaliacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipo": "AVANCADA",
                                  "atributos": {
                                    "FINALIZACAO": 4.0,
                                    "ARREMESSO": 4.5,
                                    "CONTROLE_BOLA": 5.0,
                                    "PASSE": 4.5,
                                    "DEFESA": 3.5,
                                    "REBOTE": 2.5
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota").value(4.4))
                .andExpect(jsonPath("$.minhaNota").value(4.4))
                .andExpect(jsonPath("$.meuTipoAvaliacao").value("AVANCADA"))
                .andExpect(jsonPath("$.meusAtributos.CONTROLE_BOLA").value(5.0))
                .andExpect(jsonPath("$.mediaAtributos.REBOTE").value(2.5))
                .andExpect(jsonPath("$.totalAvaliacoes").value(1));

        // Troca de ARMADOR para PIVO (FIN=0.25, ARR=0.05, CB=0.05, PAS=0.10, DEF=0.25, REB=0.30)
        // 4.0*0.25 + 4.5*0.05 + 5.0*0.05 + 4.5*0.10 + 3.5*0.25 + 2.5*0.30 = 3.55 -> 3.6
        mockMvc.perform(put("/api/v1/rachas/" + racha.getId() + "/members/" + rafaelId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Rafael", "posicao": "PIVO" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posicao").value("PIVO"))
                .andExpect(jsonPath("$.nota").value(3.6))
                .andExpect(jsonPath("$.minhaNota").value(3.6))
                .andExpect(jsonPath("$.meuTipoAvaliacao").value("AVANCADA"))
                .andExpect(jsonPath("$.mediaAtributos.CONTROLE_BOLA").value(5.0));

        // Remoção de jogador com avaliação avançada não pode quebrar e limpa avaliações
        mockMvc.perform(delete("/api/v1/rachas/" + racha.getId() + "/members/" + rafaelId))
                .andExpect(status().isNoContent());
        assertTrue(avaliacoesStore.isEmpty());
    }

    @Test
    void deveRejeitarAtributoDeOutroEsporteEValidarLiberoSemAtaqueBloqueio() throws Exception {
        Usuario admin = logarAdmin();
        Racha basquete = rachaService.create("Basquete", null, "BASQUETE", admin);
        rachaService.adicionarJogador(basquete.getId(), new CreateRachaMemberDTO("Rafael", "ARMADOR", null), admin);
        UUID rafaelId = idDoJogador("Rafael");

        mockMvc.perform(put("/api/v1/rachas/" + basquete.getId() + "/members/" + rafaelId + "/avaliacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipo": "AVANCADA",
                                  "atributos": {
                                    "FINALIZACAO": 4.0,
                                    "ARREMESSO": 4.5,
                                    "CONTROLE_BOLA": 5.0,
                                    "PASSE": 4.5,
                                    "DEFESA": 3.5,
                                    "AGILIDADE": 4.0
                                  }
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].campo").value("atributos"));

        Racha volei = rachaService.create("Vôlei", null, "VOLEI", admin);
        rachaService.adicionarJogador(volei.getId(), new CreateRachaMemberDTO("Ana", "LIBERO", null), admin);
        UUID anaId = idDoJogador("Ana");

        // LIBERO: ATAQUE e BLOQUEIO têm peso 0 e são opcionais
        mockMvc.perform(put("/api/v1/rachas/" + volei.getId() + "/members/" + anaId + "/avaliacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tipo": "AVANCADA",
                                  "atributos": {
                                    "SAQUE": 4.0,
                                    "RECEPCAO": 5.0,
                                    "LEVANTAMENTO": 4.0,
                                    "DEFESA_FUNDO": 4.5
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota").value(4.7));
    }

    @Test
    void deveCombinarAvaliacaoAvancadaEGeralETrocarModoNoUpsert() {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Futebol", null, "FUTEBOL", admin);
        rachaService.adicionarJogador(racha.getId(), new CreateRachaMemberDTO("Carlos", "ATACANTE", null), admin);
        UUID carlosId = idDoJogador("Carlos");

        // Admin dá avaliação avançada (ATACANTE): FIN=5(0.35), PV=4(0.10), CB=4.5(0.20), DEF=2(0.05), FF=4(0.10), AGI=4.5(0.20) = 4.45 -> 4.5
        RachaMemberResponseDTO r1 = rachaService.avaliarJogador(
                racha.getId(),
                carlosId,
                new AvaliacaoDTO(TipoAvaliacao.AVANCADA, null, Map.of(
                        "FINALIZACAO", 5.0f,
                        "PASSE_VISAO", 4.0f,
                        "CONTROLE_BOLA", 4.5f,
                        "DEFESA", 2.0f,
                        "FISICO_FORCA", 4.0f,
                        "AGILIDADE", 4.5f
                )),
                admin
        );
        assertEquals(4.5f, r1.nota());
        assertEquals(TipoAvaliacao.AVANCADA, r1.meuTipoAvaliacao());
        assertEquals(5.0f, r1.mediaAtributos().get(AtributoEsporte.FINALIZACAO));

        // Segundo avaliador dá avaliação GERAL = 3.5 -> média OVR = (4.5 + 3.5)/2 = 4.0, mas mediaAtributos mantém apenas a avançada
        Usuario outro = new Usuario();
        outro.setId(UUID.randomUUID());
        outro.setUsername("outro");
        RachaMember membroOutro = new RachaMember();
        membroOutro.setId(UUID.randomUUID());
        membroOutro.setRacha(racha);
        membroOutro.setUser(outro);
        membroOutro.setRole(RachaRole.PLAYER);
        membersStore.add(membroOutro);

        RachaMemberResponseDTO r2 = rachaService.avaliarJogador(racha.getId(), carlosId, new AvaliacaoDTO(3.5f), outro);
        assertEquals(4.0f, r2.nota());
        assertEquals(TipoAvaliacao.GERAL, r2.meuTipoAvaliacao());
        assertNull(r2.meusAtributos());
        assertEquals(2, r2.totalAvaliacoes());
        assertEquals(5.0f, r2.mediaAtributos().get(AtributoEsporte.FINALIZACAO));

        // Admin altera seu voto de AVANCADA -> GERAL (4.5): limpa meusAtributos e remove do mediaAtributos
        RachaMemberResponseDTO r3 = rachaService.avaliarJogador(racha.getId(), carlosId, new AvaliacaoDTO(4.5f), admin);
        assertEquals(4.0f, r3.nota());
        assertEquals(TipoAvaliacao.GERAL, r3.meuTipoAvaliacao());
        assertNull(r3.meusAtributos());
        assertTrue(r3.mediaAtributos().isEmpty());
    }

    @Test
    void deveCalcularOvrComoMediaDeVariosAvaliadoresArredondada() {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Pelada de Quinta", null, "FUTEBOL", admin);
        rachaService.adicionarJogador(racha.getId(), new CreateRachaMemberDTO("Carlos", "ATACANTE", 4.0f), admin);
        UUID carlosId = idDoJogador("Carlos");

        Usuario outro = new Usuario();
        outro.setId(UUID.randomUUID());
        outro.setUsername("outro");
        RachaMember membroOutro = new RachaMember();
        membroOutro.setId(UUID.randomUUID());
        membroOutro.setRacha(racha);
        membroOutro.setUser(outro);
        membroOutro.setRole(RachaRole.PLAYER);
        membersStore.add(membroOutro);

        RachaMemberResponseDTO r = rachaService.avaliarJogador(racha.getId(), carlosId, 4.5f, outro);

        assertEquals(4.3f, r.nota());
        assertEquals(4.5f, r.minhaNota());
        assertEquals(2, r.totalAvaliacoes());
    }

    @Test
    void deveRetornar400AoAdminAvaliarASiMesmo() throws Exception {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Pelada de Quinta", null, "FUTEBOL", admin);
        UUID adminMemberId = membersStore.getFirst().getId();

        mockMvc.perform(put("/api/v1/rachas/" + racha.getId() + "/members/" + adminMemberId + "/avaliacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nota": 5.0 }
                                """))
                .andExpect(status().isBadRequest());

        assertTrue(avaliacoesStore.isEmpty());
    }

    @Test
    void deveEditarERemoverJogadorApagandoAvaliacoes() throws Exception {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Pelada de Quinta", null, "FUTEBOL", admin);
        rachaService.adicionarJogador(racha.getId(), new CreateRachaMemberDTO("Carlos", "ATACANTE", 3.0f), admin);
        UUID carlosId = idDoJogador("Carlos");

        mockMvc.perform(put("/api/v1/rachas/" + racha.getId() + "/members/" + carlosId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Carlão", "posicao": "zagueiro" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nomeJogador").value("Carlão"))
                .andExpect(jsonPath("$.posicao").value("ZAGUEIRO"))
                .andExpect(jsonPath("$.minhaNota").value(3.0));

        mockMvc.perform(delete("/api/v1/rachas/" + racha.getId() + "/members/" + carlosId))
                .andExpect(status().isNoContent());

        assertTrue(membersStore.stream().noneMatch(m -> m.getId().equals(carlosId)));
        assertTrue(avaliacoesStore.isEmpty());

        UUID adminMemberId = membersStore.getFirst().getId();
        mockMvc.perform(delete("/api/v1/rachas/" + racha.getId() + "/members/" + adminMemberId))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveDetalharRachaApenasParaMembros() throws Exception {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Pelada de Quinta", "Society", "FUTEBOL", admin);

        mockMvc.perform(get("/api/v1/rachas/" + racha.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Pelada de Quinta"))
                .andExpect(jsonPath("$.esporte").value("FUTEBOL"))
                .andExpect(jsonPath("$.confirmados").value(1));

        mockMvc.perform(get("/api/v1/rachas/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());

        Usuario intruso = new Usuario();
        intruso.setId(UUID.randomUUID());
        intruso.setUsername("intruso");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(intruso, null, intruso.getAuthorities())
        );

        mockMvc.perform(get("/api/v1/rachas/" + racha.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    void naoDeveExporDetalhesInternosOuSqlEmErroInesperado() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        var response = handler.tratarErroInesperado(
                new RuntimeException("ERROR: null value in column \"nome\" of relation \"usuarios\" $2a$10$hashSecreto")
        );

        assertEquals(500, response.getStatusCode().value());
        assertEquals("Erro interno no servidor. Tente novamente mais tarde.", response.getBody());
        assertFalse(response.getBody().contains("usuarios"));
        assertFalse(response.getBody().contains("$2a$10$"));
    }

    @Test
    void devePermitirUsuarioVinculadoAlterarPropriaPosicaoSemNomeERecalcularOvrEBloquearTerceiros() {
        Usuario admin = logarAdmin();
        Racha futebol = rachaService.create("Futebol", null, "FUTEBOL", admin);

        Usuario jogadorUser = new Usuario();
        jogadorUser.setId(UUID.randomUUID());
        jogadorUser.setUsername("lucas_99");

        RachaMember jogadorVinculado = new RachaMember();
        jogadorVinculado.setId(UUID.randomUUID());
        jogadorVinculado.setRacha(futebol);
        jogadorVinculado.setUser(jogadorUser);
        jogadorVinculado.setNome("lucas_99");
        jogadorVinculado.setRole(RachaRole.PLAYER);
        jogadorVinculado.setPosicao(Posicao.ATACANTE);
        jogadorVinculado.setRachaRating(0.0f);
        membersStore.add(jogadorVinculado);

        rachaService.adicionarJogador(futebol.getId(), new CreateRachaMemberDTO("Carlos", "ZAGUEIRO", 3.0f), admin);
        UUID carlosId = idDoJogador("Carlos");

        // Admin dá avaliação avançada alta em FINALIZACAO e baixa em DEFESA para ATACANTE -> OVR cai ao virar ZAGUEIRO
        RachaMemberResponseDTO avInicial = rachaService.avaliarJogador(
                futebol.getId(),
                jogadorVinculado.getId(),
                new AvaliacaoDTO(TipoAvaliacao.AVANCADA, null, Map.of(
                        "FINALIZACAO", 5.0f,
                        "PASSE_VISAO", 3.0f,
                        "CONTROLE_BOLA", 4.0f,
                        "DEFESA", 1.0f,
                        "FISICO_FORCA", 3.0f,
                        "AGILIDADE", 4.0f
                )),
                admin
        );
        float ovrComoAtacante = avInicial.nota();

        // Próprio usuário altera sua posição sem enviar nome -> permitido, mantém username e recalcula OVR
        RachaMemberResponseDTO atualizado = rachaService.atualizarJogador(
                futebol.getId(),
                jogadorVinculado.getId(),
                new UpdateRachaMemberDTO("ZAGUEIRO"),
                jogadorUser
        );
        assertEquals("lucas_99", atualizado.nomeJogador());
        assertEquals(Posicao.ZAGUEIRO, atualizado.posicao());
        assertTrue(atualizado.nota() < ovrComoAtacante,
                "OVR deveria cair ao trocar ATACANTE para ZAGUEIRO com DEFESA=1.0");

        // Membro comum não pode editar outro jogador -> 403
        assertThrows(AcessoNegadoException.class, () -> rachaService.atualizarJogador(
                futebol.getId(),
                carlosId,
                new UpdateRachaMemberDTO("Carlão", "MEIO_CAMPISTA"),
                jogadorUser
        ));

        // Admin editando perfil virtual com nome em branco -> 400
        assertThrows(RegraNegocioException.class, () -> rachaService.atualizarJogador(
                futebol.getId(),
                carlosId,
                new UpdateRachaMemberDTO("   ", "ATACANTE"),
                admin
        ));
    }

    @Test
    void deveLimparVotosEDesvincularVencedorDeMvpAoRemoverJogador() {
        Usuario admin = logarAdmin();
        Racha racha = rachaService.create("Futebol", null, "FUTEBOL", admin);
        rachaService.adicionarJogador(racha.getId(), new CreateRachaMemberDTO("Convidado", "ATACANTE", 4.5f), admin);
        UUID convidadoId = idDoJogador("Convidado");
        RachaMember convidado = membersStore.stream().filter(m -> m.getId().equals(convidadoId)).findFirst().orElseThrow();

        VotacaoMvp votacao = new VotacaoMvp();
        votacao.setId(UUID.randomUUID());
        votacao.setRacha(racha);
        votacao.setAbertaPor(admin);
        votacao.setStatus(StatusVotacaoMvp.ENCERRADA);
        votacao.setVencedor(convidado);
        votacao.setVencedorNome("Convidado");
        votacao.setVencedorVotos(3);
        votacao.setVencedorNota(4.5f);
        votacoesMvpStore.add(votacao);

        VotoMvp voto = new VotoMvp();
        voto.setId(UUID.randomUUID());
        voto.setVotacao(votacao);
        voto.setEleitor(admin);
        voto.setCandidato(convidado);
        votosMvpStore.add(voto);

        rachaService.removerJogador(racha.getId(), convidadoId, admin);

        assertTrue(membersStore.stream().noneMatch(m -> m.getId().equals(convidadoId)));
        assertTrue(votosMvpStore.isEmpty());
        assertNull(votacao.getVencedor());
        assertEquals("Convidado", votacao.getVencedorNome());
    }

    @Test
    void deveEditarRachaGerenciarMultiplosAdminsEExcluirTodasDependenciasViaHttp() throws Exception {
        Usuario adminOriginal = logarAdmin();
        Racha racha = rachaService.create("Pelada Antiga", "Descrição antiga", "FUTEBOL", adminOriginal);
        RachaMember adminOriginalMember = membersStore.stream()
                .filter(m -> m.getUser() != null && m.getUser().getId().equals(adminOriginal.getId()))
                .findFirst().orElseThrow();

        // Perfil virtual (sem conta)
        rachaService.adicionarJogador(racha.getId(), new CreateRachaMemberDTO("Avulso", "GOLEIRO", 4.0f), adminOriginal);
        UUID avulsoId = idDoJogador("Avulso");

        // Membro com conta vinculada (PLAYER)
        Usuario outroUser = new Usuario();
        outroUser.setId(UUID.randomUUID());
        outroUser.setUsername("lucas_adm");
        RachaMember lucasMember = new RachaMember();
        lucasMember.setId(UUID.randomUUID());
        lucasMember.setRacha(racha);
        lucasMember.setUser(outroUser);
        lucasMember.setNome("lucas_adm");
        lucasMember.setRole(RachaRole.PLAYER);
        lucasMember.setPosicao(Posicao.ATACANTE);
        lucasMember.setRachaRating(4.2f);
        membersStore.add(lucasMember);

        // 1. Não pode rebaixar o último ADMIN -> 400
        mockMvc.perform(patch("/api/v1/rachas/" + racha.getId() + "/members/" + adminOriginalMember.getId() + "/papel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "papel": "PLAYER" }
                                """))
                .andExpect(status().isBadRequest());

        // 2. Não pode promover perfil virtual a ADMIN -> 400
        mockMvc.perform(patch("/api/v1/rachas/" + racha.getId() + "/members/" + avulsoId + "/papel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "papel": "ADMIN" }
                                """))
                .andExpect(status().isBadRequest());

        // 3. Jogador comum não edita racha, não altera papel e não exclui racha -> 403
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(outroUser, null, outroUser.getAuthorities())
        );
        mockMvc.perform(put("/api/v1/rachas/" + racha.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Hack", "descricao": "Desc" }
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/rachas/" + racha.getId() + "/members/" + adminOriginalMember.getId() + "/papel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "papel": "PLAYER" }
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/rachas/" + racha.getId()))
                .andExpect(status().isForbidden());

        // 4. Admin promove Lucas para ADMIN -> 200 e chamada idempotente -> 200
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(adminOriginal, null, adminOriginal.getAuthorities())
        );
        mockMvc.perform(patch("/api/v1/rachas/" + racha.getId() + "/members/" + lucasMember.getId() + "/papel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "papel": "ADMIN" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papel").value("ADMIN"));

        mockMvc.perform(patch("/api/v1/rachas/" + racha.getId() + "/members/" + lucasMember.getId() + "/papel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "papel": "ADMIN" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papel").value("ADMIN"));

        // 5. Novo ADMIN (Lucas) edita nome e descrição mantendo esporte FUTEBOL -> 200 (e nome em branco -> 400)
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(outroUser, null, outroUser.getAuthorities())
        );
        mockMvc.perform(put("/api/v1/rachas/" + racha.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "   ", "descricao": "Desc" }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/rachas/" + racha.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Pelada Renovada", "descricao": "Toda quinta às 20h" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Pelada Renovada"))
                .andExpect(jsonPath("$.descricao").value("Toda quinta às 20h"))
                .andExpect(jsonPath("$.esporte").value("FUTEBOL"));

        // 6. Agora há 2 admins -> Lucas pode rebaixar adminOriginal para PLAYER -> 200
        mockMvc.perform(patch("/api/v1/rachas/" + racha.getId() + "/members/" + adminOriginalMember.getId() + "/papel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "papel": "PLAYER" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papel").value("PLAYER"));

        // 7. Popula tabelas filhas (MVP, Sessão, Solicitação, Partida) e exclui o racha -> 204 e tudo limpo
        VotacaoMvp vot = new VotacaoMvp();
        vot.setId(UUID.randomUUID());
        vot.setRacha(racha);
        vot.setAbertaPor(outroUser);
        votacoesMvpStore.add(vot);

        VotoMvp voto = new VotoMvp();
        voto.setId(UUID.randomUUID());
        voto.setVotacao(vot);
        voto.setEleitor(outroUser);
        voto.setCandidato(lucasMember);
        votosMvpStore.add(voto);

        SessaoRacha sessao = new SessaoRacha();
        sessao.setId(UUID.randomUUID());
        sessao.setRacha(racha);
        sessoesStore.add(sessao);

        SolicitacaoEntrada sol = new SolicitacaoEntrada();
        sol.setId(UUID.randomUUID());
        sol.setRacha(racha);
        solicitacoesStore.add(sol);

        Partida partida = new Partida();
        partida.setId(UUID.randomUUID());
        partida.setRacha(racha);
        partidasStore.add(partida);

        mockMvc.perform(delete("/api/v1/rachas/" + racha.getId()))
                .andExpect(status().isNoContent());

        assertTrue(rachasStore.isEmpty());
        assertTrue(membersStore.isEmpty());
        assertTrue(avaliacoesStore.isEmpty());
        assertTrue(votosMvpStore.isEmpty());
        assertTrue(votacoesMvpStore.isEmpty());
        assertTrue(sessoesStore.isEmpty());
        assertTrue(solicitacoesStore.isEmpty());
        assertTrue(partidasStore.isEmpty());
    }
}
