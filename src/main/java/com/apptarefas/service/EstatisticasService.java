package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.SessaoFoco;
import com.apptarefas.model.Tecnica;

import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Números do Perfil, calculados a partir das sessões (sessoes.json) e das tarefas (tarefas.json).
 * Tudo recebe {@code hoje} para ser testável. A semana começa no domingo, como no calendário.
 */
public class EstatisticasService {

    private static final Locale PT = Locale.of("pt", "BR");

    /**
     * @param mediaPorDiaMin   minutos focados ÷ dias desde a primeira sessão até hoje
     * @param sequenciaAtual   dias seguidos com foco até hoje (hoje ainda vazio não quebra)
     * @param tecnicaMaisUsada a técnica com mais sessões (null sem sessões)
     * @param horaMaisFoco     hora (0–23) com mais minutos focados (null sem sessões)
     * @param estudandoDesde   primeira sessão ou primeira tarefa criada (null se nada)
     */
    public record Resumo(int minutosTotais, int minutosSemana, int mediaPorDiaMin, int diasEstudados,
                         int melhorSequencia, int sequenciaAtual, int concluidasTotal, int concluidasSemana,
                         Tecnica tecnicaMaisUsada, String materiaMaisEstudada, DayOfWeek melhorDiaSemana,
                         Integer horaMaisFoco, LocalDate estudandoDesde) {}

    public Resumo resumo(List<SessaoFoco> sessoes, List<Lembrete> tarefas, LocalDate hoje) {
        LocalDate inicioSemana = inicioDaSemana(hoje);
        Map<LocalDate, Integer> porDia = new TreeMap<>();
        Map<Tecnica, Integer> porTecnica = new EnumMap<>(Tecnica.class);
        Map<String, Integer> porMateria = new HashMap<>();
        Map<DayOfWeek, Integer> porDiaSemana = new EnumMap<>(DayOfWeek.class);
        Map<Integer, Integer> porHora = new TreeMap<>();
        Map<String, String> materiaDaTarefa = new HashMap<>();
        for (Lembrete t : tarefas) {
            if (t.getMateria() != null && !t.getMateria().isBlank()) materiaDaTarefa.put(t.getId(), t.getMateria().trim());
        }

        int total = 0, semana = 0;
        for (SessaoFoco s : sessoes) {
            if (s.inicio() == null || s.minutosFoco() <= 0) continue;
            LocalDate dia = s.inicio().toLocalDate();
            if (dia.isAfter(hoje)) continue;
            int min = s.minutosFoco();
            total += min;
            if (!dia.isBefore(inicioSemana)) semana += min;
            porDia.merge(dia, min, Integer::sum);
            if (s.tecnica() != null) porTecnica.merge(s.tecnica(), 1, Integer::sum);
            String materia = materiaDaTarefa.get(s.tarefaId());
            if (materia != null) porMateria.merge(materia, min, Integer::sum);
            porDiaSemana.merge(dia.getDayOfWeek(), min, Integer::sum);
            porHora.merge(s.inicio().getHour(), min, Integer::sum);
        }

        int concluidas = 0, concluidasSemana = 0;
        LocalDate primeiraTarefa = null;
        for (Lembrete t : tarefas) {
            if (t.getCriadaEm() != null) {
                LocalDate c = t.getCriadaEm().toLocalDate();
                if (primeiraTarefa == null || c.isBefore(primeiraTarefa)) primeiraTarefa = c;
            }
            if (!t.isFeito()) continue;
            concluidas++;
            LocalDate quando = diaDaConclusao(t);
            if (quando != null && !quando.isBefore(inicioSemana) && !quando.isAfter(hoje)) concluidasSemana++;
        }

        LocalDate primeiraSessao = porDia.isEmpty() ? null : porDia.keySet().iterator().next();
        int media = 0;
        if (primeiraSessao != null) {
            long dias = ChronoUnit.DAYS.between(primeiraSessao, hoje) + 1;
            media = (int) Math.round((double) total / dias);
        }
        LocalDate desde = primeiraSessao;
        if (primeiraTarefa != null && (desde == null || primeiraTarefa.isBefore(desde))) desde = primeiraTarefa;

        int[] seq = sequencias(new TreeSet<>(porDia.keySet()), hoje);
        return new Resumo(total, semana, media, porDia.size(), seq[0], seq[1], concluidas, concluidasSemana,
                maior(porTecnica), maior(porMateria), maior(porDiaSemana), maior(porHora), desde);
    }

    /** Minutos focados em cada um dos últimos {@code dias} dias (do mais antigo até hoje, com zeros). */
    public Map<LocalDate, Integer> minutosPorDia(List<SessaoFoco> sessoes, LocalDate hoje, int dias) {
        Map<LocalDate, Integer> r = new LinkedHashMap<>();
        for (int i = dias - 1; i >= 0; i--) r.put(hoje.minusDays(i), 0);
        for (SessaoFoco s : sessoes) {
            if (s.inicio() == null) continue;
            r.computeIfPresent(s.inicio().toLocalDate(), (d, m) -> m + Math.max(0, s.minutosFoco()));
        }
        return r;
    }

    /**
     * Histórico de tarefas concluídas, da mais recente para a mais antiga.
     *
     * @param materia null/"" = todas
     * @param busca   trecho do título ou da matéria, sem diferenciar acentos e maiúsculas
     */
    public List<Lembrete> concluidas(List<Lembrete> tarefas, String materia, String busca) {
        String termo = normalizar(busca);
        return tarefas.stream()
                .filter(Lembrete::isFeito)
                .filter(t -> materia == null || materia.isBlank() || materia.equalsIgnoreCase(t.getMateria()))
                .filter(t -> termo.isEmpty() || normalizar(t.getTitulo()).contains(termo)
                        || normalizar(t.getMateria()).contains(termo))
                .sorted(Comparator.comparing(EstatisticasService::momentoDaConclusao,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    /** Matérias que aparecem nas tarefas concluídas (para o filtro), em ordem alfabética. */
    public List<String> materiasConcluidas(List<Lembrete> tarefas) {
        return tarefas.stream().filter(Lembrete::isFeito).map(Lembrete::getMateria)
                .filter(Objects::nonNull).map(String::trim).filter(m -> !m.isEmpty())
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    /** Rótulo do grupo no histórico: "Hoje", "Ontem", "12 de dezembro" (ou "Sem data"). */
    public static String rotuloDoDia(LocalDate dia, LocalDate hoje) {
        if (dia == null) return "Sem data";
        if (dia.equals(hoje)) return "Hoje";
        if (dia.equals(hoje.minusDays(1))) return "Ontem";
        String padrao = dia.getYear() == hoje.getYear() ? "d 'de' MMMM" : "d 'de' MMMM 'de' yyyy";
        return dia.format(DateTimeFormatter.ofPattern(padrao, PT));
    }

    /** Quando a tarefa foi concluída; tarefas antigas sem esse campo usam o dia agendado. */
    public static LocalDate diaDaConclusao(Lembrete t) {
        LocalDateTime m = momentoDaConclusao(t);
        return m == null ? null : m.toLocalDate();
    }

    private static LocalDateTime momentoDaConclusao(Lembrete t) {
        if (t.getConcluidaEm() != null) return t.getConcluidaEm();
        return t.isAgendado() ? t.getInicioDataHora() : null;
    }

    // ------------------------------------------------------------------

    /** @return {melhor, atual} */
    static int[] sequencias(TreeSet<LocalDate> dias, LocalDate hoje) {
        int melhor = 0, corrida = 0;
        LocalDate anterior = null;
        for (LocalDate d : dias) {
            corrida = anterior != null && anterior.plusDays(1).equals(d) ? corrida + 1 : 1;
            melhor = Math.max(melhor, corrida);
            anterior = d;
        }
        int atual = 0;
        LocalDate d = dias.contains(hoje) ? hoje : hoje.minusDays(1);
        while (dias.contains(d)) {
            atual++;
            d = d.minusDays(1);
        }
        return new int[]{melhor, atual};
    }

    private static <K> K maior(Map<K, Integer> contagem) {
        return contagem.entrySet().stream()
                .max(Map.Entry.<K, Integer>comparingByValue())
                .map(Map.Entry::getKey).orElse(null);
    }

    static LocalDate inicioDaSemana(LocalDate d) {
        return d.minusDays(d.getDayOfWeek().getValue() % 7);
    }

    private static String normalizar(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim();
    }

}
