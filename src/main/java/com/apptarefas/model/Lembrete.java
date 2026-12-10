package com.apptarefas.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Uma tarefa. Sem data/horário fica na lista lateral; com eles vira um bloco no calendário.
 * (Nos textos do app ela é chamada de "tarefa".)
 */
public class Lembrete {

    private String id;
    private LocalDate data;      // null = sem horário
    private LocalTime horario;   // null = sem horário
    private Integer duracao;     // minutos
    private String titulo;
    private boolean feito;
    private Prioridade prioridade;
    private TipoTarefa tipo;
    private String materia;
    private Tecnica tecnica;
    private LocalDateTime criadaEm;
    private LocalDateTime concluidaEm;
    private int minutosFocados;
    private int sessoes;
    /** Cor escolhida pela pessoa (#RRGGBB). null = cor padrão do tipo. */
    private String cor;
    /** Id da tarefa principal (prova, apresentação, entrega) que esta sessão prepara. null = solta. */
    private String vinculadaA;

    public Lembrete() {
    }

    public Lembrete(String titulo, Prioridade prioridade) {
        this.id = UUID.randomUUID().toString();
        this.titulo = titulo;
        this.prioridade = prioridade;
        this.criadaEm = LocalDateTime.now();
    }

    public String getId() { return id; }

    public String getTitulo() { return titulo != null ? titulo : ""; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public boolean isFeito() { return feito; }
    public void setFeito(boolean feito) { this.feito = feito; }

    public Prioridade getPrioridade() { return prioridade != null ? prioridade : Prioridade.MEDIA; }
    public void setPrioridade(Prioridade prioridade) { this.prioridade = prioridade; }

    public TipoTarefa getTipo() { return tipo != null ? tipo : TipoTarefa.OUTRO; }
    public void setTipo(TipoTarefa tipo) { this.tipo = tipo; }

    public String getMateria() { return materia; }
    public void setMateria(String materia) { this.materia = materia; }

    /** Técnica sugerida para a tarefa (pode ser null). */
    public Tecnica getTecnica() { return tecnica; }
    public void setTecnica(Tecnica tecnica) { this.tecnica = tecnica; }

    /** Quando foi criada (null em tarefas antigas, de antes desse campo existir). */
    public LocalDateTime getCriadaEm() { return criadaEm; }
    public void setCriadaEm(LocalDateTime criadaEm) { this.criadaEm = criadaEm; }

    public LocalDateTime getConcluidaEm() { return concluidaEm; }
    public void setConcluidaEm(LocalDateTime concluidaEm) { this.concluidaEm = concluidaEm; }

    /** Minutos de foco acumulados nesta tarefa (somando todas as sessões). */
    public int getMinutosFocados() { return minutosFocados; }
    public void setMinutosFocados(int minutosFocados) { this.minutosFocados = minutosFocados; }

    public int getSessoes() { return sessoes; }
    public void setSessoes(int sessoes) { this.sessoes = sessoes; }

    public String getCor() { return cor; }
    public void setCor(String cor) { this.cor = cor; }

    public String getVinculadaA() { return vinculadaA; }
    public void setVinculadaA(String vinculadaA) { this.vinculadaA = vinculadaA; }

    public boolean isAgendado() {
        return data != null && horario != null;
    }

    public LocalDate getDia() { return data; }
    public LocalTime getInicio() { return horario; }
    public int getInicioMin() { return getInicio().toSecondOfDay() / 60; }
    public LocalDateTime getInicioDataHora() { return getDia().atTime(getInicio()); }
    public LocalDateTime getFimDataHora() { return getInicioDataHora().plusMinutes(getDuracao()); }

    public int getDuracao() { return duracao == null || duracao <= 0 ? 60 : duracao; }
    public void setDuracao(int minutos) { this.duracao = minutos; }

    public void agendar(LocalDate dia, LocalTime inicio) {
        this.data = dia;
        this.horario = inicio.withSecond(0).withNano(0);
    }

    public void desagendar() {
        this.data = null;
        this.horario = null;
    }
}
