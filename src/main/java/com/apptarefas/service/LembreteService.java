package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.persistencia.Armazenamento;
import com.apptarefas.persistencia.JsonRepositorio;
import com.apptarefas.persistencia.Repositorio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/** Tarefas do app. Toda alteração é salva na hora no repositório. */
public class LembreteService {

    private final Repositorio<Lembrete> repositorio;
    private final List<Lembrete> lembretes = new ArrayList<>();
    private final List<Runnable> ouvintes = new CopyOnWriteArrayList<>();
    private final PreparacaoService preparacao = new PreparacaoService();

    /** Usa ~/.taskgen/tarefas.json. */
    public LembreteService() {
        this(new JsonRepositorio<>(Armazenamento.arquivo(Armazenamento.TAREFAS), Lembrete.class));
    }

    public LembreteService(Repositorio<Lembrete> repositorio) {
        this.repositorio = repositorio;
        for (Lembrete l : repositorio.listar()) {
            if (l.getId() != null) lembretes.add(l);
        }
    }

    // ---------- consultas ----------

    public List<Lembrete> todas() {
        return List.copyOf(lembretes);
    }

    public Optional<Lembrete> porId(String id) {
        if (id == null) return Optional.empty();
        return lembretes.stream().filter(l -> id.equals(l.getId())).findFirst();
    }

    /** Tarefas ainda sem dia/horário (lista lateral). */
    public List<Lembrete> semHorario() {
        return lembretes.stream().filter(l -> !l.isAgendado()).toList();
    }

    /** Todas as tarefas que já têm dia e horário. */
    public List<Lembrete> agendados() {
        return lembretes.stream().filter(Lembrete::isAgendado).toList();
    }

    /** Tarefas agendadas entre {@code inicio} e os 6 dias seguintes. */
    public List<Lembrete> daSemana(LocalDate inicio) {
        LocalDate fim = inicio.plusDays(7);
        return lembretes.stream()
                .filter(Lembrete::isAgendado)
                .filter(l -> !l.getDia().isBefore(inicio) && l.getDia().isBefore(fim))
                .toList();
    }

    // ---------- preparação (tarefas vinculadas) ----------

    /** Quantas sessões de preparação estão feitas, de quantas. */
    public record ProgressoPreparo(int feitas, int total) {
        public boolean preparado() { return total > 0 && feitas == total; }
    }

    /** Sessões ligadas ao evento (concluídas ou não), em ordem cronológica (sem horário no fim). */
    public List<Lembrete> preparacoesDe(Lembrete evento) {
        if (evento == null || evento.getId() == null) return List.of();
        return lembretes.stream()
                .filter(l -> evento.getId().equals(l.getVinculadaA()))
                .sorted(Comparator.comparing((Lembrete l) -> !l.isAgendado())
                        .thenComparing(l -> l.isAgendado() ? l.getInicioDataHora() : LocalDateTime.MAX))
                .toList();
    }

    public List<Lembrete> preparacoesPendentes(Lembrete evento) {
        return preparacoesDe(evento).stream().filter(l -> !l.isFeito()).toList();
    }

    public ProgressoPreparo progressoPreparo(Lembrete evento) {
        List<Lembrete> preps = preparacoesDe(evento);
        return new ProgressoPreparo((int) preps.stream().filter(Lembrete::isFeito).count(), preps.size());
    }

    /** Evento que a sessão prepara (vazio se ela não é de preparação ou o evento sumiu). */
    public Optional<Lembrete> eventoDe(Lembrete sessao) {
        return sessao == null ? Optional.empty() : porId(sessao.getVinculadaA());
    }

    /** Salva o evento e suas sessões de uma vez (um salvamento, um aviso). */
    public void adicionarComPreparacoes(Lembrete evento, List<Lembrete> preparacoes) {
        lembretes.add(evento);
        for (Lembrete p : preparacoes) {
            p.setVinculadaA(evento.getId());
            lembretes.add(p);
        }
        salvar();
        notificar();
    }

    /**
     * Mais uma sessão de preparação (50 min, nos 3 dias antes do evento).
     *
     * @return a sessão criada, ou vazio se não houve horário livre
     */
    public Optional<Lembrete> adicionarPreparacao(Lembrete evento, LocalDateTime agora) {
        List<Lembrete> plano = preparacao.planejar(evento, 1, 50, 3, lembretes, agora);
        if (plano.isEmpty()) return Optional.empty();
        lembretes.add(plano.get(0));
        salvar();
        notificar();
        return Optional.of(plano.get(0));
    }

    /**
     * O evento mudou de horário: replaneja as sessões não concluídas mantendo a mesma antecedência
     * (quantos dias antes do evento a primeira delas estava).
     *
     * @param inicioAntigo início do evento antes de mover
     * @return quantas sessões não couberam (essas ficam sem horário, na lista lateral)
     */
    public int reagendarPreparacoes(Lembrete evento, LocalDateTime inicioAntigo, LocalDateTime agora) {
        List<Lembrete> pendentes = preparacoesPendentes(evento);
        if (pendentes.isEmpty()) return 0;
        int diasAntes = antecedencia(pendentes, inicioAntigo);
        List<Lembrete> outros = lembretes.stream().filter(l -> !pendentes.contains(l)).toList();
        List<LocalDateTime> horarios = preparacao.horarios(evento,
                pendentes.stream().map(Lembrete::getDuracao).toList(), diasAntes, outros, agora);
        int naoCouberam = 0;
        for (int i = 0; i < pendentes.size(); i++) {
            LocalDateTime h = horarios.get(i);
            if (h == null) {
                pendentes.get(i).desagendar();
                naoCouberam++;
            } else {
                pendentes.get(i).agendar(h.toLocalDate(), h.toLocalTime());
            }
        }
        salvar();
        notificar();
        return naoCouberam;
    }

    /** Dias entre a primeira sessão agendada e o evento (mínimo 1; sem referência, 2). */
    static int antecedencia(List<Lembrete> sessoes, LocalDateTime inicioEvento) {
        return sessoes.stream()
                .filter(Lembrete::isAgendado)
                .mapToLong(l -> ChronoUnit.DAYS.between(l.getDia(), inicioEvento.toLocalDate()))
                .max()
                .stream()
                .mapToInt(d -> (int) Math.max(1, d))
                .findFirst()
                .orElse(2);
    }

    /**
     * Exclui o evento. Com {@code comPreparacoes}, as sessões não concluídas vão junto;
     * as que sobram (concluídas, ou todas sem a opção) ficam soltas.
     */
    public void removerEvento(Lembrete evento, boolean comPreparacoes) {
        for (Lembrete p : preparacoesDe(evento)) {
            if (comPreparacoes && !p.isFeito()) lembretes.remove(p);
            else p.setVinculadaA(null);
        }
        lembretes.remove(evento);
        salvar();
        notificar();
    }

    // ---------- alterações ----------

    public void adicionar(Lembrete lembrete) {
        lembretes.add(lembrete);
        salvar();
        notificar();
    }

    /** Remove a tarefa; se ela era um evento com preparação, as sessões ficam soltas. */
    public void remover(Lembrete lembrete) {
        removerEvento(lembrete, false);
    }

    /** Marca/desmarca como feita (guardando quando foi concluída). */
    public void marcarFeito(Lembrete l, boolean feito, LocalDateTime agora) {
        if (l.isFeito() == feito) return;
        l.setFeito(feito);
        l.setConcluidaEm(feito ? agora : null);
        salvar();
        notificar();
    }

    /**
     * Conclui a tarefa e devolve a ação que desfaz exatamente essa conclusão
     * (restaura {@code feito} e {@code concluidaEm} como estavam antes).
     */
    public Runnable concluir(Lembrete l, LocalDateTime agora) {
        boolean feitoAntes = l.isFeito();
        LocalDateTime concluidaAntes = l.getConcluidaEm();
        l.setFeito(true);
        l.setConcluidaEm(agora);
        salvar();
        notificar();
        return () -> {
            l.setFeito(feitoAntes);
            l.setConcluidaEm(concluidaAntes);
            salvar();
            notificar();
        };
    }

    /** Troca a cor da tarefa (null ou valor inválido = volta à cor padrão do tipo). */
    public void definirCor(Lembrete l, String hex) {
        l.setCor(Cores.normalizar(hex));
        salvar();
        notificar();
    }

    /** Soma uma sessão de foco à tarefa. */
    public void registrarFoco(Lembrete l, int minutos) {
        l.setMinutosFocados(l.getMinutosFocados() + minutos);
        l.setSessoes(l.getSessoes() + 1);
        salvar();
        notificar();
    }

    /** Grava o estado atual (chamado depois de editar, arrastar ou redimensionar). */
    public void salvar() {
        repositorio.salvarTodos(lembretes);
    }

    // ---------- avisos ----------

    /** Chamado quando tarefas mudam por fora da Agenda (conclusão, foco, desfazer...). */
    public void aoMudar(Runnable ouvinte) {
        ouvintes.add(ouvinte);
    }

    private void notificar() {
        ouvintes.forEach(Runnable::run);
    }
}
