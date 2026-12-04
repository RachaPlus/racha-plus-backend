package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.AvaliacaoDTO;
import br.com.rachaplus.api.application.dto.CreateRachaMemberDTO;
import br.com.rachaplus.api.application.dto.RachaMemberResponseDTO;
import br.com.rachaplus.api.application.dto.RachaResponseDTO;
import br.com.rachaplus.api.application.dto.UpdateMemberRoleDTO;
import br.com.rachaplus.api.application.dto.UpdatePlacarDTO;
import br.com.rachaplus.api.application.dto.UpdateRachaDTO;
import br.com.rachaplus.api.application.dto.UpdateRachaMemberDTO;
import br.com.rachaplus.api.domain.*;
import br.com.rachaplus.api.domain.exception.AcessoNegadoException;
import br.com.rachaplus.api.domain.exception.RecursoNaoEncontradoException;
import br.com.rachaplus.api.domain.exception.RegraNegocioException;
import br.com.rachaplus.api.domain.repository.PartidaRepository;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import br.com.rachaplus.api.domain.repository.SessaoRachaRepository;
import br.com.rachaplus.api.domain.repository.SolicitacaoEntradaRepository;
import br.com.rachaplus.api.domain.repository.VotacaoMvpRepository;
import br.com.rachaplus.api.domain.repository.VotoMvpRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RachaService {

    private final RachaRepository rachaRepository;
    private final RachaMemberRepository rachaMemberRepository;
    private final PartidaRepository partidaRepository;
    private final AvaliacaoService avaliacaoService;
    private final SolicitacaoEntradaRepository solicitacaoEntradaRepository;
    private final VotacaoMvpRepository votacaoMvpRepository;
    private final VotoMvpRepository votoMvpRepository;
    private final SessaoRachaRepository sessaoRachaRepository;

    public RachaService(RachaRepository rachaRepository,
                        RachaMemberRepository rachaMemberRepository,
                        PartidaRepository partidaRepository,
                        AvaliacaoService avaliacaoService) {
        this(rachaRepository, rachaMemberRepository, partidaRepository, avaliacaoService,
                null, null, null, null);
    }

    public RachaService(RachaRepository rachaRepository,
                        RachaMemberRepository rachaMemberRepository,
                        PartidaRepository partidaRepository,
                        AvaliacaoService avaliacaoService,
                        SolicitacaoEntradaRepository solicitacaoEntradaRepository) {
        this(rachaRepository, rachaMemberRepository, partidaRepository, avaliacaoService,
                solicitacaoEntradaRepository, null, null, null);
    }

    public RachaService(RachaRepository rachaRepository,
                        RachaMemberRepository rachaMemberRepository,
                        PartidaRepository partidaRepository,
                        AvaliacaoService avaliacaoService,
                        SolicitacaoEntradaRepository solicitacaoEntradaRepository,
                        VotacaoMvpRepository votacaoMvpRepository,
                        VotoMvpRepository votoMvpRepository) {
        this(rachaRepository, rachaMemberRepository, partidaRepository, avaliacaoService,
                solicitacaoEntradaRepository, votacaoMvpRepository, votoMvpRepository, null);
    }

    @Autowired
    public RachaService(RachaRepository rachaRepository,
                        RachaMemberRepository rachaMemberRepository,
                        PartidaRepository partidaRepository,
                        AvaliacaoService avaliacaoService,
                        SolicitacaoEntradaRepository solicitacaoEntradaRepository,
                        VotacaoMvpRepository votacaoMvpRepository,
                        VotoMvpRepository votoMvpRepository,
                        SessaoRachaRepository sessaoRachaRepository) {
        this.rachaRepository = rachaRepository;
        this.rachaMemberRepository = rachaMemberRepository;
        this.partidaRepository = partidaRepository;
        this.avaliacaoService = avaliacaoService;
        this.solicitacaoEntradaRepository = solicitacaoEntradaRepository;
        this.votacaoMvpRepository = votacaoMvpRepository;
        this.votoMvpRepository = votoMvpRepository;
        this.sessaoRachaRepository = sessaoRachaRepository;
    }

    // ===================== RACHA =====================

    @Transactional
    public Racha create(String nome, String descricao, String esporte, Usuario owner) {
        return create(nome, descricao, esporte, null, null, owner);
    }

    @Transactional
    public Racha create(String nome, String descricao, String esporte, LocalDate data, LocalTime horario, Usuario owner) {
        final float defaultRating = 0.0f;

        var newRacha = new Racha();
        newRacha.setNome(nome);
        newRacha.setDescricao(descricao);
        newRacha.setEsporte(esporte);
        newRacha.setData(data);
        newRacha.setHorario(horario);
        var savedRacha = rachaRepository.saveAndFlush(newRacha);

        var membership = new RachaMember();
        membership.setRacha(savedRacha);
        membership.setUser(owner);
        membership.setNome(owner.getNomeUsuario());
        membership.setRole(RachaRole.ADMIN);
        membership.setRachaRating(defaultRating);

        rachaMemberRepository.save(membership);

        return savedRacha;
    }

    public long contarMembros(UUID rachaId) {
        return rachaMemberRepository.countByRachaId(rachaId);
    }

    public RachaResponseDTO buscarRacha(UUID rachaId, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        exigirMembro(rachaId, requester);
        return new RachaResponseDTO(racha, rachaMemberRepository.countByRachaId(rachaId));
    }

    public List<RachaResponseDTO> listarRachasDoUsuario(Usuario user) {
        return rachaMemberRepository.findAllByUser(user)
                .stream()
                .map(RachaMember::getRacha)
                .map(racha -> new RachaResponseDTO(racha, rachaMemberRepository.countByRachaId(racha.getId())))
                .toList();
    }

    public List<RachaMember> listByUser(Usuario user) {
        return rachaMemberRepository.findAllByUser(user);
    }

    public List<Racha> listarRachasCriadosPor(Usuario user) {
        return rachaMemberRepository.findAllByUserAndRole(user, RachaRole.ADMIN)
                .stream()
                .map(RachaMember::getRacha)
                .toList();
    }

    @Transactional
    public RachaResponseDTO atualizarRacha(UUID rachaId, UpdateRachaDTO dto, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);

        if (dto == null || dto.nome() == null || dto.nome().isBlank()) {
            throw new RegraNegocioException("nome", "O nome do racha é obrigatório");
        }

        racha.setNome(dto.nome().trim());
        racha.setDescricao(dto.descricao() != null && !dto.descricao().isBlank() ? dto.descricao().trim() : null);
        Racha salvo = rachaRepository.saveAndFlush(racha);

        return new RachaResponseDTO(salvo, contarMembros(rachaId));
    }

    @Transactional
    public void excluirRacha(UUID rachaId, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);

        // Limpa entidades filhas na ordem segura de FKs antes de remover o racha
        if (votacaoMvpRepository != null) {
            List<VotacaoMvp> votacoes = votacaoMvpRepository.findAllByRachaId(rachaId);
            if (votoMvpRepository != null) {
                for (VotacaoMvp votacao : votacoes) {
                    votoMvpRepository.deleteAllByVotacaoId(votacao.getId());
                }
            }
            if (!votacoes.isEmpty()) {
                votacaoMvpRepository.deleteAll(votacoes);
            }
        }

        if (sessaoRachaRepository != null) {
            List<SessaoRacha> sessoes = sessaoRachaRepository
                    .findAllByRachaIdOrderByFinalizadoEmDescCriadoEmDesc(rachaId);
            if (!sessoes.isEmpty()) {
                sessaoRachaRepository.deleteAll(sessoes);
            }
        }

        if (solicitacaoEntradaRepository != null) {
            solicitacaoEntradaRepository.deleteAllByRachaId(rachaId);
        }

        avaliacaoService.removerAvaliacoesDoRacha(rachaId);
        partidaRepository.deleteAllByRachaId(rachaId);
        rachaMemberRepository.deleteAllByRachaId(rachaId);
        rachaRepository.delete(racha);
    }

    // ===================== MEMBROS =====================

    public List<RachaMemberResponseDTO> listMembers(UUID rachaId, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        exigirMembro(rachaId, requester);

        Esporte esporte = Esporte.deTexto(racha.getEsporte());
        List<Avaliacao> avaliacoes = avaliacaoService.listarDoRacha(rachaId);

        Map<UUID, List<Avaliacao>> porMembro = avaliacoes.stream()
                .collect(Collectors.groupingBy(a -> a.getAvaliado().getId()));

        Map<UUID, Avaliacao> minhaPorMembro = avaliacoes.stream()
                .filter(a -> a.getAvaliador().getId().equals(requester.getId()))
                .collect(Collectors.toMap(a -> a.getAvaliado().getId(), a -> a, (a1, a2) -> a2));

        return rachaMemberRepository.findAllByRachaId(rachaId)
                .stream()
                .map(member -> {
                    List<Avaliacao> avs = porMembro.getOrDefault(member.getId(), List.of());
                    Avaliacao minhaAv = minhaPorMembro.get(member.getId());
                    return new RachaMemberResponseDTO(
                            member,
                            minhaAv != null ? minhaAv.getNota() : null,
                            avaliacaoService.tipoDe(minhaAv),
                            avaliacaoService.atributosDe(minhaAv, esporte),
                            avaliacaoService.calcularMediaAtributos(member, avs),
                            avs.size()
                    );
                })
                .toList();
    }

    @Transactional
    public RachaMemberResponseDTO adicionarJogador(UUID rachaId, CreateRachaMemberDTO dto, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);

        // Valida tudo antes de salvar
        Posicao posicao = validarPosicao(dto.posicao(), racha);
        if (dto.notaInicial() != null) {
            AvaliacaoService.validarNota(dto.notaInicial(), "notaInicial");
        }

        // Jogador avulso (sem Usuario vinculado nesta sprint)
        RachaMember novoJogador = new RachaMember();
        novoJogador.setRacha(racha);
        novoJogador.setNome(dto.nome());
        novoJogador.setPosicao(posicao);
        novoJogador.setRole(RachaRole.PLAYER);
        novoJogador.setRachaRating(0.0f);
        novoJogador = rachaMemberRepository.saveAndFlush(novoJogador);

        // notaInicial vira a avaliação GERAL do Admin e o OVR passa a ser essa nota
        if (dto.notaInicial() != null) {
            avaliacaoService.avaliar(novoJogador, requester, dto.notaInicial());
            return new RachaMemberResponseDTO(novoJogador, dto.notaInicial(), 1);
        }

        return new RachaMemberResponseDTO(novoJogador, null, 0);
    }

    @Transactional
    public RachaMemberResponseDTO atualizarJogador(UUID rachaId, UUID memberId, UpdateRachaMemberDTO dto, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        RachaMember requesterMember = exigirMembro(rachaId, requester);
        RachaMember member = buscarMembroDoRacha(rachaId, memberId);

        boolean ehAdmin = requesterMember.getRole() == RachaRole.ADMIN;
        boolean ehProprioPerfil = member.getUser() != null && member.getUser().getId().equals(requester.getId());
        if (!ehAdmin && !ehProprioPerfil) {
            throw new AcessoNegadoException("Acesso negado: apenas o admin ou o próprio jogador podem editar este perfil");
        }

        Posicao posicaoAnterior = member.getPosicao();
        Posicao novaPosicao = validarPosicao(dto.posicao(), racha);

        if (member.getUser() == null) {
            if (dto.nome() == null || dto.nome().isBlank()) {
                throw new RegraNegocioException("nome", "O nome do jogador é obrigatório");
            }
            member.setNome(dto.nome().trim());
        }

        member.setPosicao(novaPosicao);
        member = rachaMemberRepository.save(member);

        if (posicaoAnterior != novaPosicao) {
            avaliacaoService.recalcularPorMudancaDePosicao(member);
        }

        return montarResposta(member, requester);
    }

    @Transactional
    public void removerJogador(UUID rachaId, UUID memberId, Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);
        RachaMember member = buscarMembroDoRacha(rachaId, memberId);

        if (member.getRole() == RachaRole.ADMIN) {
            throw new RegraNegocioException("Não é possível remover o admin do racha");
        }

        // Remove solicitações, votos/vencedor de MVP e avaliações recebidas antes do jogador para preservar FKs
        if (solicitacaoEntradaRepository != null) {
            solicitacaoEntradaRepository.deleteAllByMembroAlvoId(member.getId());
        }
        if (votoMvpRepository != null) {
            votoMvpRepository.deleteAllByCandidatoId(member.getId());
        }
        if (votacaoMvpRepository != null) {
            for (VotacaoMvp v : votacaoMvpRepository.findAllByVencedorId(member.getId())) {
                v.setVencedor(null);
                votacaoMvpRepository.save(v);
            }
        }
        avaliacaoService.removerAvaliacoesDoMembro(member);
        rachaMemberRepository.delete(member);
    }

    @Transactional
    public RachaMemberResponseDTO alterarPapelMembro(UUID rachaId,
                                                       UUID memberId,
                                                       UpdateMemberRoleDTO dto,
                                                       Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);
        RachaMember member = buscarMembroDoRacha(rachaId, memberId);

        if (dto == null || dto.papel() == null || dto.papel().isBlank()) {
            throw new RegraNegocioException("papel", "O papel do membro é obrigatório");
        }

        RachaRole novoPapel;
        try {
            novoPapel = RachaRole.valueOf(dto.papel().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new RegraNegocioException("papel", "Papel inválido. Valores aceitos: ADMIN, PLAYER");
        }

        if (member.getRole() == novoPapel) {
            return montarResposta(member, requester);
        }

        if (novoPapel == RachaRole.ADMIN && member.getUser() == null) {
            throw new RegraNegocioException("papel", "Apenas jogadores com conta vinculada podem ser promovidos a admin");
        }

        if (novoPapel == RachaRole.PLAYER && member.getRole() == RachaRole.ADMIN) {
            long totalAdmins = rachaMemberRepository.countByRachaIdAndRole(rachaId, RachaRole.ADMIN);
            if (totalAdmins <= 1) {
                throw new RegraNegocioException("papel", "O racha precisa ter pelo menos um admin");
            }
        }

        member.setRole(novoPapel);
        member = rachaMemberRepository.saveAndFlush(member);

        return montarResposta(member, requester);
    }

    // ===================== AVALIAÇÃO =====================

    @Transactional
    public RachaMemberResponseDTO avaliarJogador(UUID rachaId, UUID memberId, Float nota, Usuario requester) {
        return avaliarJogador(rachaId, memberId, new AvaliacaoDTO(nota), requester);
    }

    @Transactional
    public RachaMemberResponseDTO avaliarJogador(UUID rachaId, UUID memberId, AvaliacaoDTO dto, Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        exigirMembro(rachaId, requester);
        RachaMember avaliado = buscarMembroDoRacha(rachaId, memberId);

        avaliado = avaliacaoService.avaliar(avaliado, requester, dto);

        return montarResposta(avaliado, requester);
    }

    // ===================== PARTIDAS =====================

    public Partida criarPartida(UUID rachaId, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        exigirMembro(rachaId, requester);

        Partida partida = new Partida();
        partida.setRacha(racha);
        return partidaRepository.save(partida);
    }

    public List<Partida> listarPartidas(UUID rachaId, Usuario requester) {
        exigirMembro(rachaId, requester);
        return partidaRepository.findAllByRachaId(rachaId);
    }

    public Partida atualizarPlacar(UUID rachaId, UUID partidaId, UpdatePlacarDTO dto, Usuario requester) {
        exigirMembro(rachaId, requester);

        Partida partida = partidaRepository.findById(partidaId)
                .filter(p -> p.getRacha().getId().equals(rachaId))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Partida não encontrada neste racha"));

        partida.setPlacarTimeA(dto.placarTimeA());
        partida.setPlacarTimeB(dto.placarTimeB());
        return partidaRepository.save(partida);
    }

    // ===================== AUXILIARES =====================

    private Racha buscarRachaOuFalhar(UUID rachaId) {
        return rachaRepository.findById(rachaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Racha não encontrado"));
    }

    private RachaMember buscarMembroDoRacha(UUID rachaId, UUID memberId) {
        return rachaMemberRepository.findById(memberId)
                .filter(m -> m.getRacha().getId().equals(rachaId))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Jogador não encontrado neste racha"));
    }

    private RachaMember exigirMembro(UUID rachaId, Usuario requester) {
        return rachaMemberRepository.findByRachaIdAndUserId(rachaId, requester.getId())
                .orElseThrow(() -> new AcessoNegadoException("Acesso negado: você não é membro deste racha"));
    }

    private RachaMember exigirAdmin(UUID rachaId, Usuario requester) {
        RachaMember membro = exigirMembro(rachaId, requester);
        if (membro.getRole() != RachaRole.ADMIN) {
            throw new AcessoNegadoException("Acesso negado: apenas o admin pode gerenciar jogadores");
        }
        return membro;
    }

    // A posição precisa existir e pertencer ao esporte do racha
    private Posicao validarPosicao(String valor, Racha racha) {
        Esporte esporte = Esporte.deTexto(racha.getEsporte());
        if (esporte == null) {
            throw new RegraNegocioException("posicao", "O racha não possui um esporte válido definido");
        }

        Posicao posicao;
        try {
            posicao = Posicao.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            posicao = null;
        }

        if (posicao == null || !posicao.pertenceA(esporte)) {
            throw new RegraNegocioException("posicao",
                    "Posição inválida para " + esporte + ". Posições válidas: " + Posicao.doEsporte(esporte));
        }
        return posicao;
    }

    private RachaMemberResponseDTO montarResposta(RachaMember member, Usuario requester) {
        List<Avaliacao> avs = avaliacaoService.listarDoAvaliado(member.getId());
        Avaliacao minhaAv = requester == null
                ? null
                : avs.stream()
                        .filter(a -> a.getAvaliador().getId().equals(requester.getId()))
                        .findFirst()
                        .orElse(null);
        Esporte esporte = Esporte.deTexto(member.getRacha().getEsporte());

        return new RachaMemberResponseDTO(
                member,
                minhaAv != null ? minhaAv.getNota() : null,
                avaliacaoService.tipoDe(minhaAv),
                avaliacaoService.atributosDe(minhaAv, esporte),
                avaliacaoService.calcularMediaAtributos(member, avs),
                avs.size()
        );
    }
}
