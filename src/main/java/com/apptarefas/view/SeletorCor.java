package com.apptarefas.view;

import com.apptarefas.service.Cores;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.shape.Circle;
import javafx.scene.paint.Color;

/**
 * Linha "Cor": as 4 bolinhas da paleta + "Padrão do tipo".
 * O valor é o hex escolhido ou null (= padrão do tipo).
 */
public class SeletorCor extends HBox {

    private final ToggleGroup grupo = new ToggleGroup();
    private final ObjectProperty<String> valor = new SimpleObjectProperty<>();
    private final Circle amostraPadrao = new Circle(6);

    public SeletorCor(String inicial, String corPadrao) {
        super(8);
        setAlignment(Pos.CENTER_LEFT);
        getStyleClass().add("seletor-cor");

        ToggleButton padrao = new ToggleButton("Padrão", amostraPadrao);
        padrao.getStyleClass().addAll("chip-opcao", "cor-padrao");
        padrao.setUserData(null);
        padrao.setToggleGroup(grupo);
        padrao.setFocusTraversable(false);
        padrao.setTooltip(new Tooltip("Padrão do tipo"));
        getChildren().add(padrao);
        definirCorPadrao(corPadrao);

        for (Cores.Opcao o : Tema.OPCOES) {
            ToggleButton b = new ToggleButton();
            b.getStyleClass().add("bolinha-cor");
            b.setStyle("-fx-background-color: " + Tema.pastel(o.hex()) + ";");
            b.setUserData(o.hex());
            b.setToggleGroup(grupo);
            b.setFocusTraversable(false);
            b.setTooltip(new Tooltip(o.nome()));
            getChildren().add(b);
        }

        grupo.selectedToggleProperty().addListener((obs, antigo, novo) -> {
            if (novo == null) { // sempre uma opção marcada
                antigo.setSelected(true);
                return;
            }
            valor.set((String) novo.getUserData());
        });
        selecionar(inicial);
    }

    /** Atualiza a amostra do "Padrão" (ex.: quando o tipo muda no Criador rápido). */
    public void definirCorPadrao(String hex) {
        amostraPadrao.setFill(Color.web(Tema.pastel(hex)));
    }

    public void selecionar(String hex) {
        String h = Cores.normalizar(hex);
        grupo.getToggles().stream()
                .filter(t -> h == null ? t.getUserData() == null : t.getUserData() != null
                        && Tema.pastel(h).equals(Tema.pastel((String) t.getUserData())))
                .findFirst()
                .ifPresentOrElse(t -> t.setSelected(true), () -> grupo.getToggles().get(0).setSelected(true));
        valor.set(h != null && grupo.getSelectedToggle().getUserData() != null ? h : null);
    }

    public String getValor() { return valor.get(); }
    public ObjectProperty<String> valorProperty() { return valor; }
}
