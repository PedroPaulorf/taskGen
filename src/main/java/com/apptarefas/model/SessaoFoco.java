package com.apptarefas.model;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Um bloco de foco terminado (ou interrompido).
 *
 * @param tarefaId    tarefa vinculada, ou null no foco livre
 * @param minutosFoco minutos realmente focados
 */
public record SessaoFoco(String id, String tarefaId, Tecnica tecnica, LocalDateTime inicio, LocalDateTime fim,
                         int minutosFoco, Resultado resultado) {

    public enum Resultado { CONCLUIDA, CONTINUAR, DEPOIS, INTERROMPIDA }

    public static SessaoFoco nova(String tarefaId, Tecnica tecnica, LocalDateTime inicio, LocalDateTime fim,
                                  int minutosFoco, Resultado resultado) {
        return new SessaoFoco(UUID.randomUUID().toString(), tarefaId, tecnica, inicio, fim, minutosFoco, resultado);
    }
}
