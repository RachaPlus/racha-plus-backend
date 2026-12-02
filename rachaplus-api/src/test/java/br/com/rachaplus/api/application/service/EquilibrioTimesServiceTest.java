package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.EquilibrarTimesRequestDTO;
import br.com.rachaplus.api.application.dto.EquilibrarTimesResponseDTO;
import br.com.rachaplus.api.application.dto.JogadorTimeDTO;
import br.com.rachaplus.api.application.dto.TimeGeradoDTO;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.PrioridadeEquilibrio;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.exception.AcessoNegadoException;
import br.com.rachaplus.api.domain.exception.RecursoNaoEncontradoException;
import br.com.rachaplus.api.domain.exception.RegraNegocioException;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class EquilibrioTimesServiceTest {

    private final Map<UUID, Racha> rachasStore = new LinkedHashMap<>();
    private final List<RachaMember> membersStore = new ArrayList<>();

    private EquilibrioTimesService equilibrioService;
    private Usuario admin;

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

        equilibrioService = new EquilibrioTimesService(rachaRepository, rachaMemberRepository, new Random(42));

        admin = new Usuario();
        admin.setId(UUID.randomUUID());
        admin.setUsername("admin_racha");
    }

    private Racha criarRachaComAdmin(String nome, String esporte) {
        Racha racha = new Racha();
        racha.setId(UUID.randomUUID());
        racha.setNome(nome);
        racha.setEsporte(esporte);
        rachasStore.put(racha.getId(), racha);

        RachaMember adminMember = new RachaMember();
        adminMember.setId(UUID.randomUUID());
        adminMember.setRacha(racha);
        adminMember.setUser(admin);
        adminMember.setNome(admin.getNomeUsuario());
        adminMember.setRole(RachaRole.ADMIN);
        adminMember.setRachaRating(4.0f);
        membersStore.add(adminMember);

        return racha;
    }

    private RachaMember addJogador(Racha racha, String nome, Posicao posicao, float nota) {
        RachaMember m = new RachaMember();
        m.setId(UUID.randomUUID());
        m.setRacha(racha);
        m.setNome(nome);
        m.setPosicao(posicao);
        m.setRole(RachaRole.PLAYER);
        m.setRachaRating(nota);
        membersStore.add(m);
        return m;
    }

    @Test
    void deveValidarFormatoPorEsporteEMinimoDeJogadores() {
        Racha basquete = criarRachaComAdmin("Basquete", "BASQUETE");
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            ids.add(addJogador(basquete, "J" + i, Posicao.ALA, 4.0f).getId());
        }

        // Formato 7 inválido para BASQUETE -> 400
        assertThrows(RegraNegocioException.class, () ->
                equilibrioService.equilibrarTimes(basquete.getId(), new EquilibrarTimesRequestDTO(ids, 7), admin));

        // Apenas 5 confirmados para 3x3 (mínimo = 6) -> 400
        assertThrows(RegraNegocioException.class, () ->
                equilibrioService.equilibrarTimes(basquete.getId(), new EquilibrarTimesRequestDTO(ids.subList(0, 5), 3), admin));

        // ID duplicado -> 400
        List<UUID> comDuplicado = new ArrayList<>(ids);
        comDuplicado.add(ids.getFirst());
        assertThrows(RegraNegocioException.class, () ->
                equilibrioService.equilibrarTimes(basquete.getId(), new EquilibrarTimesRequestDTO(comDuplicado, 3), admin));

        // Racha inexistente -> 404
        assertThrows(RecursoNaoEncontradoException.class, () ->
                equilibrioService.equilibrarTimes(UUID.randomUUID(), new EquilibrarTimesRequestDTO(ids, 3), admin));

        // Não membro -> 403
        Usuario intruso = new Usuario();
        intruso.setId(UUID.randomUUID());
        assertThrows(AcessoNegadoException.class, () ->
                equilibrioService.equilibrarTimes(basquete.getId(), new EquilibrarTimesRequestDTO(ids, 3), intruso));
    }

    @Test
    void deveEquilibrarBasquete3x3Com12JogadoresSemDeFora() {
        Racha basquete = criarRachaComAdmin("Basquete 3x3", "BASQUETE");
        List<RachaMember> jogadores = List.of(
                addJogador(basquete, "Gustavo", Posicao.PIVO, 5.0f),
                addJogador(basquete, "Davi", Posicao.ALA, 4.0f),
                addJogador(basquete, "Rafael", Posicao.ARMADOR, 4.0f),
                addJogador(basquete, "Isaac", Posicao.ARMADOR, 4.5f),
                addJogador(basquete, "Marcos", Posicao.ALA, 4.0f),
                addJogador(basquete, "João", Posicao.PIVO, 4.0f),
                addJogador(basquete, "Pedro", Posicao.ARMADOR, 3.5f),
                addJogador(basquete, "Lucas", Posicao.ALA, 4.5f),
                addJogador(basquete, "Bruno", Posicao.PIVO, 3.5f),
                addJogador(basquete, "Thiago", Posicao.ARMADOR, 4.5f),
                addJogador(basquete, "Diego", Posicao.ALA, 3.5f),
                addJogador(basquete, "Caio", Posicao.PIVO, 4.5f)
        );

        List<UUID> ids = jogadores.stream().map(RachaMember::getId).toList();
        EquilibrarTimesResponseDTO resp = equilibrioService.equilibrarTimes(
                basquete.getId(), new EquilibrarTimesRequestDTO(ids, 3), admin);

        assertEquals(4, resp.times().size());
        assertNull(resp.deFora());

        Set<UUID> escalados = new HashSet<>();
        double minMedia = Double.MAX_VALUE;
        double maxMedia = -Double.MAX_VALUE;

        for (int i = 0; i < 4; i++) {
            TimeGeradoDTO t = resp.times().get(i);
            assertEquals("Time " + (i + 1), t.nome());
            assertFalse(t.travado());
            assertEquals(3, t.jogadores().size());
            t.jogadores().forEach(j -> escalados.add(j.id()));
            minMedia = Math.min(minMedia, t.mediaNota());
            maxMedia = Math.max(maxMedia, t.mediaNota());

            // Todos os times têm as 3 posições distribuídas (1 PIVO, 1 ALA, 1 ARMADOR)
            Set<Posicao> posicoes = t.jogadores().stream().map(JogadorTimeDTO::posicao).collect(Collectors.toSet());
            assertEquals(3, posicoes.size());
        }

        assertEquals(12, escalados.size());
        assertTrue(maxMedia - minMedia <= 0.4, "Spread das médias deve ser mínimo: " + minMedia + ".." + maxMedia);
    }

    @Test
    void devePriorizarZeroPartidasEmVolei6x6Com22JogadoresEDeFora() {
        Racha volei = criarRachaComAdmin("Vôlei Sábado", "VOLEI");
        List<RachaMember> todos = new ArrayList<>();
        List<Posicao> cicloPosicoes = List.of(
                Posicao.LEVANTADOR, Posicao.PONTEIRO, Posicao.PONTEIRO,
                Posicao.CENTRAL, Posicao.OPOSTO, Posicao.LIBERO
        );

        for (int i = 0; i < 22; i++) {
            todos.add(addJogador(volei, "V" + i, cicloPosicoes.get(i % cicloPosicoes.size()), 3.0f + (i % 5) * 0.5f));
        }

        // Primeiros 6 jogadores têm 2 partidas, próximos 10 têm 1 partida, últimos 6 nunca jogaram (0 partidas)
        Map<UUID, Integer> partidasJogadas = new HashMap<>();
        Set<UUID> zeroPartidas = new HashSet<>();
        Set<UUID> duasPartidas = new HashSet<>();
        for (int i = 0; i < 22; i++) {
            UUID id = todos.get(i).getId();
            if (i < 6) {
                partidasJogadas.put(id, 2);
                duasPartidas.add(id);
            } else if (i < 16) {
                partidasJogadas.put(id, 1);
            } else {
                partidasJogadas.put(id, 0);
                zeroPartidas.add(id);
            }
        }

        List<UUID> ids = todos.stream().map(RachaMember::getId).toList();
        EquilibrarTimesResponseDTO resp = equilibrioService.equilibrarTimes(
                volei.getId(), new EquilibrarTimesRequestDTO(ids, 6, null, partidasJogadas), admin);

        assertEquals(3, resp.times().size());
        assertNotNull(resp.deFora());
        assertEquals("De fora", resp.deFora().nome());
        assertFalse(resp.deFora().travado());
        assertEquals(4, resp.deFora().jogadores().size());

        // Todos que foram para "De fora" têm 2 partidas; nenhum de 0 partidas ficou de fora
        for (JogadorTimeDTO j : resp.deFora().jogadores()) {
            assertFalse(zeroPartidas.contains(j.id()), "Jogador com 0 partidas não pode ir para De fora");
            assertTrue(duasPartidas.contains(j.id()), "Excedentes devem sair do grupo com mais partidas");
        }
        for (TimeGeradoDTO t : resp.times()) {
            assertEquals(6, t.jogadores().size());
        }
    }

    @Test
    void deveManterTimeTravadoIntactoEEquilibrarRestantes() {
        Racha basquete = criarRachaComAdmin("Basquete", "BASQUETE");
        List<RachaMember> todos = List.of(
                addJogador(basquete, "Gustavo", Posicao.PIVO, 5.0f),
                addJogador(basquete, "Davi", Posicao.ALA, 4.0f),
                addJogador(basquete, "Rafael", Posicao.ARMADOR, 4.0f),
                addJogador(basquete, "Diego", Posicao.ALA, 4.0f),
                addJogador(basquete, "Isaac", Posicao.ARMADOR, 4.5f),
                addJogador(basquete, "Marcos", Posicao.ALA, 4.0f),
                addJogador(basquete, "João", Posicao.PIVO, 4.0f),
                addJogador(basquete, "Lucas", Posicao.PIVO, 3.5f),
                addJogador(basquete, "Pedro", Posicao.ARMADOR, 3.5f),
                addJogador(basquete, "Caio", Posicao.ALA, 4.5f)
        );

        List<UUID> time1Travado = List.of(todos.get(0).getId(), todos.get(1).getId(), todos.get(2).getId());
        Map<UUID, Integer> partidas = new HashMap<>();
        todos.forEach(m -> partidas.put(m.getId(), 1));
        partidas.put(todos.get(3).getId(), 3); // Diego tem mais partidas -> deve ir para De fora
        partidas.put(todos.get(6).getId(), 0); // João tem 0 partidas -> deve jogar

        List<UUID> confirmados = todos.stream().map(RachaMember::getId).toList();
        EquilibrarTimesResponseDTO resp = equilibrioService.equilibrarTimes(
                basquete.getId(),
                new EquilibrarTimesRequestDTO(confirmados, 3, List.of(time1Travado), partidas),
                admin
        );

        assertEquals(3, resp.times().size());
        assertNotNull(resp.deFora());
        assertEquals(1, resp.deFora().jogadores().size());
        assertEquals("Diego", resp.deFora().jogadores().getFirst().nomeJogador());

        TimeGeradoDTO t1 = resp.times().get(0);
        assertTrue(t1.travado());
        assertEquals(time1Travado, t1.jogadores().stream().map(JogadorTimeDTO::id).toList());
        assertEquals(4.3f, t1.mediaNota());

        assertFalse(resp.times().get(1).travado());
        assertFalse(resp.times().get(2).travado());
        assertEquals(3, resp.times().get(1).jogadores().size());
        assertEquals(3, resp.times().get(2).jogadores().size());
    }

    @Test
    void deveValidarTimesTravadosETempoNegativo() {
        Racha basquete = criarRachaComAdmin("Basquete", "BASQUETE");
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            ids.add(addJogador(basquete, "J" + i, Posicao.ALA, 4.0f).getId());
        }

        // Time travado com tamanho != jogadoresPorTime (2 != 3) -> 400
        assertThrows(RegraNegocioException.class, () -> equilibrioService.equilibrarTimes(
                basquete.getId(),
                new EquilibrarTimesRequestDTO(ids, 3, List.of(List.of(ids.get(0), ids.get(1))), null),
                admin));

        // Jogador duplicado em time travado -> 400
        assertThrows(RegraNegocioException.class, () -> equilibrioService.equilibrarTimes(
                basquete.getId(),
                new EquilibrarTimesRequestDTO(ids, 3, List.of(List.of(ids.get(0), ids.get(0), ids.get(1))), null),
                admin));

        // Jogador fora de confirmados em time travado -> 400
        assertThrows(RegraNegocioException.class, () -> equilibrioService.equilibrarTimes(
                basquete.getId(),
                new EquilibrarTimesRequestDTO(ids, 3, List.of(List.of(ids.get(0), ids.get(1), UUID.randomUUID())), null),
                admin));

        // partidasJogadas negativo -> 400
        assertThrows(RegraNegocioException.class, () -> equilibrioService.equilibrarTimes(
                basquete.getId(),
                new EquilibrarTimesRequestDTO(ids, 3, null, Map.of(ids.get(0), -1)),
                admin));
    }

    @Test
    void deveProtegerLevantadorELiberoEmVolei6x6ComDeFora() {
        Racha volei = criarRachaComAdmin("Vôlei 6x6", "VOLEI");
        List<RachaMember> todos = new ArrayList<>();
        // 2 Levantadores + 2 Líberos + 10 outros = 14 jogadores (2 times de 6 + 2 de fora)
        todos.add(addJogador(volei, "Lev1", Posicao.LEVANTADOR, 4.0f));
        todos.add(addJogador(volei, "Lev2", Posicao.LEVANTADOR, 4.0f));
        todos.add(addJogador(volei, "Lib1", Posicao.LIBERO, 4.0f));
        todos.add(addJogador(volei, "Lib2", Posicao.LIBERO, 4.0f));
        for (int i = 0; i < 10; i++) {
            todos.add(addJogador(volei, "Pont" + i, i % 2 == 0 ? Posicao.PONTEIRO : Posicao.CENTRAL, 4.0f));
        }

        List<UUID> ids = todos.stream().map(RachaMember::getId).toList();
        EquilibrarTimesResponseDTO resp = equilibrioService.equilibrarTimes(
                volei.getId(), new EquilibrarTimesRequestDTO(ids, 6), admin);

        assertEquals(2, resp.times().size());
        assertNotNull(resp.deFora());
        assertEquals(2, resp.deFora().jogadores().size());

        for (JogadorTimeDTO j : resp.deFora().jogadores()) {
            assertNotEquals(Posicao.LEVANTADOR, j.posicao(), "Levantador escasso não deve ir para De fora");
            assertNotEquals(Posicao.LIBERO, j.posicao(), "Líbero escasso não deve ir para De fora");
        }

        for (TimeGeradoDTO time : resp.times()) {
            assertEquals(1, time.jogadores().stream().filter(j -> j.posicao() == Posicao.LEVANTADOR).count());
            assertEquals(1, time.jogadores().stream().filter(j -> j.posicao() == Posicao.LIBERO).count());
        }
    }

    @Test
    void deveRespeitarPrioridadeApenasNotaQuandoSolicitado() {
        Racha futebol = criarRachaComAdmin("Futebol", "FUTEBOL");
        List<RachaMember> jogadores = List.of(
                addJogador(futebol, "Gol", Posicao.GOLEIRO, 5.0f),
                addJogador(futebol, "Mei", Posicao.MEIO_CAMPISTA, 1.0f),
                addJogador(futebol, "At1", Posicao.ATACANTE, 4.0f),
                addJogador(futebol, "At2", Posicao.ATACANTE, 4.0f),
                addJogador(futebol, "At3", Posicao.ATACANTE, 4.0f),
                addJogador(futebol, "At4", Posicao.ATACANTE, 4.0f),
                addJogador(futebol, "Zag1", Posicao.ZAGUEIRO, 2.0f),
                addJogador(futebol, "Zag2", Posicao.ZAGUEIRO, 2.0f),
                addJogador(futebol, "Zag3", Posicao.ZAGUEIRO, 2.0f),
                addJogador(futebol, "Zag4", Posicao.ZAGUEIRO, 2.0f)
        );
        List<UUID> ids = jogadores.stream().map(RachaMember::getId).toList();

        EquilibrarTimesResponseDTO porPosicao = equilibrioService.equilibrarTimes(
                futebol.getId(),
                new EquilibrarTimesRequestDTO(ids, 5, null, null, PrioridadeEquilibrio.POSICAO_E_NOTA),
                admin
        );
        for (TimeGeradoDTO t : porPosicao.times()) {
            assertEquals(2, t.jogadores().stream().filter(j -> j.posicao() == Posicao.ATACANTE).count());
            assertEquals(2, t.jogadores().stream().filter(j -> j.posicao() == Posicao.ZAGUEIRO).count());
        }

        EquilibrarTimesResponseDTO apenasNota = equilibrioService.equilibrarTimes(
                futebol.getId(),
                new EquilibrarTimesRequestDTO(ids, 5, null, null, PrioridadeEquilibrio.APENAS_NOTA),
                admin
        );
        assertEquals(2, apenasNota.times().size());
        assertEquals(3.0f, apenasNota.times().get(0).mediaNota());
        assertEquals(3.0f, apenasNota.times().get(1).mediaNota());
    }

    @Test
    void deveAplicarPosicoesTemporariasSemAlterarBancoEProtegerLiberoTemporario() {
        Racha volei = criarRachaComAdmin("Vôlei Sessão", "VOLEI");
        List<RachaMember> todos = new ArrayList<>();
        // 2 Levantadores, apenas 1 Líbero oficial, e 11 Ponteiros/Centrais (um Ponteiro assumirá LIBERO temporário -> 2 Líberos no total)
        todos.add(addJogador(volei, "Lev1", Posicao.LEVANTADOR, 4.0f));
        todos.add(addJogador(volei, "Lev2", Posicao.LEVANTADOR, 4.0f));
        todos.add(addJogador(volei, "Lib1", Posicao.LIBERO, 4.0f));
        RachaMember ponteiroQueViraLibero = addJogador(volei, "PontLibTemp", Posicao.PONTEIRO, 4.0f);
        todos.add(ponteiroQueViraLibero);
        for (int i = 0; i < 10; i++) {
            todos.add(addJogador(volei, "Jog" + i, i % 2 == 0 ? Posicao.PONTEIRO : Posicao.CENTRAL, 4.0f));
        }

        List<UUID> ids = todos.stream().map(RachaMember::getId).toList();
        Map<UUID, String> posicoesTemporarias = Map.of(ponteiroQueViraLibero.getId(), "libero");

        EquilibrarTimesResponseDTO resp = equilibrioService.equilibrarTimes(
                volei.getId(),
                new EquilibrarTimesRequestDTO(ids, 6, null, null, PrioridadeEquilibrio.POSICAO_E_NOTA, posicoesTemporarias),
                admin
        );

        assertEquals(2, resp.times().size());
        assertNotNull(resp.deFora());
        assertEquals(2, resp.deFora().jogadores().size());

        // Posição oficial no banco (memória persistida) NÃO pode ter mudado
        assertEquals(Posicao.PONTEIRO, ponteiroQueViraLibero.getPosicao());

        // Jogador com LIBERO temporário não pode ir para De fora e deve aparecer como LIBERO no time gerado
        for (JogadorTimeDTO j : resp.deFora().jogadores()) {
            assertNotEquals(ponteiroQueViraLibero.getId(), j.id(), "Líbero temporário escasso deve ser protegido de De fora");
        }
        JogadorTimeDTO tempNoTime = resp.times().stream()
                .flatMap(t -> t.jogadores().stream())
                .filter(j -> j.id().equals(ponteiroQueViraLibero.getId()))
                .findFirst()
                .orElseThrow();
        assertEquals(Posicao.LIBERO, tempNoTime.posicao());

        // Posição temporária inválida para o esporte -> 400 (RegraNegocioException)
        assertThrows(RegraNegocioException.class, () -> equilibrioService.equilibrarTimes(
                volei.getId(),
                new EquilibrarTimesRequestDTO(
                        ids, 6, null, null, PrioridadeEquilibrio.POSICAO_E_NOTA,
                        Map.of(ponteiroQueViraLibero.getId(), "GOLEIRO")
                ),
                admin
        ));
    }
}
