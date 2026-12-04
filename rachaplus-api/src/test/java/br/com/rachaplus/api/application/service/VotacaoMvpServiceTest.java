package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.AbrirVotacaoMvpDTO;
import br.com.rachaplus.api.application.dto.EstadoVotacaoMvpResponseDTO;
import br.com.rachaplus.api.application.dto.RankingMvpItemDTO;
import br.com.rachaplus.api.application.dto.RegistrarVotoMvpDTO;
import br.com.rachaplus.api.application.dto.VotacaoMvpResponseDTO;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.StatusVotacaoMvp;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.VotacaoMvp;
import br.com.rachaplus.api.domain.VotoMvp;
import br.com.rachaplus.api.domain.exception.AcessoNegadoException;
import br.com.rachaplus.api.domain.exception.ConflitoRegistroException;
import br.com.rachaplus.api.domain.exception.RecursoNaoEncontradoException;
import br.com.rachaplus.api.domain.exception.RegraNegocioException;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import br.com.rachaplus.api.domain.repository.VotacaoMvpRepository;
import br.com.rachaplus.api.domain.repository.VotoMvpRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class VotacaoMvpServiceTest {

    private final Map<UUID, Racha> rachasStore = new LinkedHashMap<>();
    private final List<RachaMember> membersStore = new ArrayList<>();
    private final List<VotacaoMvp> votacoesStore = new ArrayList<>();
    private final List<VotoMvp> votosStore = new ArrayList<>();

    private VotacaoMvpService votacaoMvpService;
    private Usuario admin;
    private Usuario jogador1;
    private Usuario jogador2;
    private Usuario intruso;
    private Racha racha;
    private RachaMember memberAdmin;
    private RachaMember member1;
    private RachaMember member2;
    private RachaMember memberVirtual;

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

        votacaoMvpService = new VotacaoMvpService(rachaRepository, rachaMemberRepository, votacaoRepo, votoRepo);

        admin = criarUsuario("admin");
        jogador1 = criarUsuario("carlos");
        jogador2 = criarUsuario("lucas");
        intruso = criarUsuario("intruso");

        racha = new Racha();
        racha.setId(UUID.randomUUID());
        racha.setNome("Pelada de Sexta");
        racha.setEsporte("FUTEBOL");
        rachasStore.put(racha.getId(), racha);

        memberAdmin = addMembro(admin, "admin", RachaRole.ADMIN, Posicao.MEIO_CAMPISTA, 4.0f);
        member1 = addMembro(jogador1, "carlos", RachaRole.PLAYER, Posicao.ATACANTE, 4.7f);
        member2 = addMembro(jogador2, "lucas", RachaRole.PLAYER, Posicao.ZAGUEIRO, 3.8f);
        memberVirtual = addMembro(null, "Convidado", RachaRole.PLAYER, Posicao.GOLEIRO, 4.2f);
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

    @Test
    void deveAbrirVotarComAutoVotoEAlteracaoEncerrarEDesempatarPorMaiorOvrERanking() {
        // Estado inicial vazio
        EstadoVotacaoMvpResponseDTO inicial = votacaoMvpService.obterEstadoAtual(racha.getId(), jogador1);
        assertNull(inicial.votacaoAberta());
        assertNull(inicial.ultimaVotacaoEncerrada());

        // Admin abre votação
        VotacaoMvpResponseDTO aberta = votacaoMvpService.abrirVotacao(
                racha.getId(), new AbrirVotacaoMvpDTO("  Pelada de Sexta - 04/12  "), admin);
        assertEquals(StatusVotacaoMvp.ABERTA, aberta.status());
        assertEquals("Pelada de Sexta - 04/12", aberta.titulo());
        assertEquals(0, aberta.totalVotos());

        // Bloqueia segunda votação aberta simultânea -> 409
        assertThrows(ConflitoRegistroException.class,
                () -> votacaoMvpService.abrirVotacao(racha.getId(), null, admin));

        // Jogador 1 vota em si mesmo (auto-voto permitido)
        VotacaoMvpResponseDTO aposAutoVoto = votacaoMvpService.registrarVoto(
                racha.getId(), aberta.id(), new RegistrarVotoMvpDTO(member1.getId()), jogador1);
        assertTrue(aposAutoVoto.jaVotei());
        assertEquals(member1.getId(), aposAutoVoto.meuVotoMemberId());
        assertEquals(1, aposAutoVoto.totalVotos());

        // Jogador 2 vota primeiro em si mesmo e depois altera para memberVirtual (upsert sem duplicar)
        votacaoMvpService.registrarVoto(racha.getId(), aberta.id(), new RegistrarVotoMvpDTO(member2.getId()), jogador2);
        VotacaoMvpResponseDTO aposTroca = votacaoMvpService.registrarVoto(
                racha.getId(), aberta.id(), new RegistrarVotoMvpDTO(member2.getId()), jogador2);
        assertEquals(2, aposTroca.totalVotos());

        // Admin vota no memberVirtual -> member1=1 (OVR 4.7), member2=1 (OVR 3.8), admin não deu mais votos
        // Empate 1x1 entre member1 e member2 -> desempate por maior OVR vence member1 (4.7 > 3.8)
        VotacaoMvpResponseDTO encerrada = votacaoMvpService.encerrarVotacao(racha.getId(), aberta.id(), admin);
        assertEquals(StatusVotacaoMvp.ENCERRADA, encerrada.status());
        assertNotNull(encerrada.vencedor());
        assertEquals(member1.getId(), encerrada.vencedor().memberId());
        assertEquals(1, encerrada.vencedor().votos());
        assertEquals(4.7f, encerrada.vencedor().nota());
        assertEquals(2, encerrada.apuracao().size());

        // Estado atual reflete ultimaVotacaoEncerrada
        EstadoVotacaoMvpResponseDTO estadoFinal = votacaoMvpService.obterEstadoAtual(racha.getId(), jogador1);
        assertNull(estadoFinal.votacaoAberta());
        assertNotNull(estadoFinal.ultimaVotacaoEncerrada());
        assertEquals(member1.getId(), estadoFinal.ultimaVotacaoEncerrada().vencedor().memberId());

        // Ranking mostra member1 em 1º com 1 MVP, seguido pelos demais ordenados por OVR
        List<RankingMvpItemDTO> ranking = votacaoMvpService.obterRanking(racha.getId(), jogador2);
        assertEquals(4, ranking.size());
        assertEquals(member1.getId(), ranking.get(0).memberId());
        assertEquals(1, ranking.get(0).posicaoRanking());
        assertEquals(1L, ranking.get(0).totalMvps());
        assertEquals(memberVirtual.getId(), ranking.get(1).memberId()); // OVR 4.2 > 4.0 > 3.8
        assertEquals(0L, ranking.get(1).totalMvps());
    }

    @Test
    void devePermitirEncerrarComZeroVotosEBloquearAcoesSemPermissaoOuEmVotacaoEncerrada() {
        // Membro comum não abre nem não-membro consulta
        assertThrows(AcessoNegadoException.class,
                () -> votacaoMvpService.abrirVotacao(racha.getId(), null, jogador1));
        assertThrows(AcessoNegadoException.class,
                () -> votacaoMvpService.obterEstadoAtual(racha.getId(), intruso));
        assertThrows(AcessoNegadoException.class,
                () -> votacaoMvpService.obterRanking(racha.getId(), intruso));

        VotacaoMvpResponseDTO aberta = votacaoMvpService.abrirVotacao(racha.getId(), null, admin);

        // Membro comum não encerra; não-membro não vota; candidato de outro racha -> 404
        assertThrows(AcessoNegadoException.class,
                () -> votacaoMvpService.encerrarVotacao(racha.getId(), aberta.id(), jogador1));
        assertThrows(AcessoNegadoException.class,
                () -> votacaoMvpService.registrarVoto(racha.getId(), aberta.id(), new RegistrarVotoMvpDTO(member1.getId()), intruso));
        assertThrows(RecursoNaoEncontradoException.class,
                () -> votacaoMvpService.registrarVoto(racha.getId(), aberta.id(), new RegistrarVotoMvpDTO(UUID.randomUUID()), jogador1));

        // Encerrar com 0 votos -> ENCERRADA com vencedor null
        VotacaoMvpResponseDTO encerradaSemVotos = votacaoMvpService.encerrarVotacao(racha.getId(), aberta.id(), admin);
        assertEquals(StatusVotacaoMvp.ENCERRADA, encerradaSemVotos.status());
        assertNull(encerradaSemVotos.vencedor());
        assertEquals(0, encerradaSemVotos.totalVotos());

        // Não pode votar nem encerrar novamente após encerrada -> 400
        assertThrows(RegraNegocioException.class,
                () -> votacaoMvpService.registrarVoto(racha.getId(), aberta.id(), new RegistrarVotoMvpDTO(member1.getId()), jogador1));
        assertThrows(RegraNegocioException.class,
                () -> votacaoMvpService.encerrarVotacao(racha.getId(), aberta.id(), admin));
    }

    @Test
    void deveManterSnapshotDoVencedorQuandoVencedorForDesvinculadoDoHistorico() {
        VotacaoMvpResponseDTO aberta = votacaoMvpService.abrirVotacao(racha.getId(), new AbrirVotacaoMvpDTO("Racha"), admin);
        votacaoMvpService.registrarVoto(racha.getId(), aberta.id(), new RegistrarVotoMvpDTO(memberVirtual.getId()), admin);
        VotacaoMvpResponseDTO encerrada = votacaoMvpService.encerrarVotacao(racha.getId(), aberta.id(), admin);
        assertEquals("Convidado", encerrada.vencedor().nomeJogador());

        // Simula desvinculação feita ao remover o jogador virtual
        votacoesStore.getFirst().setVencedor(null);
        votosStore.clear();

        EstadoVotacaoMvpResponseDTO estado = votacaoMvpService.obterEstadoAtual(racha.getId(), admin);
        assertNotNull(estado.ultimaVotacaoEncerrada());
        assertNotNull(estado.ultimaVotacaoEncerrada().vencedor());
        assertNull(estado.ultimaVotacaoEncerrada().vencedor().memberId());
        assertEquals("Convidado", estado.ultimaVotacaoEncerrada().vencedor().nomeJogador());
        assertEquals(1, estado.ultimaVotacaoEncerrada().vencedor().votos());
        assertEquals(4.2f, estado.ultimaVotacaoEncerrada().vencedor().nota());
    }
}
