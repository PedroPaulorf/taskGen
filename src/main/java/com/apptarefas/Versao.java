package com.apptarefas;

import java.io.InputStream;
import java.util.Properties;

/** Versão do app, vinda da {@code <version>} do pom.xml (via versao.properties). */
public final class Versao {

    private static final String ATUAL = carregar();

    private Versao() {
    }

    /** Ex.: "1.1.0" ("dev" se o arquivo não foi gerado pelo Maven). */
    public static String atual() {
        return ATUAL;
    }

    private static String carregar() {
        try (InputStream in = Versao.class.getResourceAsStream("versao.properties")) {
            if (in == null) return "dev";
            Properties p = new Properties();
            p.load(in);
            String v = p.getProperty("versao", "").trim();
            return v.isEmpty() || v.startsWith("${") ? "dev" : v;
        } catch (Exception e) {
            return "dev";
        }
    }
}
