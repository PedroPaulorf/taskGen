package com.apptarefas.view;

import com.apptarefas.model.Tecnica;
import com.apptarefas.service.SessaoService;
import javafx.animation.Interpolator;
import javafx.animation.TranslateTransition;
import javafx.beans.property.ObjectProperty;
import javafx.beans.value.ObservableIntegerValue;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;

import java.time.LocalDate;
import java.util.function.Consumer;

/** Três cards de técnica; o card da técnica em uso fica destacado. */
public class TecnicasTab extends Tab {

    private static final PseudoClass ATIVO = PseudoClass.getPseudoClass("ativo");

    private final SessaoService sessoes;

    /** @param aoUsar chamado no botão "Usar" (abre o modal "Escolher tarefa") */
    public TecnicasTab(ObjectProperty<Tecnica> atual, ObservableIntegerValue streakKaizen, SessaoService sessoes,
                       Consumer<Tecnica> aoUsar) {
        super("Técnicas");
        this.sessoes = sessoes;
        setClosable(false);

        HBox cards = new HBox(24);
        cards.setAlignment(Pos.CENTER);
        for (Tecnica t : Tecnica.values()) {
            cards.getChildren().add(criarCard(t, atual, streakKaizen, aoUsar));
        }

        VBox root = new VBox(cards);
        root.setAlignment(Pos.CENTER);
        root.getStyleClass().add("conteudo");
        setContent(root);
    }

    private VBox criarCard(Tecnica t, ObjectProperty<Tecnica> atual, ObservableIntegerValue streak,
                           Consumer<Tecnica> aoUsar) {
        Label emoji = new Label(t.getEmoji());
        emoji.getStyleClass().add("card-emoji");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox topo = new HBox(emoji, espaco);
        topo.setAlignment(Pos.CENTER_LEFT);
        if (t == Tecnica.KAIZEN) {
            Label selo = new Label();
            selo.getStyleClass().add("selo");
            Runnable texto = () -> selo.setText("🔥 " + streak.get() + (streak.get() == 1 ? " dia" : " dias"));
            streak.addListener(o -> texto.run());
            texto.run();
            topo.getChildren().add(selo);
        }

        Label nome = new Label(t.getNome());
        nome.getStyleClass().add("card-nome");
        Label resumo = new Label(t.getResumo());
        resumo.setWrapText(true);
        resumo.getStyleClass().add("card-descricao");

        Text idealRotulo = new Text("Ideal para: ");
        idealRotulo.getStyleClass().add("ideal-rotulo");
        Text idealValor = new Text(t.getIdealPara());
        idealValor.getStyleClass().add("ideal-valor");
        TextFlow ideal = new TextFlow(idealRotulo, idealValor);
        ideal.getStyleClass().add("ideal-para");

        Label hoje = new Label();
        hoje.getStyleClass().add("card-hoje");
        Runnable textoHoje = () -> {
            int n = sessoes.sessoesDoDia(t, LocalDate.now());
            int min = sessoes.minutosDoDia(t, LocalDate.now());
            hoje.setText("Hoje: " + n + (n == 1 ? " sessão" : " sessões") + " · " + min + " min");
        };
        sessoes.aoMudar(textoHoje);
        textoHoje.run();

        Region respiro = new Region();
        VBox.setVgrow(respiro, Priority.ALWAYS);

        Button usar = new Button("Usar");
        usar.setMaxWidth(Double.MAX_VALUE);
        usar.getStyleClass().add("botao-grande");
        usar.setOnAction(e -> aoUsar.accept(t));

        VBox card = new VBox(10, topo, nome, resumo, hoje, respiro, ideal, usar);
        VBox.setMargin(ideal, new javafx.geometry.Insets(14, 0, 8, 0));
        card.getStyleClass().add("card");
        card.setPrefSize(400, 340);
        card.setMinWidth(220);
        HBox.setHgrow(card, Priority.ALWAYS);

        Runnable estado = () -> {
            boolean ativo = atual.get() == t;
            card.pseudoClassStateChanged(ATIVO, ativo);
            usar.getStyleClass().removeAll("accent", "secundario");
            usar.getStyleClass().add(ativo ? "accent" : "secundario");
        };
        atual.addListener(o -> estado.run());
        estado.run();

        // hover: o card sobe 2px
        TranslateTransition sobe = new TranslateTransition(Duration.millis(140), card);
        sobe.setInterpolator(Interpolator.EASE_OUT);
        card.hoverProperty().addListener((o, a, hover) -> {
            sobe.stop();
            sobe.setToY(hover ? -2 : 0);
            sobe.play();
        });
        return card;
    }
}
