package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.EquilibrarTimesRequestDTO;
import br.com.rachaplus.api.application.dto.EquilibrarTimesResponseDTO;
import br.com.rachaplus.api.application.dto.JogadorTimeDTO;
import br.com.rachaplus.api.application.dto.TimeGeradoDTO;
import br.com.rachaplus.api.domain.Esporte;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.PrioridadeEquilibrio;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.exception.AcessoNegadoException;
import br.com.rachaplus.api.domain.exception.RecursoNaoEncontradoException;
import br.com.rachaplus.api.domain.exception.RegraNegocioException;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class EquilibrioTimesService {

    private static final Map<Esporte, Set<Integer>> FORMATOS_PERMITIDOS = Map.of(
            Esporte.FUTEBOL, Set.of(5, 6, 7, 8, 11),
            Esporte.BASQUETE, Set.of(2, 3, 4, 5),
            Esporte.VOLEI, Set.of(2, 4, 5, 6)
    );

    private static final double EPSILON = 1e-6;
    private static final int MAX_REFINAMENTO_ITERACOES = 200;

    private final RachaRepository rachaRepository;
    private final RachaMemberRepository rachaMemberRepository;
    private final Random random;

    @Autowired
    public EquilibrioTimesService(RachaRepository rachaRepository,
                                  RachaMemberRepository rachaMemberRepository) {
        this(rachaRepository, rachaMemberRepository, new Random());
    }

    public EquilibrioTimesService(RachaRepository rachaRepository,
                                  RachaMemberRepository rachaMemberRepository,
                                  Random random) {
        this.rachaRepository = rachaRepository;
        this.rachaMemberRepository = rachaMemberRepository;
        this.random = random;
    }

    public EquilibrarTimesResponseDTO equilibrarTimes(UUID rachaId,
                                                      EquilibrarTimesRequestDTO dto,
                                                      Usuario requester) {
        Racha racha = rachaRepository.findById(rachaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Racha não encontrado"));

        if (requester == null || !rachaMemberRepository.existsByRachaIdAndUserId(rachaId, requester.getId())) {
            throw new AcessoNegadoException("Acesso negado: você não é membro deste racha");
        }

        Esporte esporte = Esporte.deTexto(racha.getEsporte());
        if (esporte == null) {
            throw new RegraNegocioException("esporte", "O racha não possui um esporte válido definido");
        }

        int porTime = validarFormato(dto, esporte);
        Map<UUID, Posicao> posicoesTemp = validarPosicoesTemporarias(dto.posicoesTemporarias(), esporte);
        List<RachaMember> confirmados = validarEBuscarConfirmados(rachaId, dto.jogadoresConfirmadosIds(), porTime);
        if (!posicoesTemp.isEmpty()) {
            confirmados = confirmados.stream()
                    .map(m -> aplicarPosicaoTemporaria(m, posicoesTemp))
                    .toList();
        }
        Map<UUID, Integer> partidasPorJogador = validarPartidasJogadas(dto.partidasJogadas());
        PrioridadeEquilibrio prioridade = dto.prioridadeEquilibrio() != null
                ? dto.prioridadeEquilibrio()
                : PrioridadeEquilibrio.POSICAO_E_NOTA;

        Set<UUID> confirmadosSet = confirmados.stream()
                .map(RachaMember::getId)
                .collect(Collectors.toSet());
        Map<UUID, RachaMember> confirmadosPorId = confirmados.stream()
                .collect(Collectors.toMap(RachaMember::getId, m -> m));

        List<List<RachaMember>> timesTravados = validarEMontarTimesTravados(
                dto.timesTravados(), porTime, confirmadosSet, confirmadosPorId
        );

        Set<UUID> idsTravados = timesTravados.stream()
                .flatMap(List::stream)
                .map(RachaMember::getId)
                .collect(Collectors.toSet());

        List<RachaMember> jogadoresLivres = confirmados.stream()
                .filter(m -> !idsTravados.contains(m.getId()))
                .toList();

        int qtdTimesLivres = jogadoresLivres.size() / porTime;
        int qtdDeFora = jogadoresLivres.size() % porTime;

        List<Posicao> posicoesCriticas = resolverPosicoesCriticas(esporte, porTime, prioridade);
        SelecaoExcedentes selecao = separarExcedentes(
                jogadoresLivres, qtdTimesLivres, qtdDeFora, partidasPorJogador, posicoesCriticas
        );

        List<List<RachaMember>> timesLivres = balancearTimesLivres(
                selecao.titulares(), qtdTimesLivres, porTime, posicoesCriticas, prioridade
        );

        List<TimeGeradoDTO> timesGerados = new ArrayList<>(timesTravados.size() + timesLivres.size());
        int numeroTime = 1;
        for (List<RachaMember> travado : timesTravados) {
            timesGerados.add(montarTimeDTO("Time " + numeroTime++, true, travado));
        }
        for (List<RachaMember> livre : timesLivres) {
            timesGerados.add(montarTimeDTO("Time " + numeroTime++, false, livre));
        }

        TimeGeradoDTO deForaDto = selecao.deFora().isEmpty()
                ? null
                : montarTimeDTO("De fora", false, selecao.deFora());

        return new EquilibrarTimesResponseDTO(timesGerados, deForaDto);
    }

    private int validarFormato(EquilibrarTimesRequestDTO dto, Esporte esporte) {
        if (dto == null || dto.jogadoresPorTime() == null) {
            throw new RegraNegocioException("jogadoresPorTime", "Informe a quantidade de jogadores por time");
        }

        int porTime = dto.jogadoresPorTime();
        Set<Integer> permitidos = FORMATOS_PERMITIDOS.getOrDefault(esporte, Set.of());
        if (!permitidos.contains(porTime)) {
            throw new RegraNegocioException("jogadoresPorTime",
                    "Formato " + porTime + "x" + porTime + " inválido para " + esporte
                            + ". Formatos permitidos: " + permitidos.stream().sorted().toList());
        }
        return porTime;
    }

    private List<RachaMember> validarEBuscarConfirmados(UUID rachaId,
                                                        List<UUID> idsEnviados,
                                                        int porTime) {
        if (idsEnviados == null || idsEnviados.isEmpty()) {
            throw new RegraNegocioException("jogadoresConfirmadosIds",
                    "Informe os jogadores confirmados para equilibrar os times");
        }

        Set<UUID> idsUnicos = new HashSet<>();
        for (UUID id : idsEnviados) {
            if (id == null) {
                throw new RegraNegocioException("jogadoresConfirmadosIds",
                        "A lista de jogadores confirmados não pode conter IDs nulos");
            }
            if (!idsUnicos.add(id)) {
                throw new RegraNegocioException("jogadoresConfirmadosIds",
                        "A lista de jogadores confirmados contém IDs duplicados");
            }
        }

        Map<UUID, RachaMember> membrosDoRacha = rachaMemberRepository.findAllByRachaId(rachaId)
                .stream()
                .collect(Collectors.toMap(RachaMember::getId, m -> m));

        List<RachaMember> confirmados = new ArrayList<>(idsEnviados.size());
        for (UUID id : idsEnviados) {
            RachaMember membro = membrosDoRacha.get(id);
            if (membro == null) {
                throw new RegraNegocioException("jogadoresConfirmadosIds",
                        "Jogador " + id + " não pertence a este racha");
            }
            confirmados.add(membro);
        }

        int minimoExigido = 2 * porTime;
        if (confirmados.size() < minimoExigido) {
            throw new RegraNegocioException("jogadoresConfirmadosIds",
                    "São necessários pelo menos " + minimoExigido
                            + " jogadores confirmados para formar 2 times no formato " + porTime + "x" + porTime);
        }

        return confirmados;
    }

    private Map<UUID, Posicao> validarPosicoesTemporarias(Map<UUID, String> posicoesTemporarias, Esporte esporte) {
        if (posicoesTemporarias == null || posicoesTemporarias.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Posicao> resultado = new LinkedHashMap<>();
        for (var entry : posicoesTemporarias.entrySet()) {
            UUID memberId = entry.getKey();
            String valor = entry.getValue();
            if (memberId == null) {
                throw new RegraNegocioException("posicoesTemporarias", "ID do jogador não pode ser nulo");
            }
            if (valor == null || valor.isBlank()) {
                throw new RegraNegocioException("posicoesTemporarias", "Posição temporária não pode ser vazia");
            }
            Posicao posicao;
            try {
                posicao = Posicao.valueOf(valor.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                posicao = null;
            }
            if (posicao == null || !posicao.pertenceA(esporte)) {
                throw new RegraNegocioException("posicoesTemporarias",
                        "Posição temporária inválida para " + esporte + ". Posições válidas: " + Posicao.doEsporte(esporte));
            }
            resultado.put(memberId, posicao);
        }
        return resultado;
    }

    private RachaMember aplicarPosicaoTemporaria(RachaMember original, Map<UUID, Posicao> posicoesTemp) {
        Posicao posTemp = posicoesTemp.get(original.getId());
        if (posTemp == null || posTemp == original.getPosicao()) {
            return original;
        }
        // Cria cópia em memória para evitar que o dirty-checking do JPA persista a posição temporária no banco
        RachaMember copia = new RachaMember();
        copia.setId(original.getId());
        copia.setRacha(original.getRacha());
        copia.setUser(original.getUser());
        copia.setNome(original.getNome());
        copia.setRachaRating(original.getRachaRating());
        copia.setRole(original.getRole());
        copia.setPosicao(posTemp);
        return copia;
    }

    private Map<UUID, Integer> validarPartidasJogadas(Map<UUID, Integer> partidasJogadas) {
        if (partidasJogadas == null || partidasJogadas.isEmpty()) {
            return Map.of();
        }
        for (var entry : partidasJogadas.entrySet()) {
            Integer qtd = entry.getValue();
            if (qtd != null && qtd < 0) {
                throw new RegraNegocioException("partidasJogadas",
                        "A contagem de partidas jogadas não pode ser negativa");
            }
        }
        return partidasJogadas;
    }

    private List<List<RachaMember>> validarEMontarTimesTravados(List<List<UUID>> timesTravados,
                                                                int porTime,
                                                                Set<UUID> confirmadosSet,
                                                                Map<UUID, RachaMember> confirmadosPorId) {
        if (timesTravados == null || timesTravados.isEmpty()) {
            return List.of();
        }

        Set<UUID> jaUsados = new HashSet<>();
        List<List<RachaMember>> resultado = new ArrayList<>(timesTravados.size());

        for (List<UUID> idsTime : timesTravados) {
            if (idsTime == null || idsTime.size() != porTime) {
                throw new RegraNegocioException("timesTravados",
                        "Cada time travado deve conter exatamente " + porTime + " jogadores");
            }
            List<RachaMember> integrantes = new ArrayList<>(porTime);
            for (UUID id : idsTime) {
                if (id == null || !confirmadosSet.contains(id)) {
                    throw new RegraNegocioException("timesTravados",
                            "Todos os jogadores de um time travado devem estar na lista de confirmados");
                }
                if (!jaUsados.add(id)) {
                    throw new RegraNegocioException("timesTravados",
                            "Um jogador não pode aparecer repetido ou em mais de um time travado");
                }
                integrantes.add(confirmadosPorId.get(id));
            }
            resultado.add(integrantes);
        }

        return resultado;
    }

    private List<Posicao> resolverPosicoesCriticas(Esporte esporte,
                                                   int porTime,
                                                   PrioridadeEquilibrio prioridade) {
        if (prioridade == PrioridadeEquilibrio.APENAS_NOTA) {
            return List.of();
        }
        if (esporte == Esporte.FUTEBOL) {
            return List.of(Posicao.GOLEIRO);
        }
        if (esporte == Esporte.VOLEI && porTime == 6) {
            return List.of(Posicao.LEVANTADOR, Posicao.LIBERO);
        }
        return List.of();
    }

    private SelecaoExcedentes separarExcedentes(List<RachaMember> livres,
                                                int qtdTimesLivres,
                                                int qtdDeFora,
                                                Map<UUID, Integer> partidasPorJogador,
                                                List<Posicao> posicoesCriticas) {
        if (qtdDeFora <= 0) {
            return new SelecaoExcedentes(new ArrayList<>(livres), List.of());
        }

        if (qtdTimesLivres == 0) {
            return new SelecaoExcedentes(List.of(), new ArrayList<>(livres));
        }

        Set<Posicao> criticasSet = posicoesCriticas.isEmpty()
                ? Set.of()
                : EnumSet.copyOf(posicoesCriticas);

        Map<Posicao, Integer> restantesCriticos = new EnumMap<>(Posicao.class);
        for (RachaMember m : livres) {
            if (m.getPosicao() != null && criticasSet.contains(m.getPosicao())) {
                restantesCriticos.merge(m.getPosicao(), 1, Integer::sum);
            }
        }

        // Agrupa por quantidade de partidas jogadas em ordem decrescente:
        // quem jogou mais sai primeiro; quem tem 0 partidas só vai se não houver ninguém com 1+
        TreeMap<Integer, List<RachaMember>> porPartidasDesc = new TreeMap<>(Comparator.reverseOrder());
        for (RachaMember m : livres) {
            int jogos = Math.max(0, partidasPorJogador.getOrDefault(m.getId(), 0));
            porPartidasDesc.computeIfAbsent(jogos, k -> new ArrayList<>()).add(m);
        }

        Set<UUID> selecionadosDeFora = new HashSet<>();
        List<RachaMember> deFora = new ArrayList<>(qtdDeFora);

        for (List<RachaMember> grupo : porPartidasDesc.values()) {
            int faltam = qtdDeFora - deFora.size();
            if (faltam <= 0) {
                break;
            }

            List<RachaMember> candidatos = new ArrayList<>(grupo);
            Collections.shuffle(candidatos, random);

            if (candidatos.size() <= faltam) {
                for (RachaMember c : candidatos) {
                    deFora.add(c);
                    selecionadosDeFora.add(c.getId());
                    if (c.getPosicao() != null && criticasSet.contains(c.getPosicao())) {
                        restantesCriticos.merge(c.getPosicao(), -1, Integer::sum);
                    }
                }
                continue;
            }

            if (criticasSet.isEmpty()) {
                for (int i = 0; i < faltam; i++) {
                    RachaMember escolhido = candidatos.get(i);
                    deFora.add(escolhido);
                    selecionadosDeFora.add(escolhido.getId());
                }
                continue;
            }

            // Dentro do mesmo nível de partidas:
            // 1) Não críticos; 2) Críticos com sobra (> qtdTimesLivres); 3) Críticos escassos
            List<RachaMember> naoCriticos = new ArrayList<>();
            List<RachaMember> criticosCandidatos = new ArrayList<>();
            for (RachaMember c : candidatos) {
                if (c.getPosicao() != null && criticasSet.contains(c.getPosicao())) {
                    criticosCandidatos.add(c);
                } else {
                    naoCriticos.add(c);
                }
            }

            for (RachaMember nc : naoCriticos) {
                if (deFora.size() >= qtdDeFora) break;
                deFora.add(nc);
                selecionadosDeFora.add(nc.getId());
            }

            List<RachaMember> criticosEscassos = new ArrayList<>();
            for (RachaMember cr : criticosCandidatos) {
                if (deFora.size() >= qtdDeFora) break;
                Posicao pos = cr.getPosicao();
                int disponiveis = restantesCriticos.getOrDefault(pos, 0);
                if (disponiveis > qtdTimesLivres) {
                    deFora.add(cr);
                    selecionadosDeFora.add(cr.getId());
                    restantesCriticos.put(pos, disponiveis - 1);
                } else {
                    criticosEscassos.add(cr);
                }
            }

            for (RachaMember cr : criticosEscassos) {
                if (deFora.size() >= qtdDeFora) break;
                deFora.add(cr);
                selecionadosDeFora.add(cr.getId());
                Posicao pos = cr.getPosicao();
                restantesCriticos.merge(pos, -1, Integer::sum);
            }
        }

        List<RachaMember> titulares = livres.stream()
                .filter(m -> !selecionadosDeFora.contains(m.getId()))
                .toList();

        return new SelecaoExcedentes(titulares, deFora);
    }

    private List<List<RachaMember>> balancearTimesLivres(List<RachaMember> titulares,
                                                         int qtdTimesLivres,
                                                         int porTime,
                                                         List<Posicao> posicoesCriticas,
                                                         PrioridadeEquilibrio prioridade) {
        if (qtdTimesLivres <= 0) {
            return List.of();
        }
        if (qtdTimesLivres == 1) {
            return List.of(new ArrayList<>(titulares));
        }

        List<List<RachaMember>> times = new ArrayList<>(qtdTimesLivres);
        for (int i = 0; i < qtdTimesLivres; i++) {
            times.add(new ArrayList<>(porTime));
        }

        if (prioridade == PrioridadeEquilibrio.APENAS_NOTA) {
            List<RachaMember> ordenados = new ArrayList<>(titulares);
            Collections.shuffle(ordenados, random);
            ordenados.sort(Comparator.comparingDouble(RachaMember::getRachaRating).reversed());

            for (RachaMember atleta : ordenados) {
                int melhorIdx = escolherMelhorTimePorNota(times, porTime);
                times.get(melhorIdx).add(atleta);
            }

            refinarComPairwiseSwaps(times, posicoesCriticas, false);
            return times;
        }

        // Agrupa por posição (críticas primeiro na ordem definida, null por último)
        Map<Posicao, List<RachaMember>> porPosicao = new LinkedHashMap<>();
        for (RachaMember m : titulares) {
            porPosicao.computeIfAbsent(m.getPosicao(), k -> new ArrayList<>()).add(m);
        }

        List<Posicao> ordemPosicoes = new ArrayList<>(porPosicao.keySet());
        ordemPosicoes.sort((p1, p2) -> {
            int idxCrit1 = p1 == null ? -1 : posicoesCriticas.indexOf(p1);
            int idxCrit2 = p2 == null ? -1 : posicoesCriticas.indexOf(p2);
            if (idxCrit1 >= 0 && idxCrit2 < 0) return -1;
            if (idxCrit2 >= 0 && idxCrit1 < 0) return 1;
            if (idxCrit1 >= 0) return Integer.compare(idxCrit1, idxCrit2);
            if (p1 == null && p2 != null) return 1;
            if (p2 == null && p1 != null) return -1;
            if (p1 == null) return 0;
            return Integer.compare(p1.ordinal(), p2.ordinal());
        });

        for (Posicao pos : ordemPosicoes) {
            List<RachaMember> atletas = porPosicao.get(pos);
            Collections.shuffle(atletas, random);
            atletas.sort(Comparator.comparingDouble(RachaMember::getRachaRating).reversed());

            for (RachaMember atleta : atletas) {
                int melhorIdx = escolherMelhorTimePorPosicaoENota(times, pos, porTime);
                times.get(melhorIdx).add(atleta);
            }
        }

        refinarComPairwiseSwaps(times, posicoesCriticas, true);
        return times;
    }

    private int escolherMelhorTimePorNota(List<List<RachaMember>> times, int porTime) {
        int melhorIdx = -1;
        double menorSomaOvr = Double.MAX_VALUE;
        int menorTamanho = Integer.MAX_VALUE;

        for (int i = 0; i < times.size(); i++) {
            List<RachaMember> time = times.get(i);
            if (time.size() >= porTime) {
                continue;
            }

            double soma = somaOvr(time);
            int tamanho = time.size();

            if (soma < menorSomaOvr - EPSILON
                    || (Math.abs(soma - menorSomaOvr) <= EPSILON && tamanho < menorTamanho)) {
                melhorIdx = i;
                menorSomaOvr = soma;
                menorTamanho = tamanho;
            }
        }

        return melhorIdx;
    }

    private int escolherMelhorTimePorPosicaoENota(List<List<RachaMember>> times, Posicao posicao, int porTime) {
        int melhorIdx = -1;
        long menorQtdPos = Long.MAX_VALUE;
        double menorSomaOvr = Double.MAX_VALUE;
        int menorTamanho = Integer.MAX_VALUE;

        for (int i = 0; i < times.size(); i++) {
            List<RachaMember> time = times.get(i);
            if (time.size() >= porTime) {
                continue;
            }

            long qtdPos = posicao == null ? 0 : time.stream().filter(m -> m.getPosicao() == posicao).count();
            double soma = somaOvr(time);
            int tamanho = time.size();

            if (qtdPos < menorQtdPos
                    || (qtdPos == menorQtdPos && soma < menorSomaOvr - EPSILON)
                    || (qtdPos == menorQtdPos && Math.abs(soma - menorSomaOvr) <= EPSILON && tamanho < menorTamanho)) {
                melhorIdx = i;
                menorQtdPos = qtdPos;
                menorSomaOvr = soma;
                menorTamanho = tamanho;
            }
        }

        return melhorIdx;
    }

    private void refinarComPairwiseSwaps(List<List<RachaMember>> times,
                                         List<Posicao> posicoesCriticas,
                                         boolean respeitarPosicoes) {
        if (!respeitarPosicoes) {
            for (int iter = 0; iter < MAX_REFINAMENTO_ITERACOES; iter++) {
                if (!tentarMelhorTroca(times, posicoesCriticas, false, false)) {
                    break;
                }
            }
            return;
        }

        for (int iter = 0; iter < MAX_REFINAMENTO_ITERACOES; iter++) {
            boolean melhorou = tentarMelhorTroca(times, posicoesCriticas, true, true);
            if (!melhorou && calcularSpread(times) > 0.5 + EPSILON) {
                melhorou = tentarMelhorTroca(times, posicoesCriticas, false, true);
            }
            if (!melhorou) {
                break;
            }
        }
    }

    private boolean tentarMelhorTroca(List<List<RachaMember>> times,
                                      List<Posicao> posicoesCriticas,
                                      boolean apenasMesmaPosicao,
                                      boolean respeitarPosicoes) {
        double spreadAtual = calcularSpread(times);
        double desvioAtual = calcularSomaQuadradosDesvio(times);

        double melhorSpread = spreadAtual;
        double melhorDesvio = desvioAtual;
        int bestTA = -1, bestIdxA = -1, bestTB = -1, bestIdxB = -1;

        for (int tA = 0; tA < times.size(); tA++) {
            for (int tB = tA + 1; tB < times.size(); tB++) {
                List<RachaMember> timeA = times.get(tA);
                List<RachaMember> timeB = times.get(tB);

                for (int i = 0; i < timeA.size(); i++) {
                    for (int j = 0; j < timeB.size(); j++) {
                        RachaMember a = timeA.get(i);
                        RachaMember b = timeB.get(j);

                        if (respeitarPosicoes) {
                            if (apenasMesmaPosicao) {
                                if (a.getPosicao() != b.getPosicao()) {
                                    continue;
                                }
                            } else if (!trocaTaticamenteValida(timeA, timeB, a, b, posicoesCriticas)) {
                                continue;
                            }
                        }

                        timeA.set(i, b);
                        timeB.set(j, a);

                        double novoSpread = calcularSpread(times);
                        double novoDesvio = calcularSomaQuadradosDesvio(times);

                        if (novoSpread < melhorSpread - EPSILON
                                || (Math.abs(novoSpread - melhorSpread) <= EPSILON
                                && novoDesvio < melhorDesvio - EPSILON)) {
                            melhorSpread = novoSpread;
                            melhorDesvio = novoDesvio;
                            bestTA = tA;
                            bestIdxA = i;
                            bestTB = tB;
                            bestIdxB = j;
                        }

                        timeA.set(i, a);
                        timeB.set(j, b);
                    }
                }
            }
        }

        if (bestTA != -1) {
            RachaMember a = times.get(bestTA).get(bestIdxA);
            RachaMember b = times.get(bestTB).get(bestIdxB);
            times.get(bestTA).set(bestIdxA, b);
            times.get(bestTB).set(bestIdxB, a);
            return true;
        }
        return false;
    }

    private boolean trocaTaticamenteValida(List<RachaMember> timeA,
                                           List<RachaMember> timeB,
                                           RachaMember a,
                                           RachaMember b,
                                           List<Posicao> posicoesCriticas) {
        Posicao posA = a.getPosicao();
        Posicao posB = b.getPosicao();
        if (posA == posB) {
            return true;
        }
        if (posA != null && posicoesCriticas.contains(posA) && contarPosicao(timeA, posA) <= 1) {
            return false;
        }
        if (posB != null && posicoesCriticas.contains(posB) && contarPosicao(timeB, posB) <= 1) {
            return false;
        }

        int aPosA = contarPosicao(timeA, posA);
        int bPosA = contarPosicao(timeB, posA);
        int aPosB = contarPosicao(timeA, posB);
        int bPosB = contarPosicao(timeB, posB);

        int desequilibrioAntes = Math.abs(aPosA - bPosA) + Math.abs(aPosB - bPosB);
        int desequilibrioDepois = Math.abs((aPosA - 1) - (bPosA + 1)) + Math.abs((aPosB + 1) - (bPosB - 1));
        return desequilibrioDepois <= desequilibrioAntes;
    }

    private int contarPosicao(List<RachaMember> time, Posicao pos) {
        int count = 0;
        for (RachaMember m : time) {
            if (m.getPosicao() == pos) {
                count++;
            }
        }
        return count;
    }

    private double calcularSpread(List<List<RachaMember>> times) {
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (List<RachaMember> t : times) {
            double s = somaOvr(t);
            if (s < min) min = s;
            if (s > max) max = s;
        }
        return max - min;
    }

    private double calcularSomaQuadradosDesvio(List<List<RachaMember>> times) {
        double media = times.stream().mapToDouble(this::somaOvr).average().orElse(0.0);
        double acc = 0.0;
        for (List<RachaMember> t : times) {
            double diff = somaOvr(t) - media;
            acc += diff * diff;
        }
        return acc;
    }

    private double somaOvr(List<RachaMember> integrantes) {
        double soma = 0.0;
        for (RachaMember m : integrantes) {
            soma += m.getRachaRating();
        }
        return soma;
    }

    private float calcularMediaArredondada(List<RachaMember> integrantes) {
        if (integrantes.isEmpty()) {
            return 0.0f;
        }
        double media = somaOvr(integrantes) / integrantes.size();
        return Math.round(media * 10f) / 10f;
    }

    private TimeGeradoDTO montarTimeDTO(String nome, boolean travado, List<RachaMember> integrantes) {
        List<JogadorTimeDTO> jogadores = integrantes.stream()
                .map(JogadorTimeDTO::new)
                .toList();
        return new TimeGeradoDTO(nome, calcularMediaArredondada(integrantes), travado, jogadores);
    }

    private record SelecaoExcedentes(List<RachaMember> titulares, List<RachaMember> deFora) {
    }
}
