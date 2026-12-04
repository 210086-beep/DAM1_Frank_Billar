package es.sanalberto.frank.billar;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.util.Duration;

/**
 * Pantalla de inicio: barra de carga y, al terminar, menu animado con los dos
 * modos de juego (practicar solo o contra el bot).
 */
public final class LoadingScreen {

    private static final String OPTION_STYLE =
            "-fx-background-color: linear-gradient(to bottom, rgba(255,255,255,0.10), rgba(255,255,255,0.03));"
                    + "-fx-border-color: rgba(241,196,15,0.55);"
                    + "-fx-border-width: 2;"
                    + "-fx-border-radius: 12;"
                    + "-fx-background-radius: 12;";

    private static final String OPTION_HOVER_STYLE =
            "-fx-background-color: linear-gradient(to bottom, rgba(241,196,15,0.30), rgba(241,196,15,0.10));"
                    + "-fx-border-color: #ffe680;"
                    + "-fx-border-width: 2;"
                    + "-fx-border-radius: 12;"
                    + "-fx-background-radius: 12;"
                    + "-fx-effect: dropshadow(gaussian, rgba(241,196,15,0.45), 18, 0.30, 0, 0);";

    private static final String OPTION_TITLE_STYLE = "-fx-text-fill: #ffffff;";
    private static final String OPTION_DETAIL_STYLE = "-fx-text-fill: #9fb3a8;";

    private LoadingScreen() {
    }

    /**
     * Crea la pantalla de carga con menu.
     *
     * @param width  ancho inicial de la escena
     * @param height alto inicial de la escena
     * @param onStart se invoca con true para jugar contra el bot y false para practicar solo
     */
    public static Scene createScene(double width, double height, Consumer<Boolean> onStart) {
        StackPane root = new StackPane();
        root.setStyle("-fx-background-color: #07160f;");

        Canvas background = new Canvas(width, height);
        drawFelt(background);

        Label title = new Label("BILLAR");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 64));
        title.setStyle("-fx-text-fill: #f1c40f;"
                + "-fx-effect: dropshadow(gaussian, rgba(255,214,64,0.55), 26, 0.35, 0, 0);");

        Label subtitle = new Label("SUPERBOLADO   -   DAM 1");
        subtitle.setFont(Font.font("Segoe UI", FontWeight.NORMAL, 13));
        subtitle.setStyle("-fx-text-fill: #a9c4b4;");

        ProgressBar progress = new ProgressBar(0);
        progress.setPrefWidth(360);
        progress.setPrefHeight(12);
        progress.setStyle("-fx-accent: #f1c40f;"
                + "-fx-control-inner-background: rgba(255,255,255,0.12);");

        Label status = new Label("Cargando... 0%");
        status.setFont(Font.font("Segoe UI", FontWeight.BOLD, 12));
        status.setStyle("-fx-text-fill: #cfd8d3;");

        VBox loading = new VBox(10, progress, status);
        loading.setAlignment(Pos.CENTER);

        Label menuTitle = new Label("ELIGE MODO DE JUEGO");
        menuTitle.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
        menuTitle.setStyle("-fx-text-fill: #cfd8d3;");

        StackPane soloOption = option("JUGAR SOLO", "Mesa libre para practicar");
        StackPane botOption = option("VS BOT", "Partida por turnos contra la maquina");

        Label hint = new Label("Pulsa 1 o 2, o haz clic en una opcion");
        hint.setFont(Font.font("Segoe UI", FontWeight.NORMAL, 11));
        hint.setStyle("-fx-text-fill: #7f9a8c;");

        VBox menu = new VBox(10, menuTitle, soloOption, botOption, hint);
        menu.setAlignment(Pos.CENTER);
        menu.setOpacity(0);
        menu.setVisible(false);

        // Solo se puede arrancar una partida por pantalla de menu
        AtomicBoolean launched = new AtomicBoolean(false);

        soloOption.setOnMouseClicked(event -> {
            if (launched.compareAndSet(false, true)) {
                menu.setDisable(true);
                onStart.accept(Boolean.FALSE);
            }
        });

        botOption.setOnMouseClicked(event -> {
            if (launched.compareAndSet(false, true)) {
                menu.setDisable(true);
                onStart.accept(Boolean.TRUE);
            }
        });

        StackPane choices = new StackPane(loading, menu);
        choices.setMinHeight(240);

        VBox content = new VBox(14, title, subtitle, choices);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(28));

        root.getChildren().addAll(background, content);

        Scene scene = new Scene(root, width, height);

        background.widthProperty().bind(scene.widthProperty());
        background.heightProperty().bind(scene.heightProperty());
        scene.widthProperty().addListener((obs, oldValue, newValue) -> drawFelt(background));
        scene.heightProperty().addListener((obs, oldValue, newValue) -> drawFelt(background));

        // Brillo suave y continuo del titulo
        FadeTransition titleGlow = new FadeTransition(Duration.seconds(2.6), title);
        titleGlow.setFromValue(1.0);
        titleGlow.setToValue(0.72);
        titleGlow.setAutoReverse(true);
        titleGlow.setCycleCount(Animation.INDEFINITE);
        titleGlow.play();

        // Carga simulada: la barra se llena en 1,1 s y entonces aparece el menu
        Timeline timeline = new Timeline();
        timeline.getKeyFrames().add(new KeyFrame(Duration.millis(1100),
                new KeyValue(progress.progressProperty(), 1.0)));

        timeline.currentTimeProperty().addListener((obs, oldTime, newTime) ->
                status.setText("Cargando... " + Math.round(progress.getProgress() * 100) + "%"));

        timeline.setOnFinished(event -> {
            FadeTransition fadeOut = new FadeTransition(Duration.millis(220), loading);
            fadeOut.setToValue(0);
            fadeOut.setOnFinished(done -> {
                loading.setVisible(false);
                menu.setVisible(true);

                FadeTransition fadeIn = new FadeTransition(Duration.millis(320), menu);
                fadeIn.setFromValue(0);
                fadeIn.setToValue(1);

                TranslateTransition slideIn = new TranslateTransition(Duration.millis(320), menu);
                slideIn.setFromY(18);
                slideIn.setToY(0);

                new ParallelTransition(fadeIn, slideIn).play();

                // El aviso parpadea despacio
                FadeTransition hintBlink = new FadeTransition(Duration.seconds(1.4), hint);
                hintBlink.setFromValue(1.0);
                hintBlink.setToValue(0.35);
                hintBlink.setAutoReverse(true);
                hintBlink.setCycleCount(Animation.INDEFINITE);
                hintBlink.play();
            });
            fadeOut.play();
        });

        timeline.play();

        scene.setOnKeyPressed(event -> {
            if (!menu.isVisible()) {
                return;
            }

            if (event.getCode() == KeyCode.DIGIT1 || event.getCode() == KeyCode.NUMPAD1) {
                if (launched.compareAndSet(false, true)) {
                    menu.setDisable(true);
                    onStart.accept(Boolean.FALSE);
                }
            } else if (event.getCode() == KeyCode.DIGIT2 || event.getCode() == KeyCode.NUMPAD2) {
                if (launched.compareAndSet(false, true)) {
                    menu.setDisable(true);
                    onStart.accept(Boolean.TRUE);
                }
            }
        });

        return scene;
    }

    /** Opcion del menu con titulo, subtitulo y animacion al pasar el raton. */
    private static StackPane option(String title, String detail) {
        Label mainLabel = new Label(title);
        mainLabel.setFont(Font.font("Segoe UI", FontWeight.BOLD, 21));
        mainLabel.setStyle(OPTION_TITLE_STYLE);

        Label detailLabel = new Label(detail);
        detailLabel.setFont(Font.font("Segoe UI", FontWeight.NORMAL, 11));
        detailLabel.setStyle(OPTION_DETAIL_STYLE);

        VBox textBox = new VBox(2, mainLabel, detailLabel);
        textBox.setAlignment(Pos.CENTER);
        textBox.setMouseTransparent(true);

        StackPane container = new StackPane(textBox);
        container.setPrefSize(400, 84);
        container.setMaxSize(400, 84);
        container.setStyle(OPTION_STYLE);
        container.setCursor(Cursor.HAND);

        container.setOnMouseEntered(event -> {
            container.setStyle(OPTION_HOVER_STYLE);
            animateScale(container, 1.045);
        });

        container.setOnMouseExited(event -> {
            container.setStyle(OPTION_STYLE);
            animateScale(container, 1.0);
        });

        return container;
    }

    private static void animateScale(StackPane node, double target) {
        ScaleTransition scale = new ScaleTransition(Duration.millis(130), node);
        scale.setToX(target);
        scale.setToY(target);
        scale.play();
    }

    /** Fondo de pano verde con marco de madera y vineteado. */
    private static void drawFelt(Canvas canvas) {
        double w = canvas.getWidth();
        double h = canvas.getHeight();

        if (w <= 0 || h <= 0) {
            return;
        }

        GraphicsContext g = canvas.getGraphicsContext2D();

        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.web("#14523a")),
                new Stop(0.55, Color.web("#0e3d2b")),
                new Stop(1.0, Color.web("#071c12"))));
        g.fillRect(0, 0, w, h);

        g.setFill(new RadialGradient(0, 0, w / 2.0, h / 2.0, Math.max(w, h) * 0.70,
                false, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.TRANSPARENT),
                new Stop(0.70, Color.color(0, 0, 0, 0.22)),
                new Stop(1.0, Color.color(0, 0, 0, 0.70))));
        g.fillRect(0, 0, w, h);

        g.setStroke(Color.web("#5a3a1e"));
        g.setLineWidth(8);
        g.strokeRoundRect(10, 10, w - 20, h - 20, 26, 26);
    }
}
