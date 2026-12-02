package com.apptarefas.service;

import com.apptarefas.model.Progresso;
import com.apptarefas.model.SessaoFoco;
import com.apptarefas.model.Tecnica;
import com.apptarefas.persistencia.ArquivoJson;
import com.apptarefas.persistencia.Armazenamento;
import com.apptarefas.persistencia.JsonRepositorio;
import com.apptarefas.persistencia.Repositorio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Sessões de foco: registro, minutos por dia e streak do Kaizen.
 * As sessões são a fonte da verdade; o progresso.json é só um resumo recalculado a partir delas.
 */
public class SessaoService {

    /** Meta do Kaizen no primeiro dia; cada dia seguido cumprido soma 1 min. */
    public static final int META_KAIZEN_INICIAL = 5;

    private final Repositorio<SessaoFoco> repositorio;
    private final LembreteService lembretes;
    private final ArquivoJson<Progresso> progresso; // pode ser null (testes)
    private final List<SessaoFoco> sessoes = new ArrayList<>();
    private final List<Runnable> ouvintes = new CopyOnWriteArrayList<>();

    /** Usa ~/.taskgen/sessoes.json e ~/.taskgen/progresso.json. */
    public SessaoService(LembreteService lembretes) {
        this(new JsonRepositorio<>(Armazenamento.arquivo(Armazenamento.SESSOES), SessaoFoco.class), lembretes,
                new ArquivoJson<>(Armazenamento.arquivo(Armazenamento.PROGRESSO), Progresso.class, Progresso::new));
    }

    public SessaoService(Repositorio<SessaoFoco> repositorio, LembreteService lembretes,
                         ArquivoJson<Progresso> progresso) {
        this.repositorio = repositorio;
        this.lembretes = lembretes;
        this.progresso = progresso;
        for (SessaoFoco s : repositorio.listar()) {
            if (s.inicio() != null) sessoes.add(s);
        }
        gravarProgresso(LocalDate.now());
    }

    /**
     * Registra a sessão, soma os minutos e a sessão na tarefa vinculada e salva tudo.
     * Sessões com menos de 1 minuto são ignoradas.
     *
     * @return true se foi registrada
     */
    public boolean registrar(SessaoFoco s) {
        if (s.minutosFoco() < 1) return false;
        sessoes.add(s);
        repositorio.salvarTodos(sessoes);
        if (lembretes != null) {
            lembretes.porId(s.tarefaId()).ifPresent(t -> lembretes.registrarFoco(t, s.minutosFoco()));
        }
        gravarProgresso(LocalDate.now());
        ouvintes.forEach(Runnable::run);
        return true;
    }

    /** Atualiza o resultado de uma sessão já registrada (ex.: o usuário respondeu o modal de fim). */
    public void definirResultado(String sessaoId, SessaoFoco.Resultado resultado) {
        for (int i = 0; i < sessoes.size(); i++) {
            SessaoFoco s = sessoes.get(i);
            if (s.id().equals(sessaoId) && s.resultado() != resultado) {
                sessoes.set(i, new SessaoFoco(s.id(), s.tarefaId(), s.tecnica(), s.inicio(), s.fim(),
                        s.minutosFoco(), resultado));
                repositorio.salvarTodos(sessoes);
                return;
            }
        }
    }

    // ---------- consultas ----------

    public List<SessaoFoco> todas() {
        return List.copyOf(sessoes);
    }

    public List<SessaoFoco> doDia(LocalDate dia) {
        return sessoes.stream().filter(s -> s.inicio().toLocalDate().equals(dia)).toList();
    }

    public int minutosDoDia(LocalDate dia) {
        return doDia(dia).stream().mapToInt(SessaoFoco::minutosFoco).sum();
    }

    /** Minutos focados num dia em uma tarefa específica. */
    public int minutosNaTarefa(String tarefaId, LocalDate dia) {
        if (tarefaId == null) return 0;
        return doDia(dia).stream().filter(s -> tarefaId.equals(s.tarefaId()))
                .mapToInt(SessaoFoco::minutosFoco).sum();
    }

    public int sessoesDoDia(Tecnica tecnica, LocalDate dia) {
        return (int) doDia(dia).stream().filter(s -> s.tecnica() == tecnica).count();
    }

    public int minutosDoDia(Tecnica tecnica, LocalDate dia) {
        return doDia(dia).stream().filter(s -> s.tecnica() == tecnica).mapToInt(SessaoFoco::minutosFoco).sum();
    }

    /**
     * Dias seguidos em que houve pelo menos uma sessão com minutos ≥ meta daquele dia.
     * Hoje ainda sem sessão não quebra a sequência (o dia não acabou).
     */
    public int streakKaizen(LocalDate hoje) {
        return calcularKaizen(hoje)[0];
    }

    /** Meta de hoje = 5 min + dias seguidos cumpridos antes de hoje. */
    public int metaKaizen(LocalDate hoje) {
        return calcularKaizen(hoje)[1];
    }

    /** @return {streak, metaDeHoje} */
    private int[] calcularKaizen(LocalDate hoje) {
        Map<LocalDate, Integer> maiorSessao = new TreeMap<>();
        for (SessaoFoco s : sessoes) {
            maiorSessao.merge(s.inicio().toLocalDate(), s.minutosFoco(), Math::max);
        }
        int streak = 0;
        int metaHoje = META_KAIZEN_INICIAL;
        if (maiorSessao.isEmpty()) return new int[]{0, metaHoje};
        LocalDate dia = maiorSessao.keySet().iterator().next();
        for (; !dia.isAfter(hoje); dia = dia.plusDays(1)) {
            int meta = META_KAIZEN_INICIAL + streak;
            if (dia.equals(hoje)) metaHoje = meta;
            if (maiorSessao.getOrDefault(dia, 0) >= meta) {
                streak++;
            } else if (dia.isBefore(hoje)) {
                streak = 0;
            }
        }
        return new int[]{streak, metaHoje};
    }

    // ---------- avisos / progresso ----------

    public void aoMudar(Runnable ouvinte) {
        ouvintes.add(ouvinte);
    }

    private void gravarProgresso(LocalDate hoje) {
        if (progresso == null) return;
        Progresso p = new Progresso();
        p.streakKaizen = streakKaizen(hoje);
        p.metaKaizenHoje = metaKaizen(hoje);
        for (SessaoFoco s : sessoes) {
            p.minutosPorDia.merge(s.inicio().toLocalDate().toString(), s.minutosFoco(), Integer::sum);
        }
        p.atualizadoEm = LocalDateTime.now().withNano(0).toString();
        progresso.escrever(p);
    }
}
