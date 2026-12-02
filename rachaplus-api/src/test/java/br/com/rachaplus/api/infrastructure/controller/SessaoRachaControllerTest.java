package br.com.rachaplus.api.infrastructure.controller;

import br.com.rachaplus.api.application.service.SessaoRachaService;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.SessaoRacha;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import br.com.rachaplus.api.domain.repository.SessaoRachaRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SessaoRachaControllerTest {

    private final Map<UUID, Racha> rachasStore = new LinkedHashMap<>();
    private final List<RachaMember> membersStore = new ArrayList<>();
    private final List<SessaoRacha> sessoesStore = new ArrayList<>();

    private MockMvc mockMvc;
    private Usuario admin;
    private Usuario joao;
    private Usuario outroMembro;
    private Usuario intruso;
    private Racha racha;

    @BeforeEach
    void setUp() {
        rachasStore.clear();
        membersStore.clear();
        sessoesStore.clear();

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
                    case "findByRachaIdAndUserId" -> membersStore.stream()
                            .filter(m -> m.getRacha().getId().equals(args[0])
                                    && m.getUser() != null && m.getUser().getId().equals(args[1]))
                            .findFirst();
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        SessaoRachaRepository sessaoRachaRepository = (SessaoRachaRepository) Proxy.newProxyInstance(
                SessaoRachaRepository.class.getClassLoader(),
                new Class<?>[]{SessaoRachaRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "save", "saveAndFlush" -> {
                        SessaoRacha s = (SessaoRacha) args[0];
                        if (s.getId() == null) s.setId(UUID.randomUUID());
                        if (s.getCriadoEm() == null) s.setCriadoEm(LocalDateTime.now());
                        if (s.getPartidas() != null) {
                            for (var p : s.getPartidas()) {
                                if (p.getId() == null) p.setId(UUID.randomUUID());
                            }
                        }
                        sessoesStore.removeIf(existing -> existing.getId().equals(s.getId()));
                        sessoesStore.add(s);
                        yield s;
                    }
                    case "findAllByRachaIdOrderByFinalizadoEmDescCriadoEmDesc" -> sessoesStore.stream()
                            .filter(s -> s.getRacha().getId().equals(args[0]))
                            .sorted(Comparator.comparing(SessaoRacha::getFinalizadoEm).reversed())
                            .toList();
                    case "findByIdAndRachaId" -> sessoesStore.stream()
                            .filter(s -> s.getId().equals(args[0]) && s.getRacha().getId().equals(args[1]))
                            .findFirst();
                    case "delete" -> {
                        SessaoRacha s = (SessaoRacha) args[0];
                        sessoesStore.removeIf(existing -> existing.getId().equals(s.getId()));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        SessaoRachaService service = new SessaoRachaService(rachaRepository, rachaMemberRepository, sessaoRachaRepository);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new SessaoRachaController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        admin = criarUsuario("admin");
        joao = criarUsuario("joao");
        outroMembro = criarUsuario("pedro");
        intruso = criarUsuario("intruso");

        racha = new Racha();
        racha.setId(UUID.randomUUID());
        racha.setNome("Basquete Terça");
        racha.setEsporte("BASQUETE");
        rachasStore.put(racha.getId(), racha);

        addMembro(admin, RachaRole.ADMIN);
        addMembro(joao, RachaRole.PLAYER);
        addMembro(outroMembro, RachaRole.PLAYER);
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

    private void addMembro(Usuario u, RachaRole role) {
        RachaMember m = new RachaMember();
        m.setId(UUID.randomUUID());
        m.setRacha(racha);
        m.setUser(u);
        m.setNome(u.getUsername());
        m.setRole(role);
        m.setPosicao(Posicao.ALA);
        m.setRachaRating(4.0f);
        membersStore.add(m);
    }

    private void autenticar(Usuario u) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(u, null, u.getAuthorities())
        );
    }

    @Test
    void deveExecutarCrudDeSessoesViaHttpComPermissoesEValidacoes() throws Exception {
        // 1. Membro cria sessão com partida -> 201
        autenticar(joao);
        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/sessoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "formato": "3x3",
                                  "iniciadoEm": "2026-12-01T19:00:00",
                                  "finalizadoEm": "2026-12-01T21:00:00",
                                  "totalJogadores": 6,
                                  "jogadoresPresentes": [
                                    { "nome": "João", "posicao": "ARMADOR", "nota": 4.2 }
                                  ],
                                  "partidas": [
                                    {
                                      "ordem": 1,
                                      "nomeTimeA": "Time 1",
                                      "nomeTimeB": "Time 2",
                                      "placarA": 21,
                                      "placarB": 15,
                                      "jogadoresTimeA": [{ "nome": "João", "posicao": "ARMADOR", "nota": 4.2 }],
                                      "jogadoresTimeB": [{ "nome": "Pedro", "posicao": "PIVO", "nota": 4.0 }]
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.formato").value("3x3"))
                .andExpect(jsonPath("$.esporte").value("BASQUETE"))
                .andExpect(jsonPath("$.totalPartidas").value(1))
                .andExpect(jsonPath("$.criadoPorNome").value("joao"))
                .andExpect(jsonPath("$.partidas[0].vencedor").value("TIME_A"));

        // 2. Placar negativo -> 400
        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/sessoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "formato": "3x3",
                                  "partidas": [{ "placarA": -1, "placarB": 10 }]
                                }
                                """))
                .andExpect(status().isBadRequest());

        // 3. Outro membro cria sessão SEM partidas -> 201
        autenticar(outroMembro);
        mockMvc.perform(post("/api/v1/rachas/" + racha.getId() + "/sessoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "formato": "3x3",
                                  "iniciadoEm": "2026-12-01T21:10:00",
                                  "finalizadoEm": "2026-12-01T21:30:00",
                                  "totalJogadores": 2,
                                  "jogadoresPresentes": [
                                    { "nome": "Pedro", "posicao": "ALA", "nota": 4.0 },
                                    { "nome": "Admin", "posicao": "PIVO", "nota": 4.5 }
                                  ],
                                  "partidas": []
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalPartidas").value(0))
                .andExpect(jsonPath("$.totalJogadores").value(2));

        // 4. Outro membro lista sessões -> 200
        mockMvc.perform(get("/api/v1/rachas/" + racha.getId() + "/sessoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // 5. Não membro não lista -> 403
        autenticar(intruso);
        mockMvc.perform(get("/api/v1/rachas/" + racha.getId() + "/sessoes"))
                .andExpect(status().isForbidden());

        UUID sessaoDoJoao = sessoesStore.get(0).getId();
        UUID sessaoDoPedro = sessoesStore.get(1).getId();

        // 6. Pedro não pode deletar sessão do João -> 403
        autenticar(outroMembro);
        mockMvc.perform(delete("/api/v1/rachas/" + racha.getId() + "/sessoes/" + sessaoDoJoao))
                .andExpect(status().isForbidden());

        // 7. João deleta própria sessão -> 204
        autenticar(joao);
        mockMvc.perform(delete("/api/v1/rachas/" + racha.getId() + "/sessoes/" + sessaoDoJoao))
                .andExpect(status().isNoContent());

        // 8. Admin deleta sessão do Pedro -> 204
        autenticar(admin);
        mockMvc.perform(delete("/api/v1/rachas/" + racha.getId() + "/sessoes/" + sessaoDoPedro))
                .andExpect(status().isNoContent());
    }
}
