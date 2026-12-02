package com.apptarefas.view;

import com.apptarefas.model.Lembrete;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Window;
import javafx.util.Duration;

/**
 * "🎉 Sessão concluída!" — pergunta se a tarefa terminou.
 * Sem resposta em 30 s, assume "Depois". No foco livre é só um aviso com OK.
 */
public class FimSessaoDialog extends ModalBase {

    public enum Resposta { CONCLUIR, MAIS_UM, DEPOIS }

    private static final int ESPERA_SEG = 30;

    private final Timeline contagem;
    private final Label rodape = new Label();
    private Resposta resposta = Resposta.DEPOIS;
    private int restante = ESPERA_SEG;

    /** @param tarefa null = foco livre */
    public FimSessaoDialog(Window dono, int minutos, Lembrete tarefa) {
        super(dono, 420);
        caixa.setAlignment(Pos.CENTER);
        caixa.getStyleClass().add("fim-sessao");

        Label titulo = new Label(tarefa != null
                ? "🎉 Sessão concluída! " + minutos + " min de foco"
                : "🎉 " + minutos + " min de foco");
        titulo.getStyleClass().add("fim-titulo");
        titulo.setWrapText(true);
        caixa.getChildren().add(titulo);

        if (tarefa != null) {
            Label pergunta = new Label("Terminou “" + EscolherTarefaDialog.semEmojiInicial(tarefa.getTitulo()) + "”?");
            pergunta.getStyleClass().add("fim-pergunta");
            pergunta.setWrapText(true);

            Button sim = new Button("✅ Sim, concluir");
            sim.getStyleClass().add("accent");
            sim.setDefaultButton(true);
            sim.setOnAction(e -> responder(Resposta.CONCLUIR));
            Button mais = new Button("🔁 Mais um ciclo");
            mais.getStyleClass().add("secundario");
            mais.setOnAction(e -> responder(Resposta.MAIS_UM));
            Button depois = new Button("Depois");
            depois.getStyleClass().add("secundario");
            depois.setCancelButton(true);
            depois.setOnAction(e -> responder(Resposta.DEPOIS));
            for (Button b : new Button[]{sim, mais, depois}) {
                b.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(b, Priority.ALWAYS);
            }
            HBox botoes = new HBox(8, sim, mais, depois);
            caixa.getChildren().addAll(pergunta, botoes);
        } else {
            Label texto = new Label("Bom trabalho! Faça uma pausa.");
            texto.getStyleClass().add("fim-pergunta");
            Button ok = new Button("OK");
            ok.getStyleClass().add("accent");
            ok.setDefaultButton(true);
            ok.setCancelButton(true);
            ok.setPrefWidth(120);
            ok.setOnAction(e -> responder(Resposta.DEPOIS));
            caixa.getChildren().addAll(texto, ok);
        }

        rodape.getStyleClass().add("fim-contagem");
        Region respiro = new Region();
        respiro.setMinHeight(2);
        caixa.getChildren().addAll(respiro, rodape);
        atualizarRodape(tarefa != null);

        boolean comTarefa = tarefa != null;
        contagem = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            restante--;
            atualizarRodape(comTarefa);
            if (restante <= 0) responder(Resposta.DEPOIS);
        }));
        contagem.setCycleCount(Animation.INDEFINITE);
        stage.setOnHidden(e -> contagem.stop());
    }

    /** Abre e espera a resposta (ou os 30 s). */
    public Resposta mostrar() {
        contagem.play();
        stage.showAndWait();
        return resposta;
    }

    private void atualizarRodape(boolean comTarefa) {
        rodape.setText(comTarefa
                ? "Sem resposta, fica para depois em " + restante + " s"
                : "Fecha sozinho em " + restante + " s");
    }

    private void responder(Resposta r) {
        contagem.stop();
        resposta = r;
        fechar();
    }
}
