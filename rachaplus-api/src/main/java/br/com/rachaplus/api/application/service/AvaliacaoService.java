package br.com.rachaplus.api.application.service;

import br.com.rachaplus.api.application.dto.AvaliacaoDTO;
import br.com.rachaplus.api.domain.AtributoEsporte;
import br.com.rachaplus.api.domain.Avaliacao;
import br.com.rachaplus.api.domain.Esporte;
import br.com.rachaplus.api.domain.RachaMember;
import br.com.rachaplus.api.domain.TipoAvaliacao;
import br.com.rachaplus.api.domain.Usuario;
import br.com.rachaplus.api.domain.exception.RegraNegocioException;
import br.com.rachaplus.api.domain.repository.AvaliacaoRepository;
import br.com.rachaplus.api.domain.repository.RachaMemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class AvaliacaoService {

    private final AvaliacaoRepository avaliacaoRepository;
    private final RachaMemberRepository rachaMemberRepository;

    public AvaliacaoService(AvaliacaoRepository avaliacaoRepository, RachaMemberRepository rachaMemberRepository) {
        this.avaliacaoRepository = avaliacaoRepository;
        this.rachaMemberRepository = rachaMemberRepository;
    }

    // Nota válida: de 0.5 a 5.0, em passos de 0.5 (0.5, 1.0, 1.5 ... 5.0)
    public static void validarNota(Float nota, String campo) {
        if (nota == null || nota < 0.5f || nota > 5.0f || (nota * 2) % 1 != 0) {
            throw new RegraNegocioException(campo, "A nota deve estar entre 0.5 e 5.0, em passos de 0.5");
        }
    }

    // Sobrecarga retrocompatível para avaliação GERAL direta
    @Transactional
    public RachaMember avaliar(RachaMember avaliado, Usuario avaliador, Float nota) {
        return avaliar(avaliado, avaliador, new AvaliacaoDTO(nota));
    }

    // Upsert v2: suporta avaliação GERAL e AVANCADA por atributos do esporte e arquétipo de posição
    @Transactional
    public RachaMember avaliar(RachaMember avaliado, Usuario avaliador, AvaliacaoDTO dto) {
        if (dto == null) {
            throw new RegraNegocioException("nota", "Os dados da avaliação são obrigatórios");
        }

        if (avaliado.getUser() != null && avaliado.getUser().getId().equals(avaliador.getId())) {
            throw new RegraNegocioException("nota", "Você não pode avaliar a si mesmo");
        }

        TipoAvaliacao tipoEfetivo = resolverTipo(dto);
        Map<AtributoEsporte, Float> atributosValidados = null;
        float notaCalculada;

        if (tipoEfetivo == TipoAvaliacao.GERAL) {
            validarNota(dto.nota(), "nota");
            notaCalculada = dto.nota();
        } else {
            atributosValidados = validarEConverterAtributos(avaliado, dto.atributos());
            notaCalculada = avaliado.getPosicao().calcularNotaPonderada(atributosValidados);
        }

        Avaliacao avaliacao = avaliacaoRepository
                .findByAvaliadorIdAndAvaliadoId(avaliador.getId(), avaliado.getId())
                .orElseGet(() -> {
                    Avaliacao nova = new Avaliacao();
                    nova.setRacha(avaliado.getRacha());
                    nova.setAvaliador(avaliador);
                    nova.setAvaliado(avaliado);
                    return nova;
                });

        if (avaliacao.getAtributos() == null) {
            avaliacao.setAtributos(new EnumMap<>(AtributoEsporte.class));
        }

        avaliacao.setTipo(tipoEfetivo);
        avaliacao.setNota(notaCalculada);
        avaliacao.getAtributos().clear();
        if (atributosValidados != null) {
            avaliacao.getAtributos().putAll(atributosValidados);
        }

        avaliacaoRepository.saveAndFlush(avaliacao);
        recalcularRating(avaliado);
        return avaliado;
    }

    @Transactional
    public void recalcularPorMudancaDePosicao(RachaMember membro) {
        if (membro.getPosicao() == null) {
            return;
        }

        List<Avaliacao> avaliacoes = avaliacaoRepository.findAllByAvaliadoId(membro.getId());
        boolean alterouAlguma = false;

        for (Avaliacao avaliacao : avaliacoes) {
            if (avaliacao.getTipo() == TipoAvaliacao.AVANCADA
                    && avaliacao.getAtributos() != null
                    && !avaliacao.getAtributos().isEmpty()) {
                float novaNota = membro.getPosicao().calcularNotaPonderada(avaliacao.getAtributos());
                avaliacao.setNota(novaNota);
                avaliacaoRepository.saveAndFlush(avaliacao);
                alterouAlguma = true;
            }
        }

        if (alterouAlguma) {
            recalcularRating(membro);
        }
    }

    public Optional<Avaliacao> avaliacaoDe(Usuario avaliador, RachaMember avaliado) {
        if (avaliador == null) {
            return Optional.empty();
        }
        return avaliacaoRepository.findByAvaliadorIdAndAvaliadoId(avaliador.getId(), avaliado.getId());
    }

    public Float notaDe(Usuario avaliador, RachaMember avaliado) {
        return avaliacaoDe(avaliador, avaliado)
                .map(Avaliacao::getNota)
                .orElse(null);
    }

    public TipoAvaliacao tipoDe(Avaliacao avaliacao) {
        if (avaliacao == null) {
            return null;
        }
        return avaliacao.getTipo() != null ? avaliacao.getTipo() : TipoAvaliacao.GERAL;
    }

    public Map<AtributoEsporte, Float> atributosDe(Avaliacao avaliacao, Esporte esporte) {
        if (avaliacao == null || tipoDe(avaliacao) != TipoAvaliacao.AVANCADA) {
            return null;
        }
        if (avaliacao.getAtributos() == null || avaliacao.getAtributos().isEmpty()) {
            return null;
        }
        Map<AtributoEsporte, Float> ordenado = new LinkedHashMap<>();
        for (AtributoEsporte attr : AtributoEsporte.doEsporte(esporte)) {
            if (avaliacao.getAtributos().containsKey(attr)) {
                ordenado.put(attr, avaliacao.getAtributos().get(attr));
            }
        }
        for (var entry : avaliacao.getAtributos().entrySet()) {
            ordenado.putIfAbsent(entry.getKey(), entry.getValue());
        }
        return Collections.unmodifiableMap(ordenado);
    }

    public Map<AtributoEsporte, Float> calcularMediaAtributos(RachaMember avaliado, List<Avaliacao> avaliacoesDoMembro) {
        if (avaliacoesDoMembro == null || avaliacoesDoMembro.isEmpty()) {
            return Map.of();
        }

        List<Avaliacao> avancadas = avaliacoesDoMembro.stream()
                .filter(a -> a.getTipo() == TipoAvaliacao.AVANCADA
                        && a.getAtributos() != null
                        && !a.getAtributos().isEmpty())
                .toList();

        if (avancadas.isEmpty()) {
            return Map.of();
        }

        Esporte esporte = Esporte.deTexto(avaliado.getRacha().getEsporte());
        List<AtributoEsporte> ordem = esporte != null
                ? AtributoEsporte.doEsporte(esporte)
                : List.of(AtributoEsporte.values());

        Map<AtributoEsporte, Float> medias = new LinkedHashMap<>();
        for (AtributoEsporte attr : ordem) {
            double soma = 0.0;
            int qtd = 0;
            for (Avaliacao av : avancadas) {
                Float valor = av.getAtributos().get(attr);
                if (valor != null) {
                    soma += valor.doubleValue();
                    qtd++;
                }
            }
            if (qtd > 0) {
                float mediaArredondada = Math.round((soma / qtd) * 10.0) / 10.0f;
                medias.put(attr, mediaArredondada);
            }
        }
        return Collections.unmodifiableMap(medias);
    }

    public List<Avaliacao> listarDoAvaliado(UUID avaliadoId) {
        return avaliacaoRepository.findAllByAvaliadoId(avaliadoId);
    }

    public long totalDe(RachaMember avaliado) {
        return avaliacaoRepository.countByAvaliadoId(avaliado.getId());
    }

    public List<Avaliacao> listarDoRacha(UUID rachaId) {
        return avaliacaoRepository.findAllByRachaId(rachaId);
    }

    @Transactional
    public void removerAvaliacoesDoMembro(RachaMember membro) {
        // Carrega antes de deletar para remover registros filhos de avaliacao_atributos (@ElementCollection)
        List<Avaliacao> avaliacoes = avaliacaoRepository.findAllByAvaliadoId(membro.getId());
        if (!avaliacoes.isEmpty()) {
            avaliacaoRepository.deleteAll(avaliacoes);
        }
    }

    @Transactional
    public void removerAvaliacoesDoRacha(UUID rachaId) {
        List<Avaliacao> avaliacoes = avaliacaoRepository.findAllByRachaId(rachaId);
        if (!avaliacoes.isEmpty()) {
            avaliacaoRepository.deleteAll(avaliacoes);
        }
    }

    private TipoAvaliacao resolverTipo(AvaliacaoDTO dto) {
        if (dto.tipo() != null) {
            return dto.tipo();
        }
        if (dto.atributos() != null && !dto.atributos().isEmpty()) {
            return TipoAvaliacao.AVANCADA;
        }
        return TipoAvaliacao.GERAL;
    }

    private Map<AtributoEsporte, Float> validarEConverterAtributos(
            RachaMember avaliado,
            Map<String, Float> atributosBrutos
    ) {
        if (avaliado.getPosicao() == null) {
            throw new RegraNegocioException("atributos",
                    "O jogador precisa ter uma posição definida para receber avaliação avançada");
        }

        Esporte esporte = Esporte.deTexto(avaliado.getRacha().getEsporte());
        if (esporte == null) {
            throw new RegraNegocioException("atributos", "O racha não possui um esporte válido definido");
        }

        if (atributosBrutos == null || atributosBrutos.isEmpty()) {
            throw new RegraNegocioException("atributos",
                    "Informe as notas dos atributos para a avaliação avançada");
        }

        EnumMap<AtributoEsporte, Float> convertidos = new EnumMap<>(AtributoEsporte.class);
        for (var entry : atributosBrutos.entrySet()) {
            String chave = entry.getKey();
            if (chave == null || chave.isBlank()) {
                throw new RegraNegocioException("atributos", "Nome de atributo inválido");
            }

            AtributoEsporte attr;
            try {
                attr = AtributoEsporte.valueOf(chave.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new RegraNegocioException("atributos",
                        "Atributo desconhecido: " + chave + ". Atributos válidos para " + esporte + ": "
                                + AtributoEsporte.doEsporte(esporte));
            }

            if (!attr.pertenceA(esporte)) {
                throw new RegraNegocioException("atributos",
                        "Atributo " + attr + " não pertence ao esporte " + esporte
                                + ". Atributos válidos: " + AtributoEsporte.doEsporte(esporte));
            }

            validarNota(entry.getValue(), "atributos");
            convertidos.put(attr, entry.getValue());
        }

        for (AtributoEsporte obrigatorio : avaliado.getPosicao().atributosObrigatorios()) {
            if (!convertidos.containsKey(obrigatorio)) {
                throw new RegraNegocioException("atributos",
                        "Atributo obrigatório ausente para " + avaliado.getPosicao() + ": " + obrigatorio);
            }
        }

        return convertidos;
    }

    // OVR = média aritmética de todas as notas recebidas (GERAL + AVANCADA), arredondada para 1 casa decimal
    private void recalcularRating(RachaMember membro) {
        Double media = avaliacaoRepository.mediaPorAvaliado(membro.getId());
        float ovr = media == null ? 0f : Math.round(media * 10) / 10f;
        membro.setRachaRating(ovr);
        rachaMemberRepository.save(membro);
    }
}
