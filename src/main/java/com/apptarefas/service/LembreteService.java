package com.apptarefas.service;

import com.apptarefas.model.Lembrete;
import com.apptarefas.persistencia.Armazenamento;
import com.apptarefas.persistencia.JsonRepositorio;
import com.apptarefas.persistencia.Repositorio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/** Tarefas do app. Toda alteração é salva na hora no repositório. */
public class LembreteService {

    private final Repositorio<Lembrete> repositorio;
    private final List<Lembrete> lembretes = new ArrayList<>();
    private final List<Runnable> ouvintes = new CopyOnWriteArrayList<>();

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

    // ---------- alterações ----------

    public void adicionar(Lembrete lembrete) {
        lembretes.add(lembrete);
        salvar();
        notificar();
    }

    public void remover(Lembrete lembrete) {
        lembretes.remove(lembrete);
        salvar();
        notificar();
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
