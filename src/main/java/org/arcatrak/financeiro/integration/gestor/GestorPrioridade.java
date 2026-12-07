package org.arcatrak.financeiro.integration.gestor;

/**
 * Ordem de saida das chamadas ao Gestor na fila do GestorLimitador.
 *
 * - URGENTE: consulta de inadimplencia do login (o arcatrak-server so
 *   espera 8 s por ela) -- sai antes de tudo e tem prazo;
 * - ALTA: o padrao -- app (Boletos) e consulta unitaria da tela web;
 * - BAIXA: checagem em lote, so com a sobra.
 */
public enum GestorPrioridade {
    URGENTE,
    ALTA,
    BAIXA
}
