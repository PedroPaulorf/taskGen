package com.apptarefas.persistencia;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Pasta de dados do app: {@code ~/.taskgen/}. */
public final class Armazenamento {

    public static final String TAREFAS = "tarefas.json";
    public static final String MATERIAS = "materias.json";
    public static final String PROGRESSO = "progresso.json";
    public static final String SESSOES = "sessoes.json";

    private Armazenamento() {
    }

    /** {@code ~/.taskgen}, criada se ainda não existir. */
    public static Path pasta() {
        Path pasta = Path.of(System.getProperty("user.home"), ".taskgen");
        try {
            Files.createDirectories(pasta);
        } catch (IOException e) {
            System.err.println("Não consegui criar " + pasta + ": " + e.getMessage());
        }
        return pasta;
    }

    public static Path arquivo(String nome) {
        return pasta().resolve(nome);
    }

    /**
     * Versões antigas salvavam na pasta onde o app era aberto (lembretes.json, materias.json).
     * Na primeira execução, copia esses arquivos para ~/.taskgen (os originais ficam onde estão).
     */
    public static void migrarArquivosAntigos() {
        // o app já se chamou "Ritmo" e guardava tudo em ~/.ritmo
        Path antiga = Path.of(System.getProperty("user.home"), ".ritmo");
        for (String nome : new String[]{TAREFAS, MATERIAS, SESSOES, PROGRESSO}) {
            copiarSeFaltar(antiga.resolve(nome), arquivo(nome));
        }
        copiarSeFaltar(Path.of("lembretes.json"), arquivo(TAREFAS));
        copiarSeFaltar(Path.of("materias.json"), arquivo(MATERIAS));
    }

    private static void copiarSeFaltar(Path antigo, Path novo) {
        if (Files.exists(novo) || !Files.isRegularFile(antigo)) return;
        try {
            Files.copy(antigo, novo, StandardCopyOption.COPY_ATTRIBUTES);
            System.out.println("Dados migrados: " + antigo.toAbsolutePath() + " → " + novo);
        } catch (IOException e) {
            System.err.println("Não consegui migrar " + antigo + ": " + e.getMessage());
        }
    }
}
