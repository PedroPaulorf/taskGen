package com.apptarefas.persistencia;

import java.util.ArrayList;
import java.util.List;

/** Repositório só em memória, para testes. Conta quantas vezes foi salvo. */
public class RepositorioEmMemoria<T> implements Repositorio<T> {

    private final List<T> itens = new ArrayList<>();
    public int salvamentos;

    @Override
    public List<T> listar() {
        return new ArrayList<>(itens);
    }

    @Override
    public void salvarTodos(List<T> novos) {
        itens.clear();
        itens.addAll(novos);
        salvamentos++;
    }
}
