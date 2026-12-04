package br.com.rachaplus.api.infrastructure.controller;

import br.com.rachaplus.api.application.service.VotacaoMvpService;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.VotacaoMvp;
import br.com.rachaplus.api.domain.VotoMvp;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import br.com.rachaplus.api.domain.repository.VotacaoMvpRepository;
import br.com.rachaplus.api.domain.repository.VotoMvpRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VotacaoMvpControllerTest {

    private final Map<UUID, Racha> rachasStore = new LinkedHashMap<>();
    private final List<RachaMember> membersStore = new ArrayList<>();
    private final List<VotacaoMvp> votacoesStore = new ArrayList<>();
    private final List<VotoMvp> votosStore = new ArrayList<>();

    private MockMvc mockMvc;
    private Usuario admin;
    private Usuario membro;
    private Usuario intruso;
    private Racha racha;
    private RachaMember memberAdmin;
    private RachaMember memberComum;

    @BeforeEach
    void setUp() {
        rachasStore.clear();
        membersStore.clear();
        votacoesStore.clear();
        votosStore.clear();

        RachaRepository rachaRepository = (RachaRepository) Proxy.newProxyInstance(
                RachaRepository.class.getClassLoader(),
                new Class<?>[]{RachaRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> Optional.ofNullable(rachasStore.get((UUID) args[0]));
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        RachaMemberRepository rachaMemberRepository = (RachaMemberRepository) Proxy.newProxyInstance(
                RachaMemberRepository.class.getClassLoader(),
                new Class<?>[]{RachaMemberRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> membersStore.stream()
                            .filter(m -> m.getId().equals(args[0]))
                            .findFirst();
                    case "findAllByRachaId" -> membersStore.stream()
                            .filter(m -> m.getRacha().getId().equals(args[0]))
                            .toList();
                    case "findByRachaIdAndUserId" -> membersStore.stream()
                            .filter(m -> m.getRacha().getId().equals(args[0])
                                    && m.getUser() != null && m.getUser().getId().equals(args[1]))
                            .findFirst();
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        VotacaoMvpRepository votacaoRepo = (VotacaoMvpRepository) Proxy.newProxyInstance(
                VotacaoMvpRepository.class.getClassLoader(),
                new Class<?>[]{VotacaoMvpRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "save", "saveAndFlush" -> {
                        VotacaoMvp v = (VotacaoMvp) args[0];
                        if (v.getId() == null) v.setId(UUID.randomUUID());
                        if (v.getAbertaEm() == null) v.setAbertaEm(LocalDateTime.now());
                        votacoesStore.removeIf(existing -> existing.getId().equals(v.getId()));
                        votacoesStore.add(v);
                        yield v;
                    }
                    case "existsByRachaIdAndStatus" -> votacoesStore.stream()
                            .anyMatch(v -> v.getRacha().getId().equals(args[0]) && v.getStatus() == args[1]);
                    case "findByIdAndRachaId" -> votacoesStore.stream()
                            .filter(v -> v.getId().equals(args[0]) && v.getRacha().getId().equals(args[1]))
                            .findFirst();
                    case "findFirstByRachaIdAndStatusOrderByAbertaEmDesc" -> votacoesStore.stream()
                            .filter(v -> v.getRacha().getId().equals(args[0]) && v.getStatus() == args[1])
                            .max(Comparator.comparing(VotacaoMvp::getAbertaEm));
                    case "findFirstByRachaIdAndStatusOrderByEncerradaEmDesc" -> votacoesStore.stream()
                            .filter(v -> v.getRacha().getId().equals(args[0]) && v.getStatus() == args[1])
                            .filter(v -> v.getEncerradaEm() != null)
                            .max(Comparator.comparing(VotacaoMvp::getEncerradaEm));
                    case "findAllByRachaIdAndStatus" -> votacoesStore.stream()
                            .filter(v -> v.getRacha().getId().equals(args[0]) && v.getStatus() == args[1])
                            .toList();
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        VotoMvpRepository votoRepo = (VotoMvpRepository) Proxy.newProxyInstance(
                VotoMvpRepository.class.getClassLoader(),
                new Class<?>[]{VotoMvpRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "save", "saveAndFlush" -> {
                        VotoMvp v = (VotoMvp) args[0];
                        if (v.getId() == null) v.setId(UUID.randomUUID());
                        if (v.getCriadoEm() == null) v.setCriadoEm(LocalDateTime.now());
                        votosStore.removeIf(existing -> existing.getId().equals(v.getId()));
                        votosStore.add(v);
                        yield v;
                    }
                    case "findByVotacaoIdAndEleitorId" -> votosStore.stream()
                            .filter(v -> v.getVotacao().getId().equals(args[0]) && v.getEleitor().getId().equals(args[1]))
                            .findFirst();
                    case "findAllByVotacaoId" -> votosStore.stream()
                            .filter(v -> v.getVotacao().getId().equals(args[0]))
                            .toList();
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        VotacaoMvpService service = new VotacaoMvpService(rachaRepository, rachaMemberRepository, votacaoRepo, votoRepo);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new VotacaoMvpController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        admin = criarUsuario("admin");
        membro = criarUsuario("carlos");
        intruso = criarUsuario("intruso");

        racha = new Racha();
        racha.setId(UUID.randomUUID());
        racha.setNome("Basquete Domingo");
        racha.setEsporte("BASQUETE");
        rachasStore.put(racha.getId(), racha);

        memberAdmin = addMembro(admin, "admin", RachaRole.ADMIN, Posicao.ARMADOR, 4.0f);
        memberComum = addMembro(membro, "carlos", RachaRole.PLAYER, Posicao.ALA, 4.6f);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Usuario criarUsuario(String username) {
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        u.setUsername(username);
        return u;
    }

    private RachaMember addMembro(Usuario u, String nome, RachaRole role, Posicao pos, float ovr) {
        RachaMember m = new RachaMember();
        m.setId(UUID.randomUUID());
        m.setRacha(racha);
        m.setUser(u);
        m.setNome(nome);
        m.setRole(role);
        m.setPosicao(pos);
        m.setRachaRating(ovr);
        membersStore.add(m);
        return m;
    }

    private void autenticar(Usuario u) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(u, null, u.getAuthorities())
        );
    }

    @Test
    void deveExecutarFluxoCompletoDeVotacaoMvpERankingViaHttp() throws Exception {
        // Membro comum não pode abrir -> 403
        autenticar(membro);
        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/mvp/votacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "titulo": "Tentativa" }
                                """))
                .andExpect(status().isForbidden());

        // Admin abre votação -> 201
        autenticar(admin);
        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/mvp/votacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "titulo": "Pelada de Domingo" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ABERTA"))
                .andExpect(jsonPath("$.titulo").value("Pelada de Domingo"))
                .andExpect(jsonPath("$.totalVotos").value(0));

        // Segunda votação simultânea -> 409
        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/mvp/votacoes"))
                .andExpect(status().isConflict());

        UUID votacaoId = votacoesStore.getFirst().getId();

        // Não-membro não consulta -> 403
        autenticar(intruso);
        mockMvc.perform(get("/api/v1/rachas/" + racha.getId() + "/mvp/atual"))
                .andExpect(status().isForbidden());

        // Membro vota em si mesmo -> 200; candidato inexistente -> 404
        autenticar(membro);
        mockMvc.perform(put("/api/v1/rachas/" + racha.getId() + "/mvp/votacoes/" + votacaoId + "/voto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "candidatoMemberId": "%s" }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/rachas/" + racha.getId() + "/mvp/votacoes/" + votacaoId + "/voto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "candidatoMemberId": "%s" }
                                """.formatted(memberComum.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jaVotei").value(true))
                .andExpect(jsonPath("$.meuVotoMemberId").value(memberComum.getId().toString()))
                .andExpect(jsonPath("$.totalVotos").value(1));

        // Membro comum não encerra -> 403
        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/mvp/votacoes/" + votacaoId + "/encerrar"))
                .andExpect(status().isForbidden());

        // Admin vota também em memberAdmin (empate 1x1) e encerra -> vence memberComum por OVR (4.6 > 4.0)
        autenticar(admin);
        mockMvc.perform(put("/api/v1/rachas/" + racha.getId() + "/mvp/votacoes/" + votacaoId + "/voto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "candidatoMemberId": "%s" }
                                """.formatted(memberAdmin.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalVotos").value(2));

        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/mvp/votacoes/" + votacaoId + "/encerrar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENCERRADA"))
                .andExpect(jsonPath("$.vencedor.memberId").value(memberComum.getId().toString()))
                .andExpect(jsonPath("$.vencedor.votos").value(1))
                .andExpect(jsonPath("$.apuracao.length()").value(2));

        // Voto após encerrar -> 400
        mockMvc.perform(put("/api/v1/rachas/" + racha.getId() + "/mvp/votacoes/" + votacaoId + "/voto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "candidatoMemberId": "%s" }
                                """.formatted(memberComum.getId())))
                .andExpect(status().isBadRequest());

        // Estado atual e ranking -> 200
        autenticar(membro);
        mockMvc.perform(get("/api/v1/rachas/" + racha.getId() + "/mvp/atual"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.votacaoAberta").doesNotExist())
                .andExpect(jsonPath("$.ultimaVotacaoEncerrada.vencedor.nomeJogador").value("carlos"));

        mockMvc.perform(get("/api/v1/rachas/" + racha.getId() + "/mvp/ranking"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].posicaoRanking").value(1))
                .andExpect(jsonPath("$[0].nomeJogador").value("carlos"))
                .andExpect(jsonPath("$[0].totalMvps").value(1));
    }
}
