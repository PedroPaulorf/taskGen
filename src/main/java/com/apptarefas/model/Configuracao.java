package com.apptarefas.model;

/**
 * Conteúdo de ~/.taskgen/config.json. Todos os campos podem vir null (arquivos de versões
 * antigas só tinham "nome", ou "nome" + som); os padrões ficam no ConfiguracaoService.
 */
public class Configuracao {
    /** Nome da saudação (chave "nome" mantida por compatibilidade). */
    public String nome;
    public Boolean somLigado;
    public Double volume;
    /** Hora cheia (0–23) em que a grade do calendário começa. */
    public Integer horaInicioCalendario;
    /** Hora cheia (1–24) em que a grade termina. */
    public Integer horaFimCalendario;
    public Integer metaDiariaMinutos;
    public Boolean esconderFimDeSemana;
    /** "claro" ou "escuro". */
    public String tema;
}
