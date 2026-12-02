package com.apptarefas;

/**
 * Ponto de entrada do jar/instalador. Precisa ser uma classe que NÃO estende Application:
 * assim o JavaFX pode ser carregado do classpath (sem module-path).
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        App.main(args);
    }
}
