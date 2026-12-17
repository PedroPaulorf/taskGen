package com.apptarefas.model;

public enum Tecnica {

    POMODORO("Pomodoro", "🍅",
            "Blocos fixos de 25 minutos de foco seguidos de 5 de pausa. A cada quatro ciclos, uma pausa longa "
                    + "de 15 minutos. Bom para listas de exercícios e tarefas que você tende a adiar.",
            "25 min de foco, 5 de pausa", "tarefas curtas", "25 / 5 min · pausa longa a cada 4 ciclos"),
    KAIZEN("Kaizen", "🌱",
            "Comece com 5 minutos por dia. Cada dia cumprido aumenta a meta em 1 minuto. Bom para criar o "
                    + "costume de estudar sem depender de motivação.",
            "Um pouco mais a cada dia", "criar hábito", "começa em 5 min · +1 min por dia cumprido"),
    FLOWTIME("Flowtime", "🌊",
            "Foque o tempo que quiser e pare quando a concentração cair. A pausa é calculada pelo tempo focado. "
                    + "Bom para leituras longas e assuntos difíceis.",
            "Siga seu ritmo", "estudo profundo", "foco livre · pausa de 5, 8 ou 15 min");

    private final String nome;
    private final String emoji;
    private final String descricao;
    private final String resumo;
    private final String idealPara;
    private final String ritmo;

    Tecnica(String nome, String emoji, String descricao, String resumo, String idealPara, String ritmo) {
        this.nome = nome;
        this.emoji = emoji;
        this.descricao = descricao;
        this.resumo = resumo;
        this.idealPara = idealPara;
        this.ritmo = ritmo;
    }

    public String getNome() { return nome; }
    public String getEmoji() { return emoji; }
    public String getDescricao() { return descricao; }
    public String getResumo() { return resumo; }
    public String getIdealPara() { return idealPara; }
    public String getRitmo() { return ritmo; }
}
