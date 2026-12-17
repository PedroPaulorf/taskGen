package com.apptarefas.service;

import com.apptarefas.model.Configuracao;
import com.apptarefas.persistencia.ArquivoJson;
import com.apptarefas.persistencia.Armazenamento;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Preferências do app em ~/.taskgen/config.json: nome, horário do calendário, meta diária
 * e fim de semana. O arquivo é compartilhado com o {@link SomService}: toda gravação relê
 * o disco antes, para não apagar o que o outro serviço salvou.
 */
public class ConfiguracaoService {

    public static final int HORA_INICIO_PADRAO = 8;
    public static final int HORA_FIM_PADRAO = 22;
    public static final int META_PADRAO = 120;
    public static final int INTERVALO_MINIMO_HORAS = 4;

    private final ArquivoJson<Configuracao> arquivo;
    private Configuracao config;
    private final List<Runnable> ouvintes = new CopyOnWriteArrayList<>();

    public ConfiguracaoService() {
        this(arquivoPadrao());
    }

    public ConfiguracaoService(ArquivoJson<Configuracao> arquivo) {
        this.arquivo = arquivo;
        this.config = arquivo.ler();
    }

    public static ArquivoJson<Configuracao> arquivoPadrao() {
        return new ArquivoJson<>(Armazenamento.arquivo("config.json"), Configuracao.class, Configuracao::new);
    }

    // ---------- leitura (com padrões) ----------

    /** Nome para a saudação; sem nome salvo, o do usuário do sistema (ou "" se não parecer um nome). */
    public String nome() {
        if (config.nome != null && !config.nome.isBlank()) return config.nome.trim();
        return nomeDoSistema(System.getProperty("user.name"));
    }

    public int horaInicio() {
        int[] h = horarioValido(config.horaInicioCalendario, config.horaFimCalendario);
        return h[0];
    }

    public int horaFim() {
        int[] h = horarioValido(config.horaInicioCalendario, config.horaFimCalendario);
        return h[1];
    }

    public int metaDiariaMinutos() {
        Integer m = config.metaDiariaMinutos;
        return m == null || m < 5 ? META_PADRAO : Math.min(m, 24 * 60);
    }

    public boolean esconderFimDeSemana() {
        return Boolean.TRUE.equals(config.esconderFimDeSemana);
    }

    /** Sem tema salvo (ou valor desconhecido), o app abre no claro. */
    public boolean temaEscuro() {
        return "escuro".equals(config.tema);
    }

    // ---------- escrita ----------

    public void definirNome(String nome) {
        gravar(c -> c.nome = nome == null || nome.isBlank() ? null : nome.trim());
    }

    /**
     * Muda o horário da grade.
     *
     * @return null se salvou, ou a mensagem de erro (nada é salvo)
     */
    public String definirHorario(int inicio, int fim) {
        String erro = validarHorario(inicio, fim);
        if (erro != null) return erro;
        gravar(c -> {
            c.horaInicioCalendario = inicio;
            c.horaFimCalendario = fim;
        });
        return null;
    }

    public void definirMetaDiaria(int minutos) {
        gravar(c -> c.metaDiariaMinutos = Math.max(5, Math.min(minutos, 24 * 60)));
    }

    public void definirEsconderFimDeSemana(boolean esconder) {
        gravar(c -> c.esconderFimDeSemana = esconder);
    }

    public void definirTemaEscuro(boolean escuro) {
        gravar(c -> c.tema = escuro ? "escuro" : "claro");
    }

    /** Avisado depois de qualquer mudança salva. */
    public void aoMudar(Runnable ouvinte) {
        ouvintes.add(ouvinte);
    }

    private void gravar(java.util.function.Consumer<Configuracao> mudanca) {
        Configuracao noDisco = arquivo.ler(); // relê: o SomService também grava aqui
        mudanca.accept(noDisco);
        arquivo.escrever(noDisco);
        config = noDisco;
        ouvintes.forEach(Runnable::run);
    }

    // ---------- regras ----------

    /** Horas cheias, início antes do fim, pelo menos 4 h de intervalo. null = válido. */
    public static String validarHorario(int inicio, int fim) {
        if (inicio < 0 || inicio > 23 || fim < 1 || fim > 24) return "Use horas entre 00:00 e 24:00";
        if (inicio >= fim) return "O início precisa ser antes do fim";
        if (fim - inicio < INTERVALO_MINIMO_HORAS) return "Deixe pelo menos " + INTERVALO_MINIMO_HORAS + " h no calendário";
        return null;
    }

    /** Valores salvos inválidos (ou ausentes) voltam ao padrão 08:00–22:00. */
    static int[] horarioValido(Integer inicio, Integer fim) {
        int i = inicio == null ? HORA_INICIO_PADRAO : inicio;
        int f = fim == null ? HORA_FIM_PADRAO : fim;
        if (validarHorario(i, f) != null) return new int[]{HORA_INICIO_PADRAO, HORA_FIM_PADRAO};
        return new int[]{i, f};
    }

    /** "maria" → "Maria"; "joão silva" → "João"; "jp123" → "". */
    static String nomeDoSistema(String login) {
        if (login == null) return "";
        String primeiro = login.trim().split("[\\s._-]+")[0];
        if (primeiro.length() < 2 || !primeiro.chars().allMatch(Character::isLetter)) return "";
        return primeiro.substring(0, 1).toUpperCase(Locale.ROOT) + primeiro.substring(1).toLowerCase(Locale.ROOT);
    }
}
