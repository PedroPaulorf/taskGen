package com.apptarefas.model;

/**
 * Tarefa sugerida para uma sessão de foco.
 *
 * @param pontos quanto maior, mais indicada
 * @param motivo texto curto explicando o principal motivo (ex.: "🔴 Prioridade alta")
 */
public record Sugestao(Lembrete tarefa, int pontos, String motivo) {
}
