package com.apptarefas.persistencia;

import java.util.List;

/**
 * Onde uma coleção de objetos fica guardada.
 * Hoje a implementação é {@link JsonRepositorio}; trocar por SQLite é só criar outra implementação.
 */
public interface Repositorio<T> {

    /** Tudo o que está salvo (lista vazia se não houver nada ou se o arquivo estiver ruim). */
    List<T> listar();

    /** Substitui o conteúdo salvo por {@code itens}. */
    void salvarTodos(List<T> itens);
}
