package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.AbrirVotacaoMvpDTO;
import br.com.rachaplus.api.application.dto.ApuracaoMvpItemDTO;
import br.com.rachaplus.api.application.dto.EstadoVotacaoMvpResponseDTO;
import br.com.rachaplus.api.application.dto.RankingMvpItemDTO;
import br.com.rachaplus.api.application.dto.RegistrarVotoMvpDTO;
import br.com.rachaplus.api.application.dto.VotacaoMvpResponseDTO;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class VotacaoMvpService {

    private static final int TITULO_MAX_LENGTH = 120;

    private final RachaRepository rachaRepository;
    private final RachaMemberRepository rachaMemberRepository;
    private final VotacaoMvpRepository votacaoMvpRepository;
    private final VotoMvpRepository votoMvpRepository;

    public VotacaoMvpService(RachaRepository rachaRepository,
                             RachaMemberRepository rachaMemberRepository,
                             VotacaoMvpRepository votacaoMvpRepository,
                             VotoMvpRepository votoMvpRepository) {
        this.rachaRepository = rachaRepository;
        this.rachaMemberRepository = rachaMemberRepository;
        this.votacaoMvpRepository = votacaoMvpRepository;
        this.votoMvpRepository = votoMvpRepository;
    }

    @Transactional
    public VotacaoMvpResponseDTO abrirVotacao(UUID rachaId, AbrirVotacaoMvpDTO dto, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);

        if (votacaoMvpRepository.existsByRachaIdAndStatus(rachaId, StatusVotacaoMvp.ABERTA)) {
            throw new ConflitoRegistroException("Já existe uma votação de MVP aberta neste racha");
        }

        String titulo = normalizarTitulo(dto != null ? dto.titulo() : null);

        VotacaoMvp votacao = new VotacaoMvp();
        votacao.setRacha(racha);
        votacao.setAbertaPor(requester);
        votacao.setTitulo(titulo);
        votacao.setStatus(StatusVotacaoMvp.ABERTA);

        VotacaoMvp salva = votacaoMvpRepository.saveAndFlush(votacao);
        return montarResposta(salva, requester);
    }

    @Transactional(readOnly = true)
    public EstadoVotacaoMvpResponseDTO obterEstadoAtual(UUID rachaId, Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        exigirMembro(rachaId, requester);

        VotacaoMvpResponseDTO aberta = votacaoMvpRepository
                .findFirstByRachaIdAndStatusOrderByAbertaEmDesc(rachaId, StatusVotacaoMvp.ABERTA)
                .map(v -> montarResposta(v, requester))
                .orElse(null);

        VotacaoMvpResponseDTO ultimaEncerrada = votacaoMvpRepository
                .findFirstByRachaIdAndStatusOrderByEncerradaEmDesc(rachaId, StatusVotacaoMvp.ENCERRADA)
                .map(v -> montarResposta(v, requester))
                .orElse(null);

        return new EstadoVotacaoMvpResponseDTO(aberta, ultimaEncerrada);
    }

    @Transactional
    public VotacaoMvpResponseDTO registrarVoto(UUID rachaId,
                                               UUID votacaoId,
                                               RegistrarVotoMvpDTO dto,
                                               Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        exigirMembro(rachaId, requester);

        VotacaoMvp votacao = buscarVotacaoDoRachaOuFalhar(rachaId, votacaoId);
        if (votacao.getStatus() != StatusVotacaoMvp.ABERTA) {
            throw new RegraNegocioException("status", "Esta votação de MVP já foi encerrada");
        }

        if (dto == null || dto.candidatoMemberId() == null) {
            throw new RegraNegocioException("candidatoMemberId", "Informe o jogador candidato");
        }

        RachaMember candidato = rachaMemberRepository.findById(dto.candidatoMemberId())
                .filter(m -> m.getRacha().getId().equals(rachaId))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Jogador candidato não encontrado neste racha"));

        VotoMvp voto = votoMvpRepository.findByVotacaoIdAndEleitorId(votacaoId, requester.getId())
                .orElseGet(() -> {
                    VotoMvp novo = new VotoMvp();
                    novo.setVotacao(votacao);
                    novo.setEleitor(requester);
                    return novo;
                });
        voto.setCandidato(candidato);
        votoMvpRepository.saveAndFlush(voto);

        return montarResposta(votacao, requester);
    }

    @Transactional
    public VotacaoMvpResponseDTO encerrarVotacao(UUID rachaId, UUID votacaoId, Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);

        VotacaoMvp votacao = buscarVotacaoDoRachaOuFalhar(rachaId, votacaoId);
        if (votacao.getStatus() != StatusVotacaoMvp.ABERTA) {
            throw new RegraNegocioException("status", "Esta votação de MVP já foi encerrada");
        }

        List<VotoMvp> votos = votoMvpRepository.findAllByVotacaoId(votacaoId);
        Map<UUID, RachaMember> candidatosPorId = new LinkedHashMap<>();
        for (VotoMvp voto : votos) {
            candidatosPorId.putIfAbsent(voto.getCandidato().getId(), voto.getCandidato());
        }

        List<ApuracaoMvpItemDTO> apuracao = apurarVotos(votos);

        votacao.setStatus(StatusVotacaoMvp.ENCERRADA);
        votacao.setEncerradaEm(LocalDateTime.now());

        if (!apuracao.isEmpty()) {
            ApuracaoMvpItemDTO primeiro = apuracao.getFirst();
            RachaMember vencedorMember = candidatosPorId.get(primeiro.memberId());
            votacao.setVencedor(vencedorMember);
            votacao.setVencedorNome(primeiro.nomeJogador());
            votacao.setVencedorVotos(primeiro.votos());
            votacao.setVencedorNota(primeiro.nota());
        } else {
            votacao.setVencedor(null);
            votacao.setVencedorNome(null);
            votacao.setVencedorVotos(null);
            votacao.setVencedorNota(null);
        }

        VotacaoMvp salva = votacaoMvpRepository.saveAndFlush(votacao);
        return montarResposta(salva, requester, votos, apuracao);
    }

    @Transactional(readOnly = true)
    public List<RankingMvpItemDTO> obterRanking(UUID rachaId, Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        exigirMembro(rachaId, requester);

        List<RachaMember> membros = rachaMemberRepository.findAllByRachaId(rachaId);
        List<VotacaoMvp> encerradas = votacaoMvpRepository
                .findAllByRachaIdAndStatus(rachaId, StatusVotacaoMvp.ENCERRADA);

        Map<UUID, Long> titulosPorMembro = new HashMap<>();
        for (VotacaoMvp votacao : encerradas) {
            if (votacao.getVencedor() != null) {
                UUID vencedorId = votacao.getVencedor().getId();
                titulosPorMembro.merge(vencedorId, 1L, Long::sum);
            }
        }

        List<RachaMember> ordenados = new ArrayList<>(membros);
        ordenados.sort(Comparator
                .comparingLong((RachaMember m) -> titulosPorMembro.getOrDefault(m.getId(), 0L)).reversed()
                .thenComparing(Comparator.comparingDouble(RachaMember::getRachaRating).reversed())
                .thenComparing(this::nomeDe, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(RachaMember::getId));

        List<RankingMvpItemDTO> ranking = new ArrayList<>(ordenados.size());
        for (int i = 0; i < ordenados.size(); i++) {
            RachaMember m = ordenados.get(i);
            ranking.add(new RankingMvpItemDTO(
                    i + 1,
                    m.getId(),
                    m.getUser() != null ? m.getUser().getId() : null,
                    nomeDe(m),
                    m.getPosicao(),
                    arredondar(m.getRachaRating()),
                    titulosPorMembro.getOrDefault(m.getId(), 0L)
            ));
        }
        return ranking;
    }

    private VotacaoMvpResponseDTO montarResposta(VotacaoMvp votacao, Usuario requester) {
        List<VotoMvp> votos = votoMvpRepository.findAllByVotacaoId(votacao.getId());
        return montarResposta(votacao, requester, votos, apurarVotos(votos));
    }

    private VotacaoMvpResponseDTO montarResposta(VotacaoMvp votacao,
                                                 Usuario requester,
                                                 List<VotoMvp> votos,
                                                 List<ApuracaoMvpItemDTO> apuracao) {
        UUID meuVotoMemberId = requester == null
                ? null
                : votos.stream()
                        .filter(v -> v.getEleitor().getId().equals(requester.getId()))
                        .map(v -> v.getCandidato().getId())
                        .findFirst()
                        .orElse(null);

        ApuracaoMvpItemDTO vencedor = votacao.getStatus() == StatusVotacaoMvp.ENCERRADA
                ? resolverVencedor(votacao)
                : null;

        return new VotacaoMvpResponseDTO(
                votacao.getId(),
                votacao.getRacha().getId(),
                votacao.getTitulo(),
                votacao.getStatus(),
                votacao.getAbertaPor() != null ? votacao.getAbertaPor().getNomeUsuario() : null,
                votacao.getAbertaEm(),
                votacao.getEncerradaEm(),
                votos.size(),
                meuVotoMemberId != null,
                meuVotoMemberId,
                vencedor,
                apuracao
        );
    }

    private ApuracaoMvpItemDTO resolverVencedor(VotacaoMvp votacao) {
        if (votacao.getVencedor() != null) {
            RachaMember m = votacao.getVencedor();
            return new ApuracaoMvpItemDTO(
                    m.getId(),
                    nomeDe(m),
                    m.getPosicao(),
                    votacao.getVencedorNota() != null ? votacao.getVencedorNota() : arredondar(m.getRachaRating()),
                    votacao.getVencedorVotos() != null ? votacao.getVencedorVotos() : 0
            );
        }
        if (votacao.getVencedorNome() != null) {
            return new ApuracaoMvpItemDTO(
                    null,
                    votacao.getVencedorNome(),
                    null,
                    votacao.getVencedorNota() != null ? votacao.getVencedorNota() : 0.0f,
                    votacao.getVencedorVotos() != null ? votacao.getVencedorVotos() : 0
            );
        }
        return null;
    }

    private List<ApuracaoMvpItemDTO> apurarVotos(List<VotoMvp> votos) {
        if (votos.isEmpty()) {
            return List.of();
        }
        Map<UUID, Integer> contagem = new HashMap<>();
        Map<UUID, RachaMember> candidatos = new LinkedHashMap<>();
        for (VotoMvp voto : votos) {
            RachaMember c = voto.getCandidato();
            candidatos.putIfAbsent(c.getId(), c);
            contagem.merge(c.getId(), 1, Integer::sum);
        }

        List<RachaMember> ordenados = new ArrayList<>(candidatos.values());
        ordenados.sort(Comparator
                .comparingInt((RachaMember m) -> contagem.getOrDefault(m.getId(), 0)).reversed()
                .thenComparing(Comparator.comparingDouble(RachaMember::getRachaRating).reversed())
                .thenComparing(this::nomeDe, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(RachaMember::getId));

        return ordenados.stream()
                .map(m -> new ApuracaoMvpItemDTO(
                        m.getId(),
                        nomeDe(m),
                        m.getPosicao(),
                        arredondar(m.getRachaRating()),
                        contagem.getOrDefault(m.getId(), 0)
                ))
                .toList();
    }

    private String normalizarTitulo(String titulo) {
        if (titulo == null || titulo.isBlank()) {
            return null;
        }
        String limpo = titulo.trim();
        if (limpo.length() > TITULO_MAX_LENGTH) {
            throw new RegraNegocioException("titulo", "O título deve ter no máximo " + TITULO_MAX_LENGTH + " caracteres");
        }
        return limpo;
    }

    private Racha buscarRachaOuFalhar(UUID rachaId) {
        return rachaRepository.findById(rachaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Racha não encontrado"));
    }

    private VotacaoMvp buscarVotacaoDoRachaOuFalhar(UUID rachaId, UUID votacaoId) {
        return votacaoMvpRepository.findByIdAndRachaId(votacaoId, rachaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Votação de MVP não encontrada neste racha"));
    }

    private RachaMember exigirMembro(UUID rachaId, Usuario requester) {
        if (requester == null) {
            throw new AcessoNegadoException("Acesso negado: usuário não autenticado");
        }
        return rachaMemberRepository.findByRachaIdAndUserId(rachaId, requester.getId())
                .orElseThrow(() -> new AcessoNegadoException("Acesso negado: você não é membro deste racha"));
    }

    private RachaMember exigirAdmin(UUID rachaId, Usuario requester) {
        RachaMember membro = exigirMembro(rachaId, requester);
        if (membro.getRole() != RachaRole.ADMIN) {
            throw new AcessoNegadoException("Acesso negado: apenas o admin do racha pode gerenciar votações de MVP");
        }
        return membro;
    }

    private String nomeDe(RachaMember m) {
        return m.getUser() != null ? m.getUser().getNomeUsuario() : m.getNome();
    }

    private float arredondar(float n) {
        return Math.round(n * 10f) / 10f;
    }
}
