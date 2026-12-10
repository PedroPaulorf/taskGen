package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.Sugestao;
import com.apptarefas.model.Tecnica;
import com.apptarefas.model.TipoTarefa;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Escolhe as tarefas mais indicadas para uma sessão de foco com determinada técnica.
 * Cada regra soma (ou subtrai) pontos; o motivo exibido é o do maior fator positivo.
 */
public class SugestaoService {

    private record Fator(int pontos, String motivo) {
    }

    /**
     * @return tarefas pendentes, da mais para a menos indicada (provas ficam de fora:
     *         elas são o evento em si, não algo para focar).
     */
    public List<Sugestao> sugerir(Tecnica tecnica, List<Lembrete> tarefas, LocalDateTime agora) {
        List<Lembrete> provas = tarefas.stream()
                .filter(t -> t.getTipo() == TipoTarefa.PROVA && t.isAgendado() && t.getMateria() != null)
                .toList();

        List<Sugestao> sugestoes = new ArrayList<>();
        for (Lembrete t : tarefas) {
            if (t.isFeito() || ehEvento(t)) continue;
            List<Fator> fatores = fatores(t, tecnica, provas, agora);
            fatorPreparacao(t, tarefas, agora).ifPresent(fatores::add);
            int pontos = fatores.stream().mapToInt(Fator::pontos).sum();
            String motivo = fatores.stream()
                    .filter(f -> f.pontos() > 0)
                    .max(Comparator.comparingInt(Fator::pontos)) // empate: a regra que vem antes
                    .map(Fator::motivo)
                    .orElse("📌 Tarefa pendente");
            sugestoes.add(new Sugestao(t, pontos, motivo));
        }
        sugestoes.sort(Comparator.comparingInt(Sugestao::pontos).reversed()
                .thenComparingLong(s -> distancia(s.tarefa(), agora))
                .thenComparing(s -> s.tarefa().getTitulo()));
        return sugestoes;
    }

    private List<Fator> fatores(Lembrete t, Tecnica tecnica, List<Lembrete> provas, LocalDateTime agora) {
        LocalDate hoje = agora.toLocalDate();
        int dur = t.getDuracao();
        List<Fator> f = new ArrayList<>();

        // ---- base ----
        if (t.getPrioridade() == Prioridade.ALTA) f.add(new Fator(30, "🔴 Prioridade alta"));
        else if (t.getPrioridade() == Prioridade.MEDIA) f.add(new Fator(15, "🟡 Prioridade média"));

        boolean atrasada = false;
        if (t.isAgendado()) {
            LocalDate dia = t.getDia();
            if (dia.equals(hoje)) {
                f.add(new Fator(25, "📅 Para hoje"));
            } else if (dia.isBefore(hoje)) {
                atrasada = true;
                long dias = ChronoUnit.DAYS.between(dia, hoje);
                f.add(new Fator(20, "⏰ Atrasada há " + dias + (dias == 1 ? " dia" : " dias")));
            } else if (dia.equals(hoje.plusDays(1))) {
                f.add(new Fator(10, "📅 Para amanhã"));
            }
        }

        if (t.getMateria() != null) {
            provas.stream()
                    .filter(p -> p.getMateria().equalsIgnoreCase(t.getMateria()))
                    .mapToLong(p -> ChronoUnit.DAYS.between(hoje, p.getDia()))
                    .filter(d -> d >= 0 && d <= 7)
                    .min()
                    .ifPresent(d -> f.add(new Fator(Math.max(2, 30 - 4 * (int) d),
                            "📝 Prova de " + t.getMateria() + " " + quando(d))));
        }

        if (t.getMinutosFocados() > 0) {
            f.add(new Fator(10, "▶ Em andamento (" + t.getMinutosFocados() + " min)"));
        }

        // ---- por técnica ----
        switch (tecnica) {
            case POMODORO -> {
                if (dur >= 25 && dur <= 50) f.add(new Fator(25, "🎯 Ideal para Pomodoro (25–50 min)"));
                if (dur > 90) f.add(new Fator(-10, null));
            }
            case KAIZEN -> {
                long diasAdiada = diasAdiada(t, hoje, atrasada);
                if (diasAdiada >= 3 || atrasada) {
                    f.add(new Fator(30, "⏳ Adiada há " + diasAdiada + (diasAdiada == 1 ? " dia" : " dias")));
                }
                if (dur <= 30) f.add(new Fator(10, "🌱 Passo pequeno (até 30 min)"));
            }
            case FLOWTIME -> {
                if (dur >= 90) f.add(new Fator(30, "🌊 Bom para foco profundo"));
                if (t.getTipo() == TipoTarefa.ESTUDO) f.add(new Fator(15, "📚 Estudo rende no Flowtime"));
                if (dur <= 25) f.add(new Fator(-15, null));
            }
        }
        return f;
    }

    /** Provas e apresentações são o evento em si, não algo para focar. */
    private static boolean ehEvento(Lembrete t) {
        return t.getTipo() == TipoTarefa.PROVA || t.getTipo() == TipoTarefa.APRESENTACAO;
    }

    /** Sessão de preparação com o evento em até 2 dias: +20 ("🎤 Apresentação em 2 dias"). */
    private static java.util.Optional<Fator> fatorPreparacao(Lembrete t, List<Lembrete> tarefas, LocalDateTime agora) {
        if (t.getVinculadaA() == null) return java.util.Optional.empty();
        return tarefas.stream()
                .filter(e -> t.getVinculadaA().equals(e.getId()) && e.isAgendado() && !e.isFeito())
                .findFirst()
                .flatMap(e -> {
                    long d = ChronoUnit.DAYS.between(agora.toLocalDate(), e.getDia());
                    if (d < 0 || d > 2 || !e.getInicioDataHora().isAfter(agora)) return java.util.Optional.empty();
                    String quando = d == 0 ? "hoje" : "em " + d + (d == 1 ? " dia" : " dias");
                    return java.util.Optional.of(new Fator(20,
                            e.getTipo().getEmoji() + " " + e.getTipo().getNome() + " " + quando));
                });
    }

    /** Há quantos dias a tarefa está esperando (pela criação ou pela data em que deveria ter sido feita). */
    private static long diasAdiada(Lembrete t, LocalDate hoje, boolean atrasada) {
        long porCriacao = t.getCriadaEm() == null ? 0 : ChronoUnit.DAYS.between(t.getCriadaEm().toLocalDate(), hoje);
        long porAtraso = atrasada ? ChronoUnit.DAYS.between(t.getDia(), hoje) : 0;
        return Math.max(porCriacao, porAtraso);
    }

    private static String quando(long dias) {
        if (dias == 0) return "hoje";
        if (dias == 1) return "amanhã";
        return "em " + dias + " dias";
    }

    /** Desempate: quanto mais perto de agora, melhor; sem horário vai para o fim. */
    private static long distancia(Lembrete t, LocalDateTime agora) {
        if (!t.isAgendado()) return Long.MAX_VALUE;
        return Math.abs(Duration.between(agora, t.getInicioDataHora()).toMinutes());
    }
}
