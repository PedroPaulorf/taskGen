package com.apptarefas.service;

import com.apptarefas.persistencia.ArquivoJson;
import com.apptarefas.persistencia.Armazenamento;

import java.util.Locale;

/**
 * Nome usado na saudação ("Boa noite, Ana 👋"), salvo em ~/.taskgen/config.json.
 * Sem nome configurado, tenta o usuário do sistema — mas só se parecer um nome de verdade
 * (logins como "jp123" ou "user01" ficam de fora e a saudação sai sem nome).
 */
public class PerfilService {

    /** Conteúdo do config.json (compartilhado com o {@link SomService}; campos novos vêm null em arquivos antigos). */
    public static class Config {
        public String nome;
        public Boolean somLigado;
        public Double volume;
    }

    private final ArquivoJson<Config> arquivo;
    private final Config config;

    public PerfilService() {
        this(new ArquivoJson<>(Armazenamento.arquivo("config.json"), Config.class, Config::new));
    }

    public PerfilService(ArquivoJson<Config> arquivo) {
        this.arquivo = arquivo;
        this.config = arquivo.ler();
    }

    /** Nome para a saudação, ou "" se não houver um bom. */
    public String nome() {
        if (config.nome != null && !config.nome.isBlank()) return config.nome.trim();
        return nomeDoSistema(System.getProperty("user.name"));
    }

    public void definirNome(String nome) {
        config.nome = nome == null ? null : nome.trim();
        Config noDisco = arquivo.ler(); // relê para não apagar o que outro serviço gravou
        noDisco.nome = config.nome;
        arquivo.escrever(noDisco);
    }

    /** "ana" → "Ana"; "joão silva" → "João"; "jp123" → "". */
    static String nomeDoSistema(String login) {
        if (login == null) return "";
        String primeiro = login.trim().split("[\\s._-]+")[0];
        if (primeiro.length() < 2 || !primeiro.chars().allMatch(Character::isLetter)) return "";
        return primeiro.substring(0, 1).toUpperCase(Locale.ROOT) + primeiro.substring(1).toLowerCase(Locale.ROOT);
    }
}
