package es.sanalberto.frank.billar;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.stage.Screen;
import javafx.stage.Stage;
import org.jbox2d.common.Vec2;

import static es.sanalberto.frank.billar.BillarConfig.*;

/**
 * Aplicación principal JavaFX: gestiona la ventana, el bucle de juego y coordina los módulos.
 */
public class BillarApp extends Application {

    private Canvas canvas;
    private AnimationTimer gameLoop;
    private long lastFrameTime = -1;
    private double accumulator = 0.0;

    private GameState state;
    private InputController input;
    private PhysicsEngine physics;
    private BotAI bot;
    private VisualEffects effects;
    private TableRenderer tableRenderer;
    private AimRenderer aimRenderer;
    private BallRenderer ballRenderer;
    private HudRenderer hudRenderer;

    @Override
    public void start(Stage stage) {
        canvas = new Canvas(VIEW_W, VIEW_H);

        state = new GameState();
        input = new InputController(state);
        physics = new PhysicsEngine(state, input);
        bot = new BotAI(state, input);
        effects = new VisualEffects(state);
        tableRenderer = new TableRenderer(state);
        aimRenderer = new AimRenderer(state, input);
        ballRenderer = new BallRenderer(state);
        hudRenderer = new HudRenderer(state, input, physics);

        input.setupMouse(canvas);
        physics.initPhysics();

        gameLoop = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastFrameTime < 0) {
                    lastFrameTime = now;
                    return;
                }

                double elapsed = (now - lastFrameTime) / 1_000_000_000.0;
                lastFrameTime = now;

                if (elapsed > 0.05) {
                    elapsed = 0.05;
                }

                accumulator += elapsed;

                while (accumulator >= PHYSICS_STEP) {
                    physics.stepPhysics();
                    accumulator -= PHYSICS_STEP;
                }

                effects.updateImpactEffects(elapsed);
                effects.updateSinkEffects(elapsed);
                bot.updateBot(elapsed);
                draw();
            }
        };

        StackPane root = new StackPane(canvas);
        root.setStyle("-fx-background-color: #0a0a0a;");
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, screen.getWidth(), screen.getHeight());

        // El lienzo ocupa toda la ventana: la mesa se escala centrada
        scene.widthProperty().addListener((obs, oldValue, newValue) -> fitCanvas(scene));
        scene.heightProperty().addListener((obs, oldValue, newValue) -> fitCanvas(scene));
        fitCanvas(scene);

        // Tecla 'R' reinicia la partida, F11 alterna pantalla completa
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.R) {
                physics.resetGame();
            } else if (e.getCode() == KeyCode.F11) {
                stage.setFullScreen(!stage.isFullScreen());
            }
        });

        Scene startScene = LoadingScreen.createScene(
                Screen.getPrimary().getVisualBounds().getWidth(),
                Screen.getPrimary().getVisualBounds().getHeight(),
                vsBot -> {
                    startMatch(vsBot);
                    stage.setScene(scene);
                    stage.setFullScreen(true);
                    Platform.runLater(() -> stage.setFullScreen(true));
                });

        stage.setTitle("Billar - Superbolado (DAM 1)");
        stage.setFullScreenExitHint("Pulsa ESC para salir de pantalla completa");
        stage.setScene(startScene);
        stage.setResizable(true);
        stage.show();
        stage.setFullScreen(true);
    }

    /**
     * Arranca una partida nueva en el modo elegido en el menu.
     *
     * @param vsBot true para jugar contra el bot, false para practicar solo
     */
    private void startMatch(boolean vsBot) {
        state.botMode = vsBot;
        state.botTurn = false;
        state.botDelay = -1.0;
        state.shotInProgress = false;
        physics.resetGame();

        if (gameLoop != null) {
            gameLoop.start();
        }
        lastFrameTime = -1;
    }

    /** Ajusta las dimensiones del lienzo al tamaño actual de la ventana. */
    private void fitCanvas(Scene scene) {
        double width = Math.max(1.0, scene.getWidth());
        double height = Math.max(1.0, scene.getHeight());

        if (Math.abs(canvas.getWidth() - width) > 0.5
                || Math.abs(canvas.getHeight() - height) > 0.5) {
            canvas.setWidth(width);
            canvas.setHeight(height);
            lastFrameTime = -1;
        }
    }

    /** Dibuja un frame completo escalando la mesa centrada y superponiendo bolas, taco y HUD. */
    private void draw() {
        GraphicsContext g = canvas.getGraphicsContext2D();

        // Escalado uniforme de la mesa al tamano de la ventana (pantalla completa)
        state.viewScale = Math.min(canvas.getWidth() / VIEW_W, canvas.getHeight() / VIEW_H);
        if (state.viewScale <= 0.0001) {
            state.viewScale = 1.0;
        }
        state.viewOffsetX = (canvas.getWidth() - VIEW_W * state.viewScale) / 2.0;
        state.viewOffsetY = (canvas.getHeight() - VIEW_H * state.viewScale) / 2.0;

        // Relleno de toda la pantalla con el mismo degradado del marco:
        // asi no quedan franjas oscuras arriba ni abajo.
        g.setTransform(1, 0, 0, 1, 0, 0);
        g.setFill(new LinearGradient(0, state.viewOffsetY, 0, state.viewOffsetY + VIEW_H * state.viewScale,
                false, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.web("#4a4a4f")),
                new Stop(0.5, Color.web("#39393d")),
                new Stop(1.0, Color.web("#2a2a2e"))));
        g.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        g.setTransform(state.viewScale, 0, 0, state.viewScale, state.viewOffsetX, state.viewOffsetY);

        tableRenderer.drawTable(g);

        // Linea de tiro y taco solo cuando las bolas estan quietas y es tu turno
        if (!input.ballsMoving() && state.restartTimer < 0 && !(state.botMode && state.botTurn)) {
            Vec2 currentDir = input.isCharging() ? input.getAimDir() : input.computeAimDirection();
            aimRenderer.drawCueStick(g, currentDir);
            aimRenderer.drawAimLine(g, currentDir);
        }

        ballRenderer.drawBalls(g);
        effects.drawImpactEffects(g);
        effects.drawSinkEffects(g);
        hudRenderer.drawPowerBar(g);
        hudRenderer.drawHUD(g);

        if (state.restartTimer > 0) {
            hudRenderer.drawVictoryBanner(g);
        }

        g.setTransform(1, 0, 0, 1, 0, 0);
    }
}
