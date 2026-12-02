package com.apptarefas.model;

public enum Tecnica {

    POMODORO("Pomodoro", "🍅",
            "25 min de foco e 5 de pausa. A cada 4 ciclos, uma pausa longa de 15 min.",
            "25 min foco / 5 pausa", "tarefas curtas"),
    KAIZEN("Kaizen", "🌱",
            "Comece com 5 min por dia. Cada dia cumprido aumenta a meta em 1 min.",
            "1% melhor por dia", "criar hábito"),
    FLOWTIME("Flowtime", "🌊",
            "Foque o tempo que quiser. Ao parar, a pausa é calculada pelo tempo focado.",
            "Siga seu ritmo, pausa proporcional ao foco", "estudo profundo");

    private final String nome;
    private final String emoji;
    private final String descricao;
    private final String resumo;
    private final String idealPara;

    Tecnica(String nome, String emoji, String descricao, String resumo, String idealPara) {
        this.nome = nome;
        this.emoji = emoji;
        this.descricao = descricao;
        this.resumo = resumo;
        this.idealPara = idealPara;
    }

    public String getNome() { return nome; }
    public String getEmoji() { return emoji; }
    public String getDescricao() { return descricao; }
    public String getResumo() { return resumo; }
    public String getIdealPara() { return idealPara; }
}
