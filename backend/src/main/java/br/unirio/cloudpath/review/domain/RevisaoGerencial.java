package br.unirio.cloudpath.review.domain;

import br.unirio.cloudpath.decisionmodel.domain.Estrategia;
import java.time.Instant;

/**
 * Decisão do gestor sobre uma recomendação, que permanece como foi registrada (RN05).
 *
 * @param numero                ordem de registro, a partir de 1; vale a última
 * @param estrategiaAlternativa presente só na divergência
 * @param motivo                obrigatório na divergência
 */
public record RevisaoGerencial(
        int numero, DecisaoGestor decisao, Estrategia estrategiaAlternativa, String motivo, Responsavel gestor,
        Instant revisadaEm) {}
