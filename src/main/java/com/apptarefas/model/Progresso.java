package com.apptarefas.model;

import java.util.Map;
import java.util.TreeMap;

/**
 * Resumo gravado em ~/.taskgen/progresso.json.
 * É sempre recalculado a partir das sessões de foco (elas são a fonte da verdade).
 */
public class Progresso {

    public int streakKaizen;
    public int metaKaizenHoje;
    /** "yyyy-MM-dd" → minutos de foco no dia. */
    public Map<String, Integer> minutosPorDia = new TreeMap<>();
    public String atualizadoEm;
}
