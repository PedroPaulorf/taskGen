package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.model.TipoTarefa;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Planeja as sessões de estudo que preparam um evento (prova, apresentação, entrega).
 * <ul>
 *   <li>Uma sessão por dia, espalhadas entre (evento − diasAntes) e a véspera.</li>
 *   <li>Horários livres pelo {@link SchedulerService} (07:00–22:00, sem sobrepor nada).</li>
 *   <li>Nunca no passado nem depois do início do evento.</li>
 *   <li>Se não couber tudo em dias diferentes, usa o próprio dia do evento (antes dele) e depois
 *       repete dias; o que mesmo assim não couber fica de fora (quem chama avisa quantas).</li>
 * </ul>
 */
public class PreparacaoService {

    public static final String PREFIXO = "📚 Preparar: ";

    private final SchedulerService scheduler = new SchedulerService();

    /** Sessões novas (ainda não salvas), em ordem cronológica. Pode devolver menos que {@code sessoes}. */
    public List<Lembrete> planejar(Lembrete evento, int sessoes, int duracaoMin, int diasAntes,
                                   List<Lembrete> existentes, LocalDateTime agora) {
        List<Integer> duracoes = Collections.nCopies(Math.max(0, sessoes), duracaoMin);
        List<LocalDateTime> horarios = horarios(evento, duracoes, diasAntes, existentes, agora);
        List<Lembrete> criadas = new ArrayList<>();
        for (LocalDateTime h : horarios) {
            if (h == null) continue;
            Lembrete s = novaSessao(evento, duracaoMin);
            s.agendar(h.toLocalDate(), h.toLocalTime());
            criadas.add(s);
        }
        criadas.sort(Comparator.comparing(Lembrete::getInicioDataHora));
        return criadas;
    }

    /**
     * Um horário para cada duração pedida (mesma ordem); null onde não coube.
     * Usado também para reagendar sessões que já existem.
     */
    public List<LocalDateTime> horarios(Lembrete evento, List<Integer> duracoes, int diasAntes,
                                        List<Lembrete> existentes, LocalDateTime agora) {
        List<LocalDateTime> resultado = new ArrayList<>(Collections.nCopies(duracoes.size(), null));
        if (evento == null || !evento.isAgendado() || duracoes.isEmpty()) return resultado;

        LocalDateTime limite = evento.getInicioDataHora();
        LocalDateTime de = SchedulerService.arredondarParaCima(agora);
        if (!de.isBefore(limite)) return resultado;

        List<Lembrete> ocupados = new ArrayList<>(existentes.stream()
                .filter(Lembrete::isAgendado)
                .filter(l -> l != evento)
                .toList());
        ocupados.add(evento);

        LocalDate diaEvento = limite.toLocalDate();
        LocalDate hoje = de.toLocalDate();
        List<LocalDate> dias = new ArrayList<>(); // da mais antiga até a véspera, sem passado
        for (int i = Math.max(1, diasAntes); i >= 1; i--) {
            LocalDate d = diaEvento.minusDays(i);
            if (!d.isBefore(hoje)) dias.add(d);
        }

        // 1ª passada: uma sessão por dia, começando pelos dias "ideais" (espalhados)
        Set<LocalDate> ordem = new LinkedHashSet<>(espalhar(dias, duracoes.size()));
        ordem.addAll(dias);
        ordem.add(diaEvento);
        int proxima = 0;
        for (LocalDate d : ordem) {
            if (proxima >= duracoes.size()) break;
            Optional<LocalDateTime> h = encaixar(d, duracoes.get(proxima), ocupados, de, limite);
            if (h.isPresent()) {
                registrar(resultado, proxima, h.get(), duracoes.get(proxima), ocupados, evento);
                proxima++;
            }
        }

        // 2ª passada: aperta mais de uma por dia, em ordem cronológica, enquanto couber
        List<LocalDate> todos = new ArrayList<>(dias);
        todos.add(diaEvento);
        boolean coube = true;
        while (proxima < duracoes.size() && coube) {
            coube = false;
            for (LocalDate d : todos) {
                if (proxima >= duracoes.size()) break;
                Optional<LocalDateTime> h = encaixar(d, duracoes.get(proxima), ocupados, de, limite);
                if (h.isPresent()) {
                    registrar(resultado, proxima, h.get(), duracoes.get(proxima), ocupados, evento);
                    proxima++;
                    coube = true;
                }
            }
        }
        return resultado;
    }

    /** Sessão de estudo ligada ao evento (sem horário ainda). */
    public static Lembrete novaSessao(Lembrete evento, int duracaoMin) {
        Lembrete s = new Lembrete(PREFIXO + evento.getTitulo(), evento.getPrioridade());
        s.setTipo(TipoTarefa.ESTUDO);
        s.setMateria(evento.getMateria());
        s.setDuracao(duracaoMin);
        s.setTecnica(SchedulerService.tecnicaPara(TipoTarefa.ESTUDO, duracaoMin));
        s.setVinculadaA(evento.getId());
        return s;
    }

    // ------------------------------------------------------------------

    /** Escolhe {@code n} dias bem espalhados: o primeiro e a véspera, e o resto distribuído entre eles. */
    static List<LocalDate> espalhar(List<LocalDate> dias, int n) {
        if (dias.isEmpty() || n <= 0) return List.of();
        if (n == 1) return List.of(dias.get(0));
        if (n >= dias.size()) return dias;
        List<LocalDate> escolhidos = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int idx = (int) Math.round(i * (dias.size() - 1) / (double) (n - 1));
            if (!escolhidos.contains(dias.get(idx))) escolhidos.add(dias.get(idx));
        }
        return escolhidos;
    }

    private Optional<LocalDateTime> encaixar(LocalDate dia, int dur, List<Lembrete> ocupados,
                                             LocalDateTime de, LocalDateTime limite) {
        return scheduler.primeiroLivreNoDia(dia, dur, ocupados, de, limite);
    }

    private static void registrar(List<LocalDateTime> resultado, int i, LocalDateTime h, int dur,
                                  List<Lembrete> ocupados, Lembrete evento) {
        resultado.set(i, h);
        Lembrete marcador = novaSessao(evento, dur); // só para ocupar o horário nas próximas buscas
        marcador.agendar(h.toLocalDate(), h.toLocalTime());
        ocupados.add(marcador);
    }
}
