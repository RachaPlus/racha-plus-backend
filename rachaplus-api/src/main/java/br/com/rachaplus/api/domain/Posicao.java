package br.com.rachaplus.api.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public enum Posicao {
    // FUTEBOL
    GOLEIRO(Esporte.FUTEBOL, Map.of(
            AtributoEsporte.FINALIZACAO, 0.05,
            AtributoEsporte.PASSE_VISAO, 0.10,
            AtributoEsporte.CONTROLE_BOLA, 0.10,
            AtributoEsporte.DEFESA, 0.35,
            AtributoEsporte.FISICO_FORCA, 0.15,
            AtributoEsporte.AGILIDADE, 0.25
    )),
    ZAGUEIRO(Esporte.FUTEBOL, Map.of(
            AtributoEsporte.FINALIZACAO, 0.05,
            AtributoEsporte.PASSE_VISAO, 0.15,
            AtributoEsporte.CONTROLE_BOLA, 0.10,
            AtributoEsporte.DEFESA, 0.35,
            AtributoEsporte.FISICO_FORCA, 0.25,
            AtributoEsporte.AGILIDADE, 0.10
    )),
    MEIO_CAMPISTA(Esporte.FUTEBOL, Map.of(
            AtributoEsporte.FINALIZACAO, 0.15,
            AtributoEsporte.PASSE_VISAO, 0.30,
            AtributoEsporte.CONTROLE_BOLA, 0.25,
            AtributoEsporte.DEFESA, 0.10,
            AtributoEsporte.FISICO_FORCA, 0.10,
            AtributoEsporte.AGILIDADE, 0.10
    )),
    ATACANTE(Esporte.FUTEBOL, Map.of(
            AtributoEsporte.FINALIZACAO, 0.35,
            AtributoEsporte.PASSE_VISAO, 0.10,
            AtributoEsporte.CONTROLE_BOLA, 0.20,
            AtributoEsporte.DEFESA, 0.05,
            AtributoEsporte.FISICO_FORCA, 0.10,
            AtributoEsporte.AGILIDADE, 0.20
    )),

    // BASQUETE
    ARMADOR(Esporte.BASQUETE, Map.of(
            AtributoEsporte.FINALIZACAO, 0.15,
            AtributoEsporte.ARREMESSO, 0.20,
            AtributoEsporte.CONTROLE_BOLA, 0.25,
            AtributoEsporte.PASSE, 0.25,
            AtributoEsporte.DEFESA, 0.10,
            AtributoEsporte.REBOTE, 0.05
    )),
    ALA(Esporte.BASQUETE, Map.of(
            AtributoEsporte.FINALIZACAO, 0.20,
            AtributoEsporte.ARREMESSO, 0.25,
            AtributoEsporte.CONTROLE_BOLA, 0.15,
            AtributoEsporte.PASSE, 0.10,
            AtributoEsporte.DEFESA, 0.20,
            AtributoEsporte.REBOTE, 0.10
    )),
    PIVO(Esporte.BASQUETE, Map.of(
            AtributoEsporte.FINALIZACAO, 0.25,
            AtributoEsporte.ARREMESSO, 0.05,
            AtributoEsporte.CONTROLE_BOLA, 0.05,
            AtributoEsporte.PASSE, 0.10,
            AtributoEsporte.DEFESA, 0.25,
            AtributoEsporte.REBOTE, 0.30
    )),

    // VOLEI
    LEVANTADOR(Esporte.VOLEI, Map.of(
            AtributoEsporte.SAQUE, 0.15,
            AtributoEsporte.RECEPCAO, 0.10,
            AtributoEsporte.LEVANTAMENTO, 0.40,
            AtributoEsporte.ATAQUE, 0.05,
            AtributoEsporte.BLOQUEIO, 0.10,
            AtributoEsporte.DEFESA_FUNDO, 0.20
    )),
    PONTEIRO(Esporte.VOLEI, Map.of(
            AtributoEsporte.SAQUE, 0.15,
            AtributoEsporte.RECEPCAO, 0.25,
            AtributoEsporte.LEVANTAMENTO, 0.05,
            AtributoEsporte.ATAQUE, 0.25,
            AtributoEsporte.BLOQUEIO, 0.10,
            AtributoEsporte.DEFESA_FUNDO, 0.20
    )),
    CENTRAL(Esporte.VOLEI, Map.of(
            AtributoEsporte.SAQUE, 0.10,
            AtributoEsporte.RECEPCAO, 0.05,
            AtributoEsporte.LEVANTAMENTO, 0.05,
            AtributoEsporte.ATAQUE, 0.35,
            AtributoEsporte.BLOQUEIO, 0.40,
            AtributoEsporte.DEFESA_FUNDO, 0.05
    )),
    OPOSTO(Esporte.VOLEI, Map.of(
            AtributoEsporte.SAQUE, 0.20,
            AtributoEsporte.RECEPCAO, 0.05,
            AtributoEsporte.LEVANTAMENTO, 0.05,
            AtributoEsporte.ATAQUE, 0.40,
            AtributoEsporte.BLOQUEIO, 0.20,
            AtributoEsporte.DEFESA_FUNDO, 0.10
    )),
    LIBERO(Esporte.VOLEI, Map.of(
            AtributoEsporte.SAQUE, 0.05,
            AtributoEsporte.RECEPCAO, 0.45,
            AtributoEsporte.LEVANTAMENTO, 0.10,
            AtributoEsporte.ATAQUE, 0.00,
            AtributoEsporte.BLOQUEIO, 0.00,
            AtributoEsporte.DEFESA_FUNDO, 0.40
    ));

    private final Esporte esporte;
    private final Map<AtributoEsporte, Double> pesos;

    Posicao(Esporte esporte, Map<AtributoEsporte, Double> pesos) {
        this.esporte = esporte;
        EnumMap<AtributoEsporte, Double> mapa = new EnumMap<>(AtributoEsporte.class);
        mapa.putAll(pesos);
        this.pesos = Collections.unmodifiableMap(mapa);
    }

    public Esporte getEsporte() {
        return esporte;
    }

    public Map<AtributoEsporte, Double> getPesos() {
        return pesos;
    }

    public boolean pertenceA(Esporte esporte) {
        return this.esporte == esporte;
    }

    public List<AtributoEsporte> atributosObrigatorios() {
        return AtributoEsporte.doEsporte(this.esporte).stream()
                .filter(attr -> pesos.getOrDefault(attr, 0.0) > 0.0)
                .toList();
    }

    public float calcularNotaPonderada(Map<AtributoEsporte, Float> atributos) {
        BigDecimal somaPonderada = BigDecimal.ZERO;
        BigDecimal somaPesos = BigDecimal.ZERO;

        for (var entry : pesos.entrySet()) {
            double peso = entry.getValue();
            if (peso <= 0.0) {
                continue;
            }
            Float valor = atributos.get(entry.getKey());
            if (valor != null) {
                BigDecimal pesoBd = BigDecimal.valueOf(peso);
                BigDecimal valorBd = BigDecimal.valueOf(valor.doubleValue());
                somaPonderada = somaPonderada.add(valorBd.multiply(pesoBd));
                somaPesos = somaPesos.add(pesoBd);
            }
        }

        if (somaPesos.compareTo(BigDecimal.ZERO) == 0) {
            return 0.0f;
        }

        return somaPonderada
                .divide(somaPesos, 1, RoundingMode.HALF_UP)
                .floatValue();
    }

    public static List<Posicao> doEsporte(Esporte esporte) {
        return Arrays.stream(values())
                .filter(posicao -> posicao.pertenceA(esporte))
                .toList();
    }
}
