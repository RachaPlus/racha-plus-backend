package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.CriarPartidaSessaoDTO;
import br.com.rachaplus.api.application.dto.CriarSessaoRachaDTO;
import br.com.rachaplus.api.application.dto.JogadorPartidaSnapshotDTO;
import br.com.rachaplus.api.application.dto.PartidaSessaoResponseDTO;
import br.com.rachaplus.api.application.dto.SessaoRachaResponseDTO;
import br.com.rachaplus.api.domain.PartidaSessao;
import br.com.rachaplus.api.domain.Racha;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.RachaRole;
import br.com.rachaplus.api.domain.SessaoRacha;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.VencedorPartida;
import br.com.rachaplus.api.domain.exception.AcessoNegadoException;
import br.com.rachaplus.api.domain.exception.RecursoNaoEncontradoException;
import br.com.rachaplus.api.domain.exception.RegraNegocioException;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import br.com.rachaplus.api.domain.repository.RachaRepository;
import br.com.rachaplus.api.domain.repository.SessaoRachaRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SessaoRachaService {

    private static final TypeReference<List<JogadorPartidaSnapshotDTO>> SNAPSHOT_LIST_TYPE = new TypeReference<>() {};

    private final RachaRepository rachaRepository;
    private final RachaMemberRepository rachaMemberRepository;
    private final SessaoRachaRepository sessaoRachaRepository;
    private final ObjectMapper objectMapper;

    @Autowired
    public SessaoRachaService(RachaRepository rachaRepository,
                              RachaMemberRepository rachaMemberRepository,
                              SessaoRachaRepository sessaoRachaRepository,
                              ObjectMapper objectMapper) {
        this.rachaRepository = rachaRepository;
        this.rachaMemberRepository = rachaMemberRepository;
        this.sessaoRachaRepository = sessaoRachaRepository;
        this.objectMapper = objectMapper;
    }

    public SessaoRachaService(RachaRepository rachaRepository,
                              RachaMemberRepository rachaMemberRepository,
                              SessaoRachaRepository sessaoRachaRepository) {
        this(rachaRepository, rachaMemberRepository, sessaoRachaRepository,
                new ObjectMapper().findAndRegisterModules());
    }

    @Transactional
    public SessaoRachaResponseDTO salvarSessao(UUID rachaId, CriarSessaoRachaDTO dto, Usuario requester) {
        Racha racha = buscarRachaOuFalhar(rachaId);
        exigirMembro(rachaId, requester);

        if (dto == null || dto.formato() == null || dto.formato().isBlank()) {
            throw new RegraNegocioException("formato", "O formato do racha é obrigatório");
        }

        LocalDateTime finalizadoEm = dto.finalizadoEm() != null ? dto.finalizadoEm() : LocalDateTime.now();
        LocalDateTime iniciadoEm = dto.iniciadoEm() != null ? dto.iniciadoEm() : finalizadoEm;
        if (finalizadoEm.isBefore(iniciadoEm)) {
            throw new RegraNegocioException("finalizadoEm", "O horário de término não pode ser anterior ao horário de início");
        }

        List<JogadorPartidaSnapshotDTO> presentes = dto.jogadoresPresentes() != null
                ? dto.jogadoresPresentes()
                : List.of();
        if (dto.totalJogadores() != null && dto.totalJogadores() < 0) {
            throw new RegraNegocioException("totalJogadores", "O total de jogadores não pode ser negativo");
        }
        int totalJogadores = dto.totalJogadores() != null ? dto.totalJogadores() : presentes.size();

        SessaoRacha sessao = new SessaoRacha();
        sessao.setRacha(racha);
        sessao.setCriadoPor(requester);
        sessao.setEsporte(racha.getEsporte() != null ? racha.getEsporte() : "FUTEBOL");
        sessao.setFormato(dto.formato().trim());
        sessao.setIniciadoEm(iniciadoEm);
        sessao.setFinalizadoEm(finalizadoEm);
        sessao.setTotalJogadores(totalJogadores);
        sessao.setJogadoresPresentesJson(serializarJogadores(presentes));

        List<CriarPartidaSessaoDTO> partidasDto = dto.partidas() != null ? dto.partidas() : List.of();
        List<PartidaSessao> partidas = new ArrayList<>(partidasDto.size());
        for (int i = 0; i < partidasDto.size(); i++) {
            CriarPartidaSessaoDTO pDto = partidasDto.get(i);
            if (pDto == null || pDto.placarA() == null || pDto.placarB() == null
                    || pDto.placarA() < 0 || pDto.placarB() < 0) {
                throw new RegraNegocioException("partidas",
                        "Os placares devem ser informados e não podem ser negativos");
            }

            PartidaSessao partida = new PartidaSessao();
            partida.setSessao(sessao);
            partida.setOrdem((pDto.ordem() != null && pDto.ordem() > 0) ? pDto.ordem() : (i + 1));
            partida.setNomeTimeA(normalizarNomeTime(pDto.nomeTimeA(), "Time 1"));
            partida.setNomeTimeB(normalizarNomeTime(pDto.nomeTimeB(), "Time 2"));
            partida.setPlacarA(pDto.placarA());
            partida.setPlacarB(pDto.placarB());
            partida.setVencedor(calcularVencedor(pDto.placarA(), pDto.placarB()));
            partida.setJogadoresTimeAJson(serializarJogadores(pDto.jogadoresTimeA()));
            partida.setJogadoresTimeBJson(serializarJogadores(pDto.jogadoresTimeB()));
            partidas.add(partida);
        }
        sessao.setPartidas(partidas);

        SessaoRacha salva = sessaoRachaRepository.saveAndFlush(sessao);
        return montarResposta(salva);
    }

    @Transactional(readOnly = true)
    public List<SessaoRachaResponseDTO> listarSessoes(UUID rachaId, Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        exigirMembro(rachaId, requester);

        return sessaoRachaRepository.findAllByRachaIdOrderByFinalizadoEmDescCriadoEmDesc(rachaId)
                .stream()
                .map(this::montarResposta)
                .toList();
    }

    @Transactional
    public void excluirSessao(UUID rachaId, UUID sessaoId, Usuario requester) {
        buscarRachaOuFalhar(rachaId);
        RachaMember membro = exigirMembro(rachaId, requester);

        SessaoRacha sessao = sessaoRachaRepository.findByIdAndRachaId(sessaoId, rachaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada neste racha"));

        boolean ehAdmin = membro.getRole() == RachaRole.ADMIN;
        boolean ehCriador = sessao.getCriadoPor() != null && sessao.getCriadoPor().getId().equals(requester.getId());
        if (!ehAdmin && !ehCriador) {
            throw new AcessoNegadoException("Acesso negado: apenas o admin ou quem registrou pode excluir esta sessão");
        }

        sessaoRachaRepository.delete(sessao);
    }

    private Racha buscarRachaOuFalhar(UUID rachaId) {
        return rachaRepository.findById(rachaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Racha não encontrado"));
    }

    private RachaMember exigirMembro(UUID rachaId, Usuario requester) {
        if (requester == null) {
            throw new AcessoNegadoException("Acesso negado: usuário não autenticado");
        }
        return rachaMemberRepository.findByRachaIdAndUserId(rachaId, requester.getId())
                .orElseThrow(() -> new AcessoNegadoException("Acesso negado: você não é membro deste racha"));
    }

    private String normalizarNomeTime(String nome, String padrao) {
        return (nome == null || nome.isBlank()) ? padrao : nome.trim();
    }

    private VencedorPartida calcularVencedor(int placarA, int placarB) {
        if (placarA > placarB) {
            return VencedorPartida.TIME_A;
        }
        if (placarB > placarA) {
            return VencedorPartida.TIME_B;
        }
        return VencedorPartida.EMPATE;
    }

    private String serializarJogadores(List<JogadorPartidaSnapshotDTO> jogadores) {
        try {
            return objectMapper.writeValueAsString(jogadores != null ? jogadores : List.of());
        } catch (JsonProcessingException e) {
            throw new RegraNegocioException("jogadores", "Não foi possível serializar o snapshot dos jogadores");
        }
    }

    private List<JogadorPartidaSnapshotDTO> desserializarJogadores(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, SNAPSHOT_LIST_TYPE);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Erro ao desserializar snapshot de jogadores da sessão", e);
        }
    }

    private SessaoRachaResponseDTO montarResposta(SessaoRacha sessao) {
        List<PartidaSessao> partidasEntidades = sessao.getPartidas() != null ? sessao.getPartidas() : List.of();
        List<PartidaSessaoResponseDTO> partidasResp = partidasEntidades.stream()
                .map(p -> new PartidaSessaoResponseDTO(
                        p.getId(),
                        p.getOrdem() != null ? p.getOrdem() : 0,
                        p.getNomeTimeA(),
                        p.getNomeTimeB(),
                        p.getPlacarA() != null ? p.getPlacarA() : 0,
                        p.getPlacarB() != null ? p.getPlacarB() : 0,
                        p.getVencedor(),
                        desserializarJogadores(p.getJogadoresTimeAJson()),
                        desserializarJogadores(p.getJogadoresTimeBJson())
                ))
                .toList();

        return new SessaoRachaResponseDTO(
                sessao.getId(),
                sessao.getRacha().getId(),
                sessao.getEsporte(),
                sessao.getFormato(),
                sessao.getIniciadoEm(),
                sessao.getFinalizadoEm(),
                sessao.getTotalJogadores() != null ? sessao.getTotalJogadores() : 0,
                partidasResp.size(),
                sessao.getCriadoPor() != null ? sessao.getCriadoPor().getId() : null,
                sessao.getCriadoPor() != null ? sessao.getCriadoPor().getNomeUsuario() : null,
                desserializarJogadores(sessao.getJogadoresPresentesJson()),
                partidasResp
        );
    }
}
