package br.com.rachaplus.api.infrastructure.controller;

import br.com.rachaplus.api.application.service.EquilibrioTimesService;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EquilibrioTimesControllerTest {

    private final Map<UUID, Racha> rachasStore = new LinkedHashMap<>();
    private final List<RachaMember> membersStore = new ArrayList<>();

    private MockMvc mockMvc;
    private Usuario admin;
    private Racha racha;
    private List<RachaMember> jogadores;

    @BeforeEach
    void setUp() {
        rachasStore.clear();
        membersStore.clear();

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
                    case "findAllByRachaId" -> membersStore.stream()
                            .filter(m -> m.getRacha().getId().equals(args[0]))
                            .toList();
                    case "existsByRachaIdAndUserId" -> membersStore.stream()
                            .anyMatch(m -> m.getRacha().getId().equals(args[0])
                                    && m.getUser() != null && m.getUser().getId().equals(args[1]));
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        EquilibrioTimesService service = new EquilibrioTimesService(rachaRepository, rachaMemberRepository, new Random(1));
        mockMvc = MockMvcBuilders
                .standaloneSetup(new EquilibrioTimesController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        admin = new Usuario();
        admin.setId(UUID.randomUUID());
        admin.setUsername("admin");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, admin.getAuthorities())
        );

        racha = new Racha();
        racha.setId(UUID.randomUUID());
        racha.setNome("Basquete Domingo");
        racha.setEsporte("BASQUETE");
        rachasStore.put(racha.getId(), racha);

        RachaMember adminMember = new RachaMember();
        adminMember.setId(UUID.randomUUID());
        adminMember.setRacha(racha);
        adminMember.setUser(admin);
        adminMember.setRole(RachaRole.ADMIN);
        adminMember.setPosicao(Posicao.ARMADOR);
        adminMember.setRachaRating(4.0f);
        membersStore.add(adminMember);

        jogadores = new ArrayList<>();
        Posicao[] pos = {Posicao.ARMADOR, Posicao.ALA, Posicao.PIVO};
        for (int i = 0; i < 7; i++) {
            RachaMember m = new RachaMember();
            m.setId(UUID.randomUUID());
            m.setRacha(racha);
            m.setNome("Jogador" + i);
            m.setPosicao(pos[i % 3]);
            m.setRole(RachaRole.PLAYER);
            m.setRachaRating(3.5f + (i % 3) * 0.5f);
            membersStore.add(m);
            jogadores.add(m);
        }
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deveRetornar200ComTimesEquilibradosEDeForaViaHttp() throws Exception {
        String idsJson = jogadores.stream()
                .map(j -> "\"" + j.getId() + "\"")
                .reduce((a, b) -> a + ", " + b)
                .orElse("");

        String body = """
                {
                  "jogadoresConfirmadosIds": [%s],
                  "jogadoresPorTime": 3,
                  "timesTravados": [["%s", "%s", "%s"]],
                  "partidasJogadas": { "%s": 3, "%s": 0 }
                }
                """.formatted(
                idsJson,
                jogadores.get(0).getId(), jogadores.get(1).getId(), jogadores.get(2).getId(),
                jogadores.get(3).getId(), jogadores.get(4).getId()
        );

        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/equilibrar-times")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.times.length()").value(2))
                .andExpect(jsonPath("$.times[0].nome").value("Time 1"))
                .andExpect(jsonPath("$.times[0].travado").value(true))
                .andExpect(jsonPath("$.times[0].jogadores.length()").value(3))
                .andExpect(jsonPath("$.times[1].nome").value("Time 2"))
                .andExpect(jsonPath("$.times[1].travado").value(false))
                .andExpect(jsonPath("$.deFora.nome").value("De fora"))
                .andExpect(jsonPath("$.deFora.jogadores[0].id").value(jogadores.get(3).getId().toString()));
    }

    @Test
    void deveRetornar400QuandoFormatoInvalidoE403QuandoNaoMembro() throws Exception {
        String idsJson = jogadores.stream()
                .map(j -> "\"" + j.getId() + "\"")
                .reduce((a, b) -> a + ", " + b)
                .orElse("");

        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/equilibrar-times")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "jogadoresConfirmadosIds": [%s], "jogadoresPorTime": 7 }
                                """.formatted(idsJson)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].campo").value("jogadoresPorTime"));

        Usuario intruso = new Usuario();
        intruso.setId(UUID.randomUUID());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(intruso, null, intruso.getAuthorities())
        );

        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/equilibrar-times")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "jogadoresConfirmadosIds": [%s], "jogadoresPorTime": 3 }
                                """.formatted(idsJson)))
                .andExpect(status().isForbidden());
    }
}
