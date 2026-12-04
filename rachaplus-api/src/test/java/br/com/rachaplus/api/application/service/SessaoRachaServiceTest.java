package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.CriarPartidaSessaoDTO;
import br.com.rachaplus.api.application.dto.CriarSessaoRachaDTO;
import br.com.rachaplus.api.application.dto.JogadorPartidaSnapshotDTO;
import br.com.rachaplus.api.application.dto.SessaoRachaResponseDTO;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.SessaoRacha;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.VencedorPartida;
import br.com.rachaplus.api.domain.exception.AcessoNegadoException;
import br.com.rachaplus.api.domain.exception.RegraNegocioException;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import br.com.rachaplus.api.domain.repository.SessaoRachaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class SessaoRachaServiceTest {

    private final Map<UUID, Racha> rachasStore = new LinkedHashMap<>();
    private final List<RachaMember> membersStore = new ArrayList<>();
    private final List<SessaoRacha> sessoesStore = new ArrayList<>();

    private SessaoRachaService sessaoRachaService;
    private Usuario admin;
    private Usuario membroComum;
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
                            .sorted(Comparator.comparing(SessaoRacha::getFinalizadoEm).reversed()
                                    .thenComparing(SessaoRacha::getCriadoEm, Comparator.reverseOrder()))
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

        sessaoRachaService = new SessaoRachaService(rachaRepository, rachaMemberRepository, sessaoRachaRepository);

        admin = criarUsuario("admin");
        membroComum = criarUsuario("joao");
        outroMembro = criarUsuario("pedro");
        intruso = criarUsuario("intruso");

        racha = new Racha();
        racha.setId(UUID.randomUUID());
        racha.setNome("Pelada de Sexta");
        racha.setEsporte("FUTEBOL");
        rachasStore.put(racha.getId(), racha);

        addMembro(admin, RachaRole.ADMIN);
        addMembro(membroComum, RachaRole.PLAYER);
        addMembro(outroMembro, RachaRole.PLAYER);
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
        m.setPosicao(Posicao.ATACANTE);
        m.setRachaRating(4.0f);
        membersStore.add(m);
    }

    @Test
    void deveSalvarSessaoComPartidasCalcularVencedoresEListarEmOrdemDecrescente() {
        JogadorPartidaSnapshotDTO j1 = new JogadorPartidaSnapshotDTO(UUID.randomUUID(), "Lucas", "ATACANTE", 4.5f);
        JogadorPartidaSnapshotDTO j2 = new JogadorPartidaSnapshotDTO(UUID.randomUUID(), "Carlos", "GOLEIRO", 4.0f);

        LocalDateTime inicioAntiga = LocalDateTime.of(2026, 11, 20, 19, 0);
        LocalDateTime fimAntiga = LocalDateTime.of(2026, 11, 20, 21, 0);

        SessaoRachaResponseDTO s1 = sessaoRachaService.salvarSessao(
                racha.getId(),
                new CriarSessaoRachaDTO(
                        "5x5",
                        inicioAntiga,
                        fimAntiga,
                        2,
                        List.of(j1, j2),
                        List.of(
                                new CriarPartidaSessaoDTO(1, "Time 1", "Time 2", 3, 1, List.of(j1), List.of(j2)),
                                new CriarPartidaSessaoDTO(2, "Time 1", "Time 3", 2, 4, List.of(j1), List.of(j2)),
                                new CriarPartidaSessaoDTO(3, "Time 2", "Time 3", 2, 2, List.of(j2), List.of(j1))
                        )
                ),
                membroComum
        );

        assertEquals(3, s1.totalPartidas());
        assertEquals(VencedorPartida.TIME_A, s1.partidas().get(0).vencedor());
        assertEquals(VencedorPartida.TIME_B, s1.partidas().get(1).vencedor());
        assertEquals(VencedorPartida.EMPATE, s1.partidas().get(2).vencedor());
        assertEquals("joao", s1.criadoPorNome());

        // Segunda sessão mais recente sem partidas
        LocalDateTime inicioNova = LocalDateTime.of(2026, 12, 1, 20, 0);
        LocalDateTime fimNova = LocalDateTime.of(2026, 12, 1, 21, 30);
        SessaoRachaResponseDTO s2 = sessaoRachaService.salvarSessao(
                racha.getId(),
                new CriarSessaoRachaDTO("6x6", inicioNova, fimNova, null, List.of(j1, j2), List.of()),
                admin
        );

        assertEquals(0, s2.totalPartidas());
        assertEquals(2, s2.totalJogadores());
        assertEquals(2, s2.jogadoresPresentes().size());

        // Qualquer membro pode listar em ordem decrescente
        List<SessaoRachaResponseDTO> historico = sessaoRachaService.listarSessoes(racha.getId(), outroMembro);
        assertEquals(2, historico.size());
        assertEquals(s2.id(), historico.get(0).id());
        assertEquals(s1.id(), historico.get(1).id());
        assertEquals("Lucas", historico.get(1).partidas().getFirst().jogadoresTimeA().getFirst().nome());
    }

    @Test
    void deveValidarPlacarNegativoNaoMembroEPermissoesDeExclusao() {
        // Não membro não salva nem lista
        CriarSessaoRachaDTO dtoVazio = new CriarSessaoRachaDTO("5x5", null, null, 0, List.of(), List.of());
        assertThrows(AcessoNegadoException.class, () -> sessaoRachaService.salvarSessao(racha.getId(), dtoVazio, intruso));
        assertThrows(AcessoNegadoException.class, () -> sessaoRachaService.listarSessoes(racha.getId(), intruso));

        // Placar negativo -> RegraNegocioException
        CriarSessaoRachaDTO dtoPlacarNegativo = new CriarSessaoRachaDTO(
                "5x5", null, null, 2, List.of(),
                List.of(new CriarPartidaSessaoDTO(1, "Time 1", "Time 2", -1, 2, List.of(), List.of()))
        );
        assertThrows(RegraNegocioException.class, () -> sessaoRachaService.salvarSessao(racha.getId(), dtoPlacarNegativo, admin));

        // Criador e Admin podem excluir; outro membro comum não pode
        SessaoRachaResponseDTO criadaPorJoao = sessaoRachaService.salvarSessao(racha.getId(), dtoVazio, membroComum);
        assertThrows(AcessoNegadoException.class,
                () -> sessaoRachaService.excluirSessao(racha.getId(), criadaPorJoao.id(), outroMembro));

        sessaoRachaService.excluirSessao(racha.getId(), criadaPorJoao.id(), membroComum);
        assertTrue(sessoesStore.isEmpty());

        SessaoRachaResponseDTO criadaPorJoao2 = sessaoRachaService.salvarSessao(racha.getId(), dtoVazio, membroComum);
        sessaoRachaService.excluirSessao(racha.getId(), criadaPorJoao2.id(), admin);
        assertTrue(sessoesStore.isEmpty());
    }
}
