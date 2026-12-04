package br.com.rachaplus.api.infrastructure.controller;

import br.com.rachaplus.api.application.service.AvaliacaoService;
import br.com.rachaplus.api.application.service.ConviteService;
import br.com.rachaplus.api.domain.Avaliacao;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.SolicitacaoEntrada;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.repository.AvaliacaoRepository;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import br.com.rachaplus.api.domain.repository.SolicitacaoEntradaRepository;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ConviteControllerTest {

    private final Map<UUID, Racha> rachasStore = new LinkedHashMap<>();
    private final List<RachaMember> membersStore = new ArrayList<>();
    private final List<SolicitacaoEntrada> solicitacoesStore = new ArrayList<>();

    private MockMvc mockMvc;
    private Usuario admin;
    private Usuario convidado;
    private Racha racha;
    private RachaMember virtualMember;

    @BeforeEach
    void setUp() {
        rachasStore.clear();
        membersStore.clear();
        solicitacoesStore.clear();

        RachaRepository rachaRepository = (RachaRepository) Proxy.newProxyInstance(
                RachaRepository.class.getClassLoader(),
                new Class<?>[]{RachaRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> Optional.ofNullable(rachasStore.get((UUID) args[0]));
                    case "findByCodigoConvite" -> rachasStore.values().stream()
                            .filter(r -> Objects.equals(r.getCodigoConvite(), args[0]))
                            .findFirst();
                    case "existsByCodigoConvite" -> rachasStore.values().stream()
                            .anyMatch(r -> Objects.equals(r.getCodigoConvite(), args[0]));
                    case "save", "saveAndFlush" -> {
                        Racha r = (Racha) args[0];
                        if (r.getId() == null) r.setId(UUID.randomUUID());
                        rachasStore.put(r.getId(), r);
                        yield r;
                    }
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
                    case "existsByRachaIdAndUserId" -> membersStore.stream()
                            .anyMatch(m -> m.getRacha().getId().equals(args[0])
                                    && m.getUser() != null && m.getUser().getId().equals(args[1]));
                    case "findByRachaIdAndUserId" -> membersStore.stream()
                            .filter(m -> m.getRacha().getId().equals(args[0])
                                    && m.getUser() != null && m.getUser().getId().equals(args[1]))
                            .findFirst();
                    case "save", "saveAndFlush" -> {
                        RachaMember m = (RachaMember) args[0];
                        if (m.getId() == null) m.setId(UUID.randomUUID());
                        membersStore.removeIf(existing -> existing.getId().equals(m.getId()));
                        membersStore.add(m);
                        yield m;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        SolicitacaoEntradaRepository solicitacaoRepo = (SolicitacaoEntradaRepository) Proxy.newProxyInstance(
                SolicitacaoEntradaRepository.class.getClassLoader(),
                new Class<?>[]{SolicitacaoEntradaRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> solicitacoesStore.stream()
                            .filter(s -> s.getId().equals(args[0]))
                            .findFirst();
                    case "save", "saveAndFlush" -> {
                        SolicitacaoEntrada s = (SolicitacaoEntrada) args[0];
                        if (s.getId() == null) s.setId(UUID.randomUUID());
                        if (s.getCriadoEm() == null) s.setCriadoEm(LocalDateTime.now());
                        solicitacoesStore.removeIf(existing -> existing.getId().equals(s.getId()));
                        solicitacoesStore.add(s);
                        yield s;
                    }
                    case "findAllByRachaIdAndStatusOrderByCriadoEmAsc" -> solicitacoesStore.stream()
                            .filter(s -> s.getRacha().getId().equals(args[0]) && s.getStatus() == args[1])
                            .sorted(Comparator.comparing(SolicitacaoEntrada::getCriadoEm))
                            .toList();
                    case "existsByRachaIdAndSolicitanteIdAndStatus" -> solicitacoesStore.stream()
                            .anyMatch(s -> s.getRacha().getId().equals(args[0])
                                    && s.getSolicitante().getId().equals(args[1])
                                    && s.getStatus() == args[2]);
                    case "findAllByMembroAlvoIdAndStatus" -> solicitacoesStore.stream()
                            .filter(s -> s.getMembroAlvo() != null
                                    && s.getMembroAlvo().getId().equals(args[0])
                                    && s.getStatus() == args[1])
                            .toList();
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        AvaliacaoRepository avaliacaoRepo = (AvaliacaoRepository) Proxy.newProxyInstance(
                AvaliacaoRepository.class.getClassLoader(),
                new Class<?>[]{AvaliacaoRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findAllByAvaliadoId" -> List.<Avaliacao>of();
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        AvaliacaoService avaliacaoService = new AvaliacaoService(avaliacaoRepo, rachaMemberRepository);
        ConviteService conviteService = new ConviteService(rachaRepository, rachaMemberRepository, solicitacaoRepo, avaliacaoService);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ConviteController(conviteService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        admin = new Usuario();
        admin.setId(UUID.randomUUID());
        admin.setUsername("admin");

        convidado = new Usuario();
        convidado.setId(UUID.randomUUID());
        convidado.setUsername("rafa_23");

        racha = new Racha();
        racha.setId(UUID.randomUUID());
        racha.setNome("Basquete de Domingo");
        racha.setEsporte("BASQUETE");
        rachasStore.put(racha.getId(), racha);

        RachaMember adminMember = new RachaMember();
        adminMember.setId(UUID.randomUUID());
        adminMember.setRacha(racha);
        adminMember.setUser(admin);
        adminMember.setNome("admin");
        adminMember.setRole(RachaRole.ADMIN);
        adminMember.setPosicao(Posicao.ARMADOR);
        adminMember.setRachaRating(4.0f);
        membersStore.add(adminMember);

        virtualMember = new RachaMember();
        virtualMember.setId(UUID.randomUUID());
        virtualMember.setRacha(racha);
        virtualMember.setNome("Rafael");
        virtualMember.setRole(RachaRole.PLAYER);
        virtualMember.setPosicao(Posicao.ARMADOR);
        virtualMember.setRachaRating(4.3f);
        membersStore.add(virtualMember);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void autenticar(Usuario u) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(u, null, u.getAuthorities())
        );
    }

    @Test
    void deveExecutarFluxoCompletoDeConviteReivindicacaoEAprovacaoViaHttp() throws Exception {
        // 1. Admin gera convite
        autenticar(admin);
        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/convite"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").isNotEmpty())
                .andExpect(jsonPath("$.nomeRacha").value("Basquete de Domingo"))
                .andExpect(jsonPath("$.esporte").value("BASQUETE"));

        String codigo = racha.getCodigoConvite();

        // 2. Convidado consulta detalhes
        autenticar(convidado);
        mockMvc.perform(get("/api/v1/convites/" + codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jaEMembro").value(false))
                .andExpect(jsonPath("$.solicitacaoPendente").value(false))
                .andExpect(jsonPath("$.perfisDisponiveis.length()").value(1))
                .andExpect(jsonPath("$.perfisDisponiveis[0].nomeJogador").value("Rafael"));

        // 3. Convidado solicita reivindicar perfil virtual
        mockMvc.perform(post("/api/v1/convites/" + codigo + "/solicitar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tipo": "REIVINDICAR", "memberId": "%s" }
                                """.formatted(virtualMember.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("REIVINDICAR"))
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.usernameSolicitante").value("rafa_23"));

        // Convidado não pode listar solicitações (403)
        mockMvc.perform(get("/api/v1/rachas/" + racha.getId() + "/solicitacoes"))
                .andExpect(status().isForbidden());

        // 4. Admin lista e aprova
        autenticar(admin);
        UUID solicitacaoId = solicitacoesStore.getFirst().getId();
        mockMvc.perform(get("/api/v1/rachas/" + racha.getId() + "/solicitacoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nomePerfilAlvo").value("Rafael"));

        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/solicitacoes/" + solicitacaoId + "/aprovar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(convidado.getId().toString()))
                .andExpect(jsonPath("$.nomeJogador").value("rafa_23"))
                .andExpect(jsonPath("$.nota").value(4.3));
    }

    @Test
    void deveRetornar404ParaConviteInvalidoE204AoRecusarSolicitacao() throws Exception {
        autenticar(admin);
        String codigo = racha.getCodigoConvite();
        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/convite"))
                .andExpect(status().isOk());
        codigo = racha.getCodigoConvite();

        autenticar(convidado);
        mockMvc.perform(get("/api/v1/convites/naoexiste123"))
                .andExpect(status().isNotFound());

        // Novo perfil inválido -> 400
        mockMvc.perform(post("/api/v1/convites/" + codigo + "/solicitar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tipo": "NOVO_PERFIL", "nome": "Lucas", "posicao": "GOLEIRO" }
                                """))
                .andExpect(status().isBadRequest());

        // Novo perfil válido -> 201 e depois recusado -> 204
        mockMvc.perform(post("/api/v1/convites/" + codigo + "/solicitar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tipo": "NOVO_PERFIL", "nome": "Lucas", "posicao": "ALA" }
                                """))
                .andExpect(status().isCreated());

        autenticar(admin);
        UUID solId = solicitacoesStore.getFirst().getId();
        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/solicitacoes/" + solId + "/recusar"))
                .andExpect(status().isNoContent());
    }
}
