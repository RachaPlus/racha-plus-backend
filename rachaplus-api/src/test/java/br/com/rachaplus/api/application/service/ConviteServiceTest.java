package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.ConviteDetalhesDTO;
import br.com.rachaplus.api.application.dto.ConviteResponseDTO;
import br.com.rachaplus.api.application.dto.RachaMemberResponseDTO;
import br.com.rachaplus.api.application.dto.SolicitacaoEntradaResponseDTO;
import br.com.rachaplus.api.application.dto.SolicitarEntradaDTO;
import br.com.rachaplus.api.domain.Avaliacao;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.SolicitacaoEntrada;
import br.com.rachaplus.api.domain.StatusSolicitacao;
import br.com.rachaplus.api.domain.TipoAvaliacao;
import br.com.rachaplus.api.domain.TipoSolicitacao;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.exception.AcessoNegadoException;
import br.com.rachaplus.api.domain.exception.ConflitoRegistroException;
import br.com.rachaplus.api.domain.exception.RecursoNaoEncontradoException;
import br.com.rachaplus.api.domain.exception.RegraNegocioException;
import br.com.rachaplus.api.domain.repository.AvaliacaoRepository;
import br.com.rachaplus.api.domain.repository.PartidaRepository;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import br.com.rachaplus.api.domain.repository.SolicitacaoEntradaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ConviteServiceTest {

    private final Map<UUID, Racha> rachasStore = new LinkedHashMap<>();
    private final List<RachaMember> membersStore = new ArrayList<>();
    private final List<Avaliacao> avaliacoesStore = new ArrayList<>();
    private final List<SolicitacaoEntrada> solicitacoesStore = new ArrayList<>();

    private ConviteService conviteService;
    private RachaService rachaService;
    private Usuario admin;
    private Racha rachaBasquete;

    @BeforeEach
    void setUp() {
        rachasStore.clear();
        membersStore.clear();
        avaliacoesStore.clear();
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
                    case "delete" -> {
                        RachaMember m = (RachaMember) args[0];
                        membersStore.removeIf(existing -> existing.getId().equals(m.getId()));
                        yield null;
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
                        if (s.getCriadoEm() == null) {
                            s.setCriadoEm(LocalDateTime.of(2026, 12, 1, 12, solicitacoesStore.size()));
                        }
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
                    case "deleteAllByMembroAlvoId" -> {
                        solicitacoesStore.removeIf(s -> s.getMembroAlvo() != null
                                && s.getMembroAlvo().getId().equals(args[0]));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        AvaliacaoRepository avaliacaoRepo = (AvaliacaoRepository) Proxy.newProxyInstance(
                AvaliacaoRepository.class.getClassLoader(),
                new Class<?>[]{AvaliacaoRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findAllByAvaliadoId" -> avaliacoesStore.stream()
                            .filter(a -> a.getAvaliado().getId().equals(args[0]))
                            .toList();
                    case "deleteAll" -> {
                        @SuppressWarnings("unchecked")
                        Iterable<Avaliacao> itens = (Iterable<Avaliacao>) args[0];
                        Set<UUID> ids = new HashSet<>();
                        for (Avaliacao a : itens) ids.add(a.getId());
                        avaliacoesStore.removeIf(a -> ids.contains(a.getId()));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        PartidaRepository partidaRepo = (PartidaRepository) Proxy.newProxyInstance(
                PartidaRepository.class.getClassLoader(),
                new Class<?>[]{PartidaRepository.class},
                (proxy, method, args) -> {
                    throw new UnsupportedOperationException(method.getName());
                }
        );

        AvaliacaoService avaliacaoService = new AvaliacaoService(avaliacaoRepo, rachaMemberRepository);
        conviteService = new ConviteService(rachaRepository, rachaMemberRepository, solicitacaoRepo, avaliacaoService);
        rachaService = new RachaService(rachaRepository, rachaMemberRepository, partidaRepo, avaliacaoService, solicitacaoRepo);

        admin = criarUsuario("admin_basquete");
        rachaBasquete = new Racha();
        rachaBasquete.setId(UUID.randomUUID());
        rachaBasquete.setNome("Basquete de Domingo");
        rachaBasquete.setEsporte("BASQUETE");
        rachasStore.put(rachaBasquete.getId(), rachaBasquete);

        RachaMember adminMember = new RachaMember();
        adminMember.setId(UUID.randomUUID());
        adminMember.setRacha(rachaBasquete);
        adminMember.setUser(admin);
        adminMember.setNome(admin.getNomeUsuario());
        adminMember.setRole(RachaRole.ADMIN);
        adminMember.setPosicao(Posicao.ARMADOR);
        adminMember.setRachaRating(4.0f);
        membersStore.add(adminMember);
    }

    private Usuario criarUsuario(String username) {
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        u.setUsername(username);
        u.setEmail(username + "@rachaplus.com");
        return u;
    }

    private RachaMember criarPerfilVirtual(String nome, Posicao pos, float rating) {
        RachaMember m = new RachaMember();
        m.setId(UUID.randomUUID());
        m.setRacha(rachaBasquete);
        m.setNome(nome);
        m.setPosicao(pos);
        m.setRole(RachaRole.PLAYER);
        m.setRachaRating(rating);
        membersStore.add(m);
        return m;
    }

    @Test
    void deveGerarCodigoIdempotenteERegenerarEBloquearNaoAdmin() {
        ConviteResponseDTO primeiro = conviteService.gerarOuObterConvite(rachaBasquete.getId(), false, admin);
        assertNotNull(primeiro.codigo());
        assertEquals(12, primeiro.codigo().length());
        assertEquals("Basquete de Domingo", primeiro.nomeRacha());

        ConviteResponseDTO mesmo = conviteService.gerarOuObterConvite(rachaBasquete.getId(), false, admin);
        assertEquals(primeiro.codigo(), mesmo.codigo());

        ConviteResponseDTO regenerado = conviteService.gerarOuObterConvite(rachaBasquete.getId(), true, admin);
        assertNotEquals(primeiro.codigo(), regenerado.codigo());

        Usuario estranho = criarUsuario("intruso");
        assertThrows(AcessoNegadoException.class, () ->
                conviteService.gerarOuObterConvite(rachaBasquete.getId(), false, estranho));
    }

    @Test
    void deveConsultarConviteComPerfisLivresEEstadosDoUsuario() {
        RachaMember virtual1 = criarPerfilVirtual("Rafael", Posicao.ARMADOR, 4.3f);
        String codigo = conviteService.gerarOuObterConvite(rachaBasquete.getId(), false, admin).codigo();

        Usuario convidado = criarUsuario("rafa_23");
        ConviteDetalhesDTO detalhesConvidado = conviteService.obterDetalhesConvite(codigo, convidado);
        assertFalse(detalhesConvidado.jaEMembro());
        assertFalse(detalhesConvidado.solicitacaoPendente());
        assertEquals(1, detalhesConvidado.perfisDisponiveis().size());
        assertEquals(virtual1.getId(), detalhesConvidado.perfisDisponiveis().getFirst().id());

        ConviteDetalhesDTO detalhesAdmin = conviteService.obterDetalhesConvite(codigo, admin);
        assertTrue(detalhesAdmin.jaEMembro());

        conviteService.solicitarEntrada(codigo,
                new SolicitarEntradaDTO(TipoSolicitacao.REIVINDICAR, virtual1.getId(), null, null),
                convidado);
        ConviteDetalhesDTO comPendente = conviteService.obterDetalhesConvite(codigo, convidado);
        assertTrue(comPendente.solicitacaoPendente());

        assertThrows(RecursoNaoEncontradoException.class, () ->
                conviteService.obterDetalhesConvite("codigo-inexistente", convidado));
    }

    @Test
    void deveSolicitarEAprovarReivindicacaoHerdandoOvrERecusandoConcorrentes() {
        RachaMember rafaelVirtual = criarPerfilVirtual("Rafael", Posicao.ARMADOR, 4.5f);
        Avaliacao av = new Avaliacao();
        av.setId(UUID.randomUUID());
        av.setRacha(rachaBasquete);
        av.setAvaliador(admin);
        av.setAvaliado(rafaelVirtual);
        av.setTipo(TipoAvaliacao.GERAL);
        av.setNota(4.5f);
        avaliacoesStore.add(av);

        String codigo = conviteService.gerarOuObterConvite(rachaBasquete.getId(), false, admin).codigo();
        Usuario rafa23 = criarUsuario("rafa_23");
        Usuario concorrente = criarUsuario("rafa_clone");

        SolicitacaoEntradaResponseDTO s1 = conviteService.solicitarEntrada(
                codigo, new SolicitarEntradaDTO(TipoSolicitacao.REIVINDICAR, rafaelVirtual.getId(), null, null), rafa23);
        SolicitacaoEntradaResponseDTO s2 = conviteService.solicitarEntrada(
                codigo, new SolicitarEntradaDTO(TipoSolicitacao.REIVINDICAR, rafaelVirtual.getId(), null, null), concorrente);

        // Pedido duplicado do mesmo usuário deve falhar
        assertThrows(RegraNegocioException.class, () -> conviteService.solicitarEntrada(
                codigo, new SolicitarEntradaDTO(TipoSolicitacao.NOVO_PERFIL, null, "rafa_23", "ALA"), rafa23));

        List<SolicitacaoEntradaResponseDTO> pendentes = conviteService.listarSolicitacoesPendentes(rachaBasquete.getId(), admin);
        assertEquals(2, pendentes.size());

        RachaMemberResponseDTO aprovado = conviteService.aprovarSolicitacao(rachaBasquete.getId(), s1.id(), admin);
        assertEquals(rafaelVirtual.getId(), aprovado.id());
        assertEquals(rafa23.getId(), aprovado.usuarioId());
        assertEquals("rafa_23", aprovado.nomeJogador());
        assertEquals(Posicao.ARMADOR, aprovado.posicao());
        assertEquals(4.5f, aprovado.nota());
        assertEquals(1, aprovado.totalAvaliacoes());

        // Concorrente deve ter sido recusado automaticamente e lista pendente fica vazia
        assertTrue(conviteService.listarSolicitacoesPendentes(rachaBasquete.getId(), admin).isEmpty());
        SolicitacaoEntrada solConcorrente = solicitacoesStore.stream()
                .filter(s -> s.getId().equals(s2.id())).findFirst().orElseThrow();
        assertEquals(StatusSolicitacao.RECUSADA, solConcorrente.getStatus());

        // Reprocessar solicitação já recusada -> 400
        assertThrows(RegraNegocioException.class, () ->
                conviteService.aprovarSolicitacao(rachaBasquete.getId(), s2.id(), admin));

        // Conflito 409 se houver uma solicitação pendente apontando para perfil já vinculado
        SolicitacaoEntrada pendenteOrfa = new SolicitacaoEntrada();
        pendenteOrfa.setId(UUID.randomUUID());
        pendenteOrfa.setRacha(rachaBasquete);
        pendenteOrfa.setSolicitante(criarUsuario("terceiro"));
        pendenteOrfa.setTipo(TipoSolicitacao.REIVINDICAR);
        pendenteOrfa.setStatus(StatusSolicitacao.PENDENTE);
        pendenteOrfa.setMembroAlvo(rafaelVirtual);
        pendenteOrfa.setCriadoEm(LocalDateTime.now());
        solicitacoesStore.add(pendenteOrfa);

        assertThrows(ConflitoRegistroException.class, () ->
                conviteService.aprovarSolicitacao(rachaBasquete.getId(), pendenteOrfa.getId(), admin));
    }

    @Test
    void deveSolicitarNovoPerfilValidandoEsporteAprovarERecusar() {
        String codigo = conviteService.gerarOuObterConvite(rachaBasquete.getId(), false, admin).codigo();
        Usuario lucas = criarUsuario("lucas_99");
        Usuario pedro = criarUsuario("pedro_01");

        // Posição de futebol num racha de basquete -> 400
        assertThrows(RegraNegocioException.class, () -> conviteService.solicitarEntrada(
                codigo, new SolicitarEntradaDTO(TipoSolicitacao.NOVO_PERFIL, null, "Lucas", "GOLEIRO"), lucas));

        SolicitacaoEntradaResponseDTO pedidoLucas = conviteService.solicitarEntrada(
                codigo, new SolicitarEntradaDTO(TipoSolicitacao.NOVO_PERFIL, null, null, "ALA"), lucas);
        assertEquals("lucas_99", pedidoLucas.nomePerfilAlvo());
        assertEquals(Posicao.ALA, pedidoLucas.posicao());

        RachaMemberResponseDTO membroCriado = conviteService.aprovarSolicitacao(rachaBasquete.getId(), pedidoLucas.id(), admin);
        assertEquals(lucas.getId(), membroCriado.usuarioId());
        assertEquals("lucas_99", membroCriado.nomeJogador());
        assertEquals(Posicao.ALA, membroCriado.posicao());
        assertEquals(3.0f, membroCriado.nota());
        assertEquals(RachaRole.PLAYER, membroCriado.papel());

        // Recusa permite nova solicitação depois e não adiciona o membro
        SolicitacaoEntradaResponseDTO pedidoPedro = conviteService.solicitarEntrada(
                codigo, new SolicitarEntradaDTO(TipoSolicitacao.NOVO_PERFIL, null, "Pedro", "PIVO"), pedro);
        conviteService.recusarSolicitacao(rachaBasquete.getId(), pedidoPedro.id(), admin);
        assertTrue(membersStore.stream().noneMatch(m -> pedro.getId().equals(m.getUser() != null ? m.getUser().getId() : null)));
    }

    @Test
    void deveRemoverSolicitacoesAoExcluirMembroVirtual() {
        RachaMember virtual = criarPerfilVirtual("Carlos", Posicao.PIVO, 4.0f);
        String codigo = conviteService.gerarOuObterConvite(rachaBasquete.getId(), false, admin).codigo();
        Usuario interessado = criarUsuario("carlos_real");

        conviteService.solicitarEntrada(
                codigo, new SolicitarEntradaDTO(TipoSolicitacao.REIVINDICAR, virtual.getId(), null, null), interessado);
        assertEquals(1, solicitacoesStore.size());

        rachaService.removerJogador(rachaBasquete.getId(), virtual.getId(), admin);
        assertEquals(0, solicitacoesStore.size());
        assertTrue(membersStore.stream().noneMatch(m -> m.getId().equals(virtual.getId())));
    }
}
