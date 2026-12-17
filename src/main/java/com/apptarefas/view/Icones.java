package com.apptarefas.view;

import com.apptarefas.model.Tecnica;
import com.apptarefas.model.TipoTarefa;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

/** Ícones de linha (Feather) dos tipos e das técnicas, na cor do texto. */
final class Icones {

    private Icones() {
    }

    static FontIcon de(Feather icone) {
        FontIcon i = new FontIcon(icone);
        i.getStyleClass().add("icone");
        return i;
    }

    static FontIcon de(TipoTarefa tipo) {
        return de(switch (tipo) {
            case PROVA -> Feather.FILE_TEXT;
            case APRESENTACAO -> Feather.MIC;
            case ESTUDO -> Feather.BOOK_OPEN;
            case TRABALHO -> Feather.BRIEFCASE;
            case OUTRO -> Feather.BOOKMARK;
        });
    }

    static FontIcon de(Tecnica tecnica) {
        return de(switch (tecnica) {
            case POMODORO -> Feather.CLOCK;
            case KAIZEN -> Feather.TRENDING_UP;
            case FLOWTIME -> Feather.WIND;
        });
    }
}
