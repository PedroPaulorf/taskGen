package com.apptarefas.model;

public enum TipoTarefa {

    PROVA("Prova", "📝", "#FF5C7A", true),
    APRESENTACAO("Apresentação", "🎤", "#F5A524", true),
    ESTUDO("Estudo", "📚", "#7C5CFF", false),
    TRABALHO("Trabalho", "💼", "#5B6B8C", true),
    OUTRO("Outro", "📌", "#5B6B8C", false);

    private final String nome;
    private final String emoji;
    private final String cor;
    private final boolean geraPreparacao;

    TipoTarefa(String nome, String emoji, String cor, boolean geraPreparacao) {
        this.nome = nome;
        this.emoji = emoji;
        this.cor = cor;
        this.geraPreparacao = geraPreparacao;
    }

    public String getNome() { return nome; }
    public String getEmoji() { return emoji; }
    /** Cor padrão dos blocos desse tipo (#RRGGBB). */
    public String getCor() { return cor; }
    /** Eventos desse tipo (prova, apresentação, entrega de trabalho) podem ganhar sessões de preparação. */
    public boolean geraPreparacao() { return geraPreparacao; }
}
