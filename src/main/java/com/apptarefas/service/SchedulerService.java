package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.Prioridade;
import com.apptarefas.model.Tecnica;
import com.apptarefas.model.TipoTarefa;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Encontra um horário livre para uma tarefa nova.
 * <ul>
 *   <li>Só dentro da janela do calendário (padrão 07:00–22:00; o app usa o horário das
 *       Configurações), em passos de 15 min, a partir de agora, sem sobrepor eventos.</li>
 *   <li>Alta: primeiro horário livre possível. Média: hoje se houver espaço, senão a partir de amanhã.
 *       Baixa: dentre os próximos 7 dias, o dia com menos eventos.</li>
 *   <li>Estudo com Prova da mesma matéria no futuro: tenta encaixar antes da prova.</li>
 * </ul>
 */
public class SchedulerService {

    public static final LocalTime ABERTURA = LocalTime.of(7, 0);
    public static final LocalTime FECHAMENTO = LocalTime.of(22, 0);
    public static final int PASSO = 15;

    /** Janela usada por quem cria o serviço sem dizer qual (o app ajusta pelas Configurações). */
    private static volatile LocalTime[] janelaPadrao = {ABERTURA, FECHAMENTO};

    private final LocalTime abertura;
    private final LocalTime fechamento;

    public SchedulerService() {
        this(janelaPadrao[0], janelaPadrao[1]);
    }

    /** @param fechamento {@code LocalTime.MAX} (ou 23:59) para ir até o fim do dia */
    public SchedulerService(LocalTime abertura, LocalTime fechamento) {
        this.abertura = abertura;
        this.fechamento = fechamento;
    }

    /** Horas cheias do calendário (fim 24 = meia-noite). Afeta os serviços criados depois. */
    public static void definirJanelaPadrao(int horaInicio, int horaFim) {
        janelaPadrao = new LocalTime[]{LocalTime.of(horaInicio, 0),
                horaFim >= 24 ? LocalTime.of(23, 59) : LocalTime.of(horaFim, 0)};
    }
    static final int DIAS_BUSCA = 60;
    static final int DIAS_BAIXA = 7;

    public record Pedido(TipoTarefa tipo, String materia, Prioridade prioridade, int duracaoMin) {}

    /** Horário sugerido. {@code prova} é a prova que limitou a busca (ou null). */
    public record Sugestao(LocalDateTime inicio, LocalDateTime fim, Lembrete prova) {}

    public Optional<Sugestao> sugerir(Pedido p, List<Lembrete> existentes, LocalDateTime agora) {
        LocalDateTime de = arredondarParaCima(agora);
        List<Lembrete> agendados = existentes.stream().filter(Lembrete::isAgendado).toList();
        int dur = p.duracaoMin();

        Lembrete prova = p.tipo() == TipoTarefa.ESTUDO ? proximaProva(p.materia(), agendados, agora) : null;
        if (prova != null) {
            Optional<LocalDateTime> antes = buscar(p.prioridade(), dur, agendados, de, prova.getInicioDataHora());
            if (antes.isPresent()) {
                return antes.map(i -> new Sugestao(i, i.plusMinutes(dur), prova));
            }
        }
        return buscar(p.prioridade(), dur, agendados, de, null)
                .map(i -> new Sugestao(i, i.plusMinutes(dur), null));
    }

    /** Técnica automática para Estudo: até 50 min → Pomodoro; 1h30 ou mais → Flowtime. */
    public static Tecnica tecnicaPara(TipoTarefa tipo, int duracaoMin) {
        if (tipo != TipoTarefa.ESTUDO) return null;
        return duracaoMin <= 50 ? Tecnica.POMODORO : Tecnica.FLOWTIME;
    }

    public static String descreverTecnica(Tecnica t, int duracaoMin) {
        if (t == null) return "";
        if (t == Tecnica.POMODORO) {
            int ciclos = Math.max(1, duracaoMin / 25);
            return t.getEmoji() + " " + t.getNome() + (ciclos > 1 ? " (" + ciclos + " ciclos)" : "");
        }
        return t.getEmoji() + " " + t.getNome();
    }

    // ------------------------------------------------------------------

    private Optional<LocalDateTime> buscar(Prioridade prioridade, int dur, List<Lembrete> ev,
                                           LocalDateTime de, LocalDateTime limite) {
        LocalDate primeiroDia = de.toLocalDate();
        int dias = limite == null
                ? DIAS_BUSCA
                : (int) ChronoUnit.DAYS.between(primeiroDia, limite.toLocalDate()) + 1;
        if (dias <= 0) return Optional.empty();

        if (prioridade == Prioridade.BAIXA) {
            LocalDate melhorDia = null;
            LocalDateTime melhorInicio = null;
            long menosEventos = Long.MAX_VALUE;
            for (int i = 0; i < Math.min(dias, DIAS_BAIXA); i++) {
                LocalDate dia = primeiroDia.plusDays(i);
                Optional<LocalDateTime> livre = primeiroLivreNoDia(dia, dur, ev, de, limite);
                if (livre.isEmpty()) continue;
                long qtd = ev.stream().filter(l -> l.getDia().equals(dia)).count();
                if (qtd < menosEventos) {
                    menosEventos = qtd;
                    melhorDia = dia;
                    melhorInicio = livre.get();
                }
            }
            if (melhorDia != null) return Optional.of(melhorInicio);
        }

        // ALTA e MÉDIA (e BAIXA sem espaço na primeira semana): primeiro horário livre, dia a dia.
        for (int i = 0; i < dias; i++) {
            Optional<LocalDateTime> livre = primeiroLivreNoDia(primeiroDia.plusDays(i), dur, ev, de, limite);
            if (livre.isPresent()) return livre;
        }
        return Optional.empty();
    }

    Optional<LocalDateTime> primeiroLivreNoDia(LocalDate dia, int dur, List<Lembrete> ev,
                                               LocalDateTime de, LocalDateTime limite) {
        LocalDateTime t = dia.atTime(abertura);
        if (t.isBefore(de)) t = de;
        LocalDateTime fimDoDia = dia.atTime(fechamento);
        List<Lembrete> doDia = ev.stream()
                .filter(l -> l.getDia().equals(dia))
                .sorted(Comparator.comparing(Lembrete::getInicioDataHora))
                .toList();

        while (!t.plusMinutes(dur).isAfter(fimDoDia)) {
            LocalDateTime fim = t.plusMinutes(dur);
            if (limite != null && fim.isAfter(limite)) return Optional.empty();
            LocalDateTime inicio = t;
            Optional<Lembrete> conflito = doDia.stream()
                    .filter(l -> l.getInicioDataHora().isBefore(fim) && l.getFimDataHora().isAfter(inicio))
                    .findFirst();
            if (conflito.isEmpty()) return Optional.of(t);
            t = arredondarParaCima(conflito.get().getFimDataHora());
        }
        return Optional.empty();
    }

    private static Lembrete proximaProva(String materia, List<Lembrete> ev, LocalDateTime agora) {
        if (materia == null || materia.isBlank()) return null;
        return ev.stream()
                .filter(l -> l.getTipo() == TipoTarefa.PROVA)
                .filter(l -> materia.equalsIgnoreCase(l.getMateria()))
                .filter(l -> l.getInicioDataHora().isAfter(agora))
                .min(Comparator.comparing(Lembrete::getInicioDataHora))
                .orElse(null);
    }

    static LocalDateTime arredondarParaCima(LocalDateTime t) {
        LocalDateTime base = t.truncatedTo(ChronoUnit.MINUTES);
        boolean exato = base.equals(t) && base.getMinute() % PASSO == 0;
        if (exato) return base;
        int resto = base.getMinute() % PASSO;
        return base.plusMinutes(PASSO - resto);
    }
}
