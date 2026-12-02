package com.apptarefas.model;

public enum TipoTarefa {

    PROVA("Prova", "📝"),
    ESTUDO("Estudo", "📚"),
    TRABALHO("Trabalho", "💼"),
    OUTRO("Outro", "📌");

    private final String nome;
    private final String emoji;

    TipoTarefa(String nome, String emoji) {
        this.nome = nome;
        this.emoji = emoji;
    }

    public String getNome() { return nome; }
    public String getEmoji() { return emoji; }
}
