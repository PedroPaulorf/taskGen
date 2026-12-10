package com.apptarefas.model;

public enum TipoTarefa {

    PROVA("Prova", "📝", "#FF5C7A"),
    ESTUDO("Estudo", "📚", "#7C5CFF"),
    TRABALHO("Trabalho", "💼", "#5B6B8C"),
    OUTRO("Outro", "📌", "#5B6B8C");

    private final String nome;
    private final String emoji;
    private final String cor;

    TipoTarefa(String nome, String emoji, String cor) {
        this.nome = nome;
        this.emoji = emoji;
        this.cor = cor;
    }

    public String getNome() { return nome; }
    public String getEmoji() { return emoji; }
    /** Cor padrão dos blocos desse tipo (#RRGGBB). */
    public String getCor() { return cor; }
}
