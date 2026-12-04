package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.ConviteDetalhesDTO;
import br.com.rachaplus.api.application.dto.ConviteResponseDTO;
import br.com.rachaplus.api.application.dto.PerfilDisponivelDTO;
import br.com.rachaplus.api.application.dto.RachaMemberResponseDTO;
import br.com.rachaplus.api.application.dto.SolicitacaoEntradaResponseDTO;
import br.com.rachaplus.api.application.dto.SolicitarEntradaDTO;
import br.com.rachaplus.api.domain.Avaliacao;
import br.com.rachaplus.api.domain.Esporte;
import br.com.rachaplus.api.domain.Posicao;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.SolicitacaoEntrada;
import br.com.rachaplus.api.domain.StatusSolicitacao;
import br.com.rachaplus.api.domain.TipoSolicitacao;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.exception.AcessoNegadoException;
import br.com.rachaplus.api.domain.exception.ConflitoRegistroException;
import br.com.rachaplus.api.domain.exception.RecursoNaoEncontradoException;
import br.com.rachaplus.api.domain.exception.RegraNegocioException;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import br.com.rachaplus.api.domain.repository.SolicitacaoEntradaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ConviteService {

    private static final String ALFABETO_CODIGO = "0123456789abcdefghijklmnopqrstuvwxyz";
    private static final int TAMANHO_CODIGO = 12;
    private static final float RATING_PADRAO_NOVO_MEMBRO = 3.0f;

    private final RachaRepository rachaRepository;
    private final RachaMemberRepository rachaMemberRepository;
    private final SolicitacaoEntradaRepository solicitacaoEntradaRepository;
    private final AvaliacaoService avaliacaoService;
    private final SecureRandom secureRandom = new SecureRandom();

    public ConviteService(RachaRepository rachaRepository,
                          RachaMemberRepository rachaMemberRepository,
                          SolicitacaoEntradaRepository solicitacaoEntradaRepository,
                          AvaliacaoService avaliacaoService) {
        this.rachaRepository = rachaRepository;
        this.rachaMemberRepository = rachaMemberRepository;
        this.solicitacaoEntradaRepository = solicitacaoEntradaRepository;
        this.avaliacaoService = avaliacaoService;
    }

    @Transactional
    public ConviteResponseDTO gerarOuObterConvite(UUID rachaId, boolean regenerar, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);

        if (regenerar || racha.getCodigoConvite() == null || racha.getCodigoConvite().isBlank()) {
            racha.setCodigoConvite(gerarCodigoUnico());
            racha = rachaRepository.save(racha);
        }

        return new ConviteResponseDTO(racha);
    }

    public ConviteDetalhesDTO obterDetalhesConvite(String codigo, Usuario requester) {
        Racha racha = buscarRachaPorCodigoOuFalhar(codigo);

        boolean jaEMembro = requester != null
                && rachaMemberRepository.existsByRachaIdAndUserId(racha.getId(), requester.getId());
        boolean solicitacaoPendente = !jaEMembro && requester != null
                && solicitacaoEntradaRepository.existsByRachaIdAndSolicitanteIdAndStatus(
                        racha.getId(), requester.getId(), StatusSolicitacao.PENDENTE);

        List<PerfilDisponivelDTO> perfisDisponiveis = rachaMemberRepository.findAllByRachaId(racha.getId())
                .stream()
                .filter(m -> m.getUser() == null)
                .map(PerfilDisponivelDTO::new)
                .toList();

        return new ConviteDetalhesDTO(
                racha.getId(),
                racha.getNome(),
                racha.getEsporte(),
                jaEMembro,
                solicitacaoPendente,
                perfisDisponiveis
        );
    }

    @Transactional
    public SolicitacaoEntradaResponseDTO solicitarEntrada(String codigo, SolicitarEntradaDTO dto, Usuario requester) {
        Racha racha = buscarRachaPorCodigoOuFalhar(codigo);

        if (dto == null || dto.tipo() == null) {
            throw new RegraNegocioException("tipo", "Informe o tipo de solicitação");
        }

        if (rachaMemberRepository.existsByRachaIdAndUserId(racha.getId(), requester.getId())) {
            throw new RegraNegocioException("codigo", "Você já é membro deste racha");
        }

        if (solicitacaoEntradaRepository.existsByRachaIdAndSolicitanteIdAndStatus(
                racha.getId(), requester.getId(), StatusSolicitacao.PENDENTE)) {
            throw new RegraNegocioException("codigo", "Você já possui uma solicitação pendente para este racha");
        }

        SolicitacaoEntrada solicitacao = new SolicitacaoEntrada();
        solicitacao.setRacha(racha);
        solicitacao.setSolicitante(requester);
        solicitacao.setTipo(dto.tipo());
        solicitacao.setStatus(StatusSolicitacao.PENDENTE);

        if (dto.tipo() == TipoSolicitacao.REIVINDICAR) {
            if (dto.memberId() == null) {
                throw new RegraNegocioException("memberId", "Selecione o perfil virtual que deseja reivindicar");
            }
            RachaMember alvo = rachaMemberRepository.findById(dto.memberId())
                    .filter(m -> m.getRacha().getId().equals(racha.getId()))
                    .orElseThrow(() -> new RegraNegocioException("memberId", "Perfil virtual não encontrado neste racha"));

            if (alvo.getUser() != null) {
                throw new RegraNegocioException("memberId", "Este perfil já está vinculado a outro usuário");
            }
            solicitacao.setMembroAlvo(alvo);
        } else {
            Posicao posicao = validarPosicao(dto.posicao(), racha);
            solicitacao.setPosicao(posicao);
            String nome = (dto.nome() != null && !dto.nome().isBlank())
                    ? dto.nome().trim()
                    : requester.getNomeUsuario();
            solicitacao.setNomeSugerido(nome);
        }

        solicitacao = solicitacaoEntradaRepository.saveAndFlush(solicitacao);
        return new SolicitacaoEntradaResponseDTO(solicitacao);
    }

    public List<SolicitacaoEntradaResponseDTO> listarSolicitacoesPendentes(UUID rachaId, Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);

        return solicitacaoEntradaRepository
                .findAllByRachaIdAndStatusOrderByCriadoEmAsc(rachaId, StatusSolicitacao.PENDENTE)
                .stream()
                .map(SolicitacaoEntradaResponseDTO::new)
                .toList();
    }

    @Transactional
    public RachaMemberResponseDTO aprovarSolicitacao(UUID rachaId, UUID solicitacaoId, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);

        SolicitacaoEntrada solicitacao = buscarSolicitacaoDoRachaOuFalhar(rachaId, solicitacaoId);
        if (solicitacao.getStatus() != StatusSolicitacao.PENDENTE) {
            throw new RegraNegocioException("status", "Esta solicitação já foi processada");
        }

        Usuario solicitante = solicitacao.getSolicitante();
        if (rachaMemberRepository.existsByRachaIdAndUserId(rachaId, solicitante.getId())) {
            throw new RegraNegocioException("solicitante", "Este usuário já é membro do racha");
        }

        RachaMember membroFinal;
        if (solicitacao.getTipo() == TipoSolicitacao.REIVINDICAR) {
            RachaMember alvo = solicitacao.getMembroAlvo();
            if (alvo == null) {
                throw new RegraNegocioException("memberId", "O perfil virtual solicitado não existe mais");
            }
            if (alvo.getUser() != null) {
                throw new ConflitoRegistroException("Este perfil virtual já foi reivindicado por outro usuário");
            }

            alvo.setUser(solicitante);
            membroFinal = rachaMemberRepository.saveAndFlush(alvo);

            List<SolicitacaoEntrada> concorrentes = solicitacaoEntradaRepository
                    .findAllByMembroAlvoIdAndStatus(alvo.getId(), StatusSolicitacao.PENDENTE);
            for (SolicitacaoEntrada outra : concorrentes) {
                if (!outra.getId().equals(solicitacao.getId())) {
                    outra.setStatus(StatusSolicitacao.RECUSADA);
                    solicitacaoEntradaRepository.save(outra);
                }
            }
        } else {
            RachaMember novoMembro = new RachaMember();
            novoMembro.setRacha(racha);
            novoMembro.setUser(solicitante);
            String nome = (solicitacao.getNomeSugerido() != null && !solicitacao.getNomeSugerido().isBlank())
                    ? solicitacao.getNomeSugerido()
                    : solicitante.getNomeUsuario();
            novoMembro.setNome(nome);
            novoMembro.setPosicao(solicitacao.getPosicao());
            novoMembro.setRole(RachaRole.PLAYER);
            novoMembro.setRachaRating(RATING_PADRAO_NOVO_MEMBRO);
            membroFinal = rachaMemberRepository.saveAndFlush(novoMembro);
        }

        solicitacao.setStatus(StatusSolicitacao.APROVADA);
        solicitacaoEntradaRepository.save(solicitacao);

        return montarResposta(membroFinal, requester);
    }

    @Transactional
    public void recusarSolicitacao(UUID rachaId, UUID solicitacaoId, Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        exigirAdmin(rachaId, requester);

        SolicitacaoEntrada solicitacao = buscarSolicitacaoDoRachaOuFalhar(rachaId, solicitacaoId);
        if (solicitacao.getStatus() != StatusSolicitacao.PENDENTE) {
            throw new RegraNegocioException("status", "Esta solicitação já foi processada");
        }

        solicitacao.setStatus(StatusSolicitacao.RECUSADA);
        solicitacaoEntradaRepository.save(solicitacao);
    }

    private Racha buscarRachaOuFalhar(UUID rachaId) {
        return rachaRepository.findById(rachaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Racha não encontrado"));
    }

    private Racha buscarRachaPorCodigoOuFalhar(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new RecursoNaoEncontradoException("Convite inválido ou não encontrado");
        }
        return rachaRepository.findByCodigoConvite(codigo.trim())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Convite inválido ou não encontrado"));
    }

    private SolicitacaoEntrada buscarSolicitacaoDoRachaOuFalhar(UUID rachaId, UUID solicitacaoId) {
        return solicitacaoEntradaRepository.findById(solicitacaoId)
                .filter(s -> s.getRacha().getId().equals(rachaId))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Solicitação não encontrada neste racha"));
    }

    private void exigirAdmin(UUID rachaId, Usuario requester) {
        RachaMember membro = requester == null
                ? null
                : rachaMemberRepository.findByRachaIdAndUserId(rachaId, requester.getId()).orElse(null);

        if (membro == null) {
            throw new AcessoNegadoException("Acesso negado: você não é membro deste racha");
        }
        if (membro.getRole() != RachaRole.ADMIN) {
            throw new AcessoNegadoException("Acesso negado: apenas o admin pode gerenciar convites");
        }
    }

    private Posicao validarPosicao(String valor, Racha racha) {
        Esporte esporte = Esporte.deTexto(racha.getEsporte());
        if (esporte == null) {
            throw new RegraNegocioException("posicao", "O racha não possui um esporte válido definido");
        }

        if (valor == null || valor.isBlank()) {
            throw new RegraNegocioException("posicao", "A posição é obrigatória para criar um novo perfil");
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

    private String gerarCodigoUnico() {
        for (int tentativa = 0; tentativa < 10; tentativa++) {
            StringBuilder sb = new StringBuilder(TAMANHO_CODIGO);
            for (int i = 0; i < TAMANHO_CODIGO; i++) {
                sb.append(ALFABETO_CODIGO.charAt(secureRandom.nextInt(ALFABETO_CODIGO.length())));
            }
            String candidato = sb.toString();
            if (!rachaRepository.existsByCodigoConvite(candidato)) {
                return candidato;
            }
        }
        return UUID.randomUUID().toString().replace("-", "").substring(0, TAMANHO_CODIGO);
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
