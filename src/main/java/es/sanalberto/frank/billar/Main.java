package es.sanalberto.frank.billar;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.VPos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.ArcType;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import javafx.stage.Screen;

import org.jbox2d.callbacks.ContactImpulse;
import org.jbox2d.callbacks.ContactListener;
import org.jbox2d.collision.Manifold;
import org.jbox2d.collision.shapes.CircleShape;
import org.jbox2d.collision.shapes.PolygonShape;
import org.jbox2d.common.Vec2;
import org.jbox2d.dynamics.Body;
import org.jbox2d.dynamics.BodyDef;
import org.jbox2d.dynamics.BodyType;
import org.jbox2d.dynamics.Fixture;
import org.jbox2d.dynamics.FixtureDef;
import org.jbox2d.dynamics.World;
import org.jbox2d.dynamics.contacts.Contact;

/**
 * Punto de entrada del juego de billar "Superbolado".
 *
 * <p>MAPA DE MÓDULOS PARA FUTURA DIVISIÓN EN FICHEROS INDEPENDIENTES:
 * <ul>
 *   <li>{@code BillarConfig.java}: constantes de escala, mesa y parámetros físicos.</li>
 *   <li>{@code BillarApp.java}: ciclo de vida JavaFX, escena y bucle {@code AnimationTimer}.</li>
 *   <li>{@code InputController.java}: control de ratón, apuntado y carga de potencia.</li>
 *   <li>{@code PhysicsEngine.java}: mundo Box2D, bandas, colisiones, rodadura y troneras.</li>
 *   <li>{@code MatchManager.java}: estado de partida, conteo de bolas y reinicio automático.</li>
 *   <li>{@code BotAI.java}: gestión de turnos de la máquina y cálculo de bola fantasma.</li>
 *   <li>{@code VisualEffects.java}: ciclo de vida de {@code ImpactEffect} y {@code SinkEffect}.</li>
 *   <li>{@code TableRenderer.java}: renderizado de mesa, paño, gomas, miras y troneras.</li>
 *   <li>{@code AimRenderer.java}: taco, raycasting de puntería y líneas de salida.</li>
 *   <li>{@code BallRenderer.java}: dibujado 3D de las bolas con gradiente y numeración.</li>
 *   <li>{@code HudRenderer.java}: barra de potencia, HUD superior y banner de victoria.</li>
 *   <li>{@code WallData.java / Ball.java}: modelos de datos compartidos entre física y vista.</li>
 *   <li>{@code SoundEffects.java}: síntesis procedural de audio (clack y tronera).</li>
 * </ul>
 */
public class Main {

    public static void main(String[] args) {
        Application.launch(BillarApp.class, args);
    }

    public static class BillarApp extends Application {

        // =========================================================================
        // MÓDULO 1: CONSTANTES Y ESTADO GLOBAL (Futuro fichero: BillarConfig.java)
        // =========================================================================

        // --- Parámetros de mesa y escala visual (compartidos por Física y Render) ---
        // Escala: 1 metro = 300 píxeles
        private static final double SCALE = 300.0;

        // Margen visual de la mesa
        private static final double OFFSET_X = 40.0;
        private static final double OFFSET_Y = 40.0;

        // Dimensiones mesa en metros (reglamentaria 8 pies)
        private static final double TABLE_W = 2.4;
        private static final double TABLE_H = 1.2;

        // Radio de bola en metros
        private static final double BALL_R = 0.045;

        // --- Parámetros del motor físico (futuro PhysicsEngine.java) ---
        // Paso de física fijo (120 Hz para máxima precisión en choques)
        private static final double PHYSICS_STEP = 1.0 / 120.0;

        // Coeficiente de restitución (elasticidad casi perfecta entre bolas de resina fenólica)
        private static final float BALL_BALL_RESTITUTION = 0.98f;

        // Fricción entre bolas durante el choque (cut-induced throw)
        private static final float BALL_BALL_FRICTION = 0.04f;

        // Deceleración constante por resistencia de rodadura sobre el paño (m/s^2)
        private static final float ROLLING_RESISTANCE = 0.22f;

        // Potencia máxima del golpe
        private static final float MAX_IMPULSE = 6.2f;

        // Radio de detección de troneras
        private static final float POCKET_RADIUS = (float) (BALL_R * 1.95);

        // --- Estado del mundo físico y entidades (futuro PhysicsEngine.java) ---
        private World world;
        private Body bolaBlanca;
        private final List<Ball> balls = new ArrayList<>();

        // --- Listas de efectos visuales activos (futuro VisualEffects.java) ---
        private final List<ImpactEffect> impactEffects = new ArrayList<>();

        // --- Estado de JavaFX y bucle principal (futuro BillarApp.java) ---
        private Canvas canvas;

        // --- Estado de entrada del ratón y disparo (futuro InputController.java) ---
        private float mouseX = 0f;
        private float mouseY = 0f;

        private long lastFrameTime = -1;
        private AnimationTimer gameLoop;
        private double accumulator = 0.0;

        private boolean charging = false;
        private float power = 0f;
        private double dragStartScreenY = 0;

        private Vec2 aimDir = new Vec2(1, 0);

        // --- Geometría de troneras (futuro PhysicsEngine / TableRenderer) ---
        private Vec2[] pockets;

        // Control de reinicio automático
        private double restartTimer = -1.0;
        private static final double RESTART_DELAY = 2.5;

        // --- Viewport y escalado proporcional de pantalla (futuro TableRenderer.java) ---
        // Resolucion logica de la mesa: se escala a la ventana sin deformarse
        private static final double VIEW_W = TABLE_W * SCALE + OFFSET_X * 2 + 80;
        private static final double VIEW_H = TABLE_H * SCALE + OFFSET_Y * 2;

        // Escalado de la mesa al tamano de la ventana (pantalla completa)
        private double viewScale = 1.0;
        private double viewOffsetX = 0.0;
        private double viewOffsetY = 0.0;

        // --- Modo de juego y turnos (futuro BotAI.java / MatchManager.java) ---
        private boolean botMode = false;
        private boolean botTurn = false;
        private double botDelay = -1.0;
        private boolean shotInProgress = false;

        // Bolas cayendo en la tronera (futuro VisualEffects.java)
        private final List<SinkEffect> sinkEffects = new ArrayList<>();

        // Radio de captura de cada tronera (esquinas / laterales)
        private float[] pocketRadius;
        private LinearGradient frameGradient;

        // =========================================================================
        // MÓDULO 2: CICLO DE VIDA JAVAFX Y BUCLE PRINCIPAL (Futuro: BillarApp.java)
        // =========================================================================

        @Override
        public void start(Stage stage) {
            canvas = new Canvas(VIEW_W, VIEW_H);

            setupMouse();
            initPhysics();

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
                        world.step((float) PHYSICS_STEP, 10, 8);
                        applyRealisticRollingResistance();
                        separateOverlaps();
                        handlePockets();
                        checkAutoRestart(PHYSICS_STEP);
                        accumulator -= PHYSICS_STEP;
                    }

                    updateImpactEffects(elapsed);
                    updateSinkEffects(elapsed);
                    updateBot(elapsed);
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
                    resetGame();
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
            botMode = vsBot;
            botTurn = false;
            botDelay = -1.0;
            shotInProgress = false;
            resetGame();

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

        // =========================================================================
        // MÓDULO 3: ENTRADA DE RATÓN Y DISPARO (Futuro fichero: InputController.java)
        // Al extraer este módulo necesitará acceso a: bolaBlanca, balls, viewScale/Offsets y SoundEffects.
        // =========================================================================

        /** Registra los manejadores de eventos de ratón sobre el lienzo. */
        private void setupMouse() {
            canvas.setOnMousePressed(this::press);
            canvas.setOnMouseDragged(this::drag);
            canvas.setOnMouseReleased(this::release);
            canvas.setOnMouseMoved(this::move);
            canvas.setOnMouseExited(e -> {
                charging = false;
                power = 0f;
            });
        }

        private void move(MouseEvent e) {
            updateMouse(e);
        }

        /** Inicia la carga de potencia del tiro si es el turno del jugador y las bolas están quietas. */
        private void press(MouseEvent e) {
            if (botMode && botTurn) return;
            if (ballsMoving() || restartTimer > 0) return;

            updateMouse(e);

            charging = true;
            dragStartScreenY = e.getY();
            power = 0f;

            aimDir = computeAimDirection();
        }

        /** Actualiza el porcentaje de potencia [0..1] según el arrastre vertical hacia abajo. */
        private void drag(MouseEvent e) {
            updateMouse(e);

            if (!charging) return;

            double dy = (e.getY() - dragStartScreenY) / Math.max(0.0001, viewScale);
            power = (float) Math.max(0.0, Math.min(dy / 180.0, 1.0));
        }

        /** Libera el taco y aplica el impulso lineal a la bola blanca si supera el umbral mínimo. */
        private void release(MouseEvent e) {
            updateMouse(e);

            if (!charging) return;

            charging = false;

            if (ballsMoving() || restartTimer > 0 || (botMode && botTurn)) {
                power = 0f;
                return;
            }

            if (power > 0.03f && bolaBlanca != null) {
                Vec2 impulse = new Vec2(
                        aimDir.x * power * MAX_IMPULSE,
                        aimDir.y * power * MAX_IMPULSE
                );

                bolaBlanca.setAwake(true);
                bolaBlanca.applyLinearImpulse(impulse, bolaBlanca.getWorldCenter());
                SoundEffects.playBallCollision(power);
                shotInProgress = true;
            }

            power = 0f;
        }

        /** Convierte la posición del ratón en pantalla a coordenadas lógicas de la mesa (metros). */
        private void updateMouse(MouseEvent e) {
            // Deshace el escalado de pantalla completa para trabajar en unidades de mesa
            double localX = (e.getX() - viewOffsetX) / viewScale;
            double localY = (e.getY() - viewOffsetY) / viewScale;

            mouseX = (float) ((localX - OFFSET_X) / SCALE);
            mouseY = (float) ((localY - OFFSET_Y) / SCALE);
        }

        /** Calcula el vector unitario desde la bola blanca hacia el puntero del ratón. */
        private Vec2 computeAimDirection() {
            if (bolaBlanca == null) return new Vec2(1, 0);

            Vec2 pos = bolaBlanca.getPosition();

            float dx = mouseX - pos.x;
            float dy = mouseY - pos.y;

            float len = (float) Math.hypot(dx, dy);

            if (len < 0.001f) {
                return new Vec2(1, 0);
            }

            return new Vec2(dx / len, dy / len);
        }

        /** Indica si alguna bola mantiene velocidad lineal apreciable sobre el paño. */
        private boolean ballsMoving() {
            for (Ball ball : balls) {
                Vec2 v = ball.body.getLinearVelocity();
                if (v.lengthSquared() > 0.0002f) {
                    return true;
                }
            }
            return false;
        }

        // =========================================================================
        // MÓDULO 4: MOTOR DE FÍSICA, COLISIONES Y TRONERAS (Futuro: PhysicsEngine.java)
        // Encapsula el mundo JBox2D, creación de bandas/bolas, contacto personalizado y troneras.
        // =========================================================================

        /** Inicializa el mundo Box2D sin gravedad, las troneras, las bandas y el triángulo de bolas. */
        private void initPhysics() {
            world = new World(new Vec2(0, 0));

            setupCollisionListener();

            // Troneras en el borde real de la mesa: cuatro esquinas y dos laterales
            pockets = new Vec2[]{
                    new Vec2(0f, 0f),
                    new Vec2((float) TABLE_W / 2f, 0f),
                    new Vec2((float) TABLE_W, 0f),
                    new Vec2(0f, (float) TABLE_H),
                    new Vec2((float) TABLE_W / 2f, (float) TABLE_H),
                    new Vec2((float) TABLE_W, (float) TABLE_H)
            };

            // Boca de esquina algo mas generosa que la de los laterales
            pocketRadius = new float[]{
                    0.105f, 0.105f, 0.105f,
                    0.105f, 0.105f, 0.105f
            };

            createWalls();
            createBalls();
        }

        /**
         * Listener de contactos con fisica mejorada:
         * 1) Bola-bola: impulso elastico con restitucion dependiente de la velocidad,
         *    friccion tangencial limitada por Coulomb (throw) y transferencia de giro.
         * 2) Bola-banda: restitucion segun la fuerza del golpe, friccion alta y
         *    transferencia de velocidad tangencial a efecto (english).
         */
        private void setupCollisionListener() {
            world.setContactListener(new ContactListener() {
                @Override
                public void beginContact(Contact contact) {
                }

                @Override
                public void endContact(Contact contact) {
                }

                @Override
                public void preSolve(Contact contact, Manifold oldManifold) {
                    Fixture fA = contact.getFixtureA();
                    Fixture fB = contact.getFixtureB();
                    Body bA = fA.getBody();
                    Body bB = fB.getBody();

                    boolean aIsBall = bA.getUserData() instanceof Ball;
                    boolean bIsBall = bB.getUserData() instanceof Ball;

                    if (aIsBall && bIsBall) {
                        contact.setEnabled(false);
                        resolveBallBall(bA, bB);
                        return;
                    }

                    if (aIsBall || bIsBall) {
                        Body ballBody = aIsBall ? bA : bB;
                        Object other = aIsBall ? bB.getUserData() : bA.getUserData();

                        if (other instanceof WallData) {
                            WallData wall = (WallData) other;
                            float vn = Vec2.dot(ballBody.getLinearVelocity(), wall.normal);
                            float speed = Math.abs(vn);

                            // La goma devuelve menos energia en golpes suaves
                            contact.setRestitution(speed > 1.5f ? 0.80f : (speed > 0.4f ? 0.74f : 0.62f));
                            contact.setFriction(0.28f);
                        }
                    }
                }

                @Override
                public void postSolve(Contact contact, ContactImpulse impulse) {
                    Fixture fA = contact.getFixtureA();
                    Fixture fB = contact.getFixtureB();
                    Body bA = fA.getBody();
                    Body bB = fB.getBody();

                    boolean aIsBall = bA.getUserData() instanceof Ball;
                    boolean bIsBall = bB.getUserData() instanceof Ball;

                    if (aIsBall == bIsBall) {
                        return;
                    }

                    Body ballBody = aIsBall ? bA : bB;
                    Object other = aIsBall ? bB.getUserData() : bA.getUserData();

                    if (other instanceof WallData) {
                        WallData wall = (WallData) other;
                        Vec2 tangent = new Vec2(-wall.normal.y, wall.normal.x);
                        float vt = Vec2.dot(ballBody.getLinearVelocity(), tangent);

                        // La banda "muerde" la bola: parte del deslizamiento se vuelve giro
                        ballBody.setAngularVelocity(
                                ballBody.getAngularVelocity() - vt / (float) BALL_R * 0.55f);
                    }
                }
            });
        }

        /**
         * Resuelve un choque entre dos bolas aplicando impulso normal con restitucion
         * realista y friccion tangencial (efecto de arrastre).
         */
        private void resolveBallBall(Body bA, Body bB) {
            Vec2 posA = bA.getPosition();
            Vec2 posB = bB.getPosition();
            Vec2 delta = posB.sub(posA);
            float dist = delta.length();
            if (dist < 1e-5f) return;

            Vec2 normal = new Vec2(delta.x / dist, delta.y / dist);
            Vec2 vA = bA.getLinearVelocity();
            Vec2 vB = bB.getLinearVelocity();
            Vec2 vRel = vB.sub(vA);

            float vNorm = Vec2.dot(vRel, normal);
            if (vNorm >= 0f) return;

            float invMassA = 1.0f / bA.getMass();
            float invMassB = 1.0f / bB.getMass();
            float totalInvMass = invMassA + invMassB;
            if (totalInvMass <= 0f) return;

            float approach = -vNorm;
            float restitution = approach > 1.2f ? 0.94f : (approach > 0.3f ? 0.96f : 0.98f);

            float jN = -(1.0f + restitution) * vNorm / totalInvMass;
            Vec2 impulseN = new Vec2(normal.x * jN, normal.y * jN);

            Vec2 tangent = new Vec2(-normal.y, normal.x);
            float wA = bA.getAngularVelocity();
            float wB = bB.getAngularVelocity();
            float vTang = Vec2.dot(vRel, tangent) + (wA + wB) * (float) BALL_R;

            float jT = -vTang / totalInvMass;
            float maxJT = BALL_BALL_FRICTION * jN;
            if (jT > maxJT) jT = maxJT;
            else if (jT < -maxJT) jT = -maxJT;

            Vec2 impulseT = new Vec2(tangent.x * jT, tangent.y * jT);
            Vec2 totalImpulse = impulseN.add(impulseT);

            bA.setLinearVelocity(vA.sub(new Vec2(totalImpulse.x * invMassA, totalImpulse.y * invMassA)));
            bB.setLinearVelocity(vB.add(new Vec2(totalImpulse.x * invMassB, totalImpulse.y * invMassB)));

            // Momento de inercia de una esfera maciza: I = 2/5 * m * r^2
            float iInvA = 1.0f / (0.4f * bA.getMass() * (float) (BALL_R * BALL_R));
            float iInvB = 1.0f / (0.4f * bB.getMass() * (float) (BALL_R * BALL_R));
            bA.setAngularVelocity(wA - jT * (float) BALL_R * iInvA);
            bB.setAngularVelocity(wB - jT * (float) BALL_R * iInvB);

            if (approach > 0.04f) {
                SoundEffects.playBallCollision(approach / 3.5f);
                double midX = OFFSET_X + (posA.x + posB.x) * 0.5 * SCALE;
                double midY = OFFSET_Y + (posA.y + posB.y) * 0.5 * SCALE;
                addImpactEffect(midX, midY, approach);
            }
        }

        /** Crea las 6 bandas estáticas alrededor de la mesa dejando huecos en las troneras. */
        private void createWalls() {
            float thickness = 0.12f;

            // Las bandas se cortan para dejar libres las bocas de las troneras
            float cornerGap = 0.105f;
            float sideGap = 0.100f;
            float midX = (float) TABLE_W / 2f;

            float halfLeft = (midX - sideGap - cornerGap) / 2f;
            float centerLeft = (cornerGap + midX - sideGap) / 2f;
            float halfRight = ((float) TABLE_W - cornerGap - midX - sideGap) / 2f;
            float centerRight = (midX + sideGap + (float) TABLE_W - cornerGap) / 2f;

            // Banda superior (empuja hacia abajo)
            createStaticBox(centerLeft, -thickness / 2f, halfLeft, thickness / 2f, 0f, 1f);
            createStaticBox(centerRight, -thickness / 2f, halfRight, thickness / 2f, 0f, 1f);

            // Banda inferior (empuja hacia arriba)
            createStaticBox(centerLeft, (float) TABLE_H + thickness / 2f, halfLeft, thickness / 2f, 0f, -1f);
            createStaticBox(centerRight, (float) TABLE_H + thickness / 2f, halfRight, thickness / 2f, 0f, -1f);

            // Bandas izquierda y derecha (sin laterales: las esquinas quedan abiertas)
            float halfSide = ((float) TABLE_H - 2f * cornerGap) / 2f;
            float centerSide = (float) TABLE_H / 2f;

            createStaticBox(-thickness / 2f, centerSide, thickness / 2f, halfSide, 1f, 0f);
            createStaticBox((float) TABLE_W + thickness / 2f, centerSide, thickness / 2f, halfSide, -1f, 0f);
        }

        /** Crea un cuerpo estático rectangular para representar un tramo de banda y su normal. */
        private void createStaticBox(float cx, float cy, float halfWidth, float halfHeight,
                                     float normalX, float normalY) {
            BodyDef def = new BodyDef();
            def.type = BodyType.STATIC;
            def.position.x = cx;
            def.position.y = cy;

            Body body = world.createBody(def);

            PolygonShape shape = new PolygonShape();
            shape.setAsBox(halfWidth, halfHeight);

            FixtureDef fixture = new FixtureDef();
            fixture.shape = shape;
            fixture.friction = 0.28f;
            fixture.restitution = 0.78f;

            body.createFixture(fixture);
            body.setUserData(new WallData(normalX, normalY));
        }

        /**
         * Crea el conjunto reglamentario de bolas:
         * Bola blanca en cabecera y triángulo de 15 bolas perfectamente empaquetadas
         * (sin holguras artificiales) con la bola 8 en el centro de la 3ª fila.
         */
        private void createBalls() {
            bolaBlanca = createBall(0.55f, (float) TABLE_H / 2f, Color.WHITE, true, 0);

            // Colores reglamentarios de bolas de billar pool
            Color[] ballColors = {
                    Color.web("#F1C40F"), // 1 Amarilla
                    Color.web("#2980B9"), // 2 Azul
                    Color.web("#C0392B"), // 3 Roja
                    Color.web("#8E44AD"), // 4 Morada
                    Color.web("#E67E22"), // 5 Naranja
                    Color.web("#27AE60"), // 6 Verde
                    Color.web("#78281F"), // 7 Granate
                    Color.web("#17202A"), // 8 Negra
                    Color.web("#F39C12"), // 9 Rayada Amarilla
                    Color.web("#3498DB"), // 10 Rayada Azul
                    Color.web("#E74C3C"), // 11 Rayada Roja
                    Color.web("#9B59B6"), // 12 Rayada Morada
                    Color.web("#D35400"), // 13 Rayada Naranja
                    Color.web("#2ECC71"), // 14 Rayada Verde
                    Color.web("#922B21")  // 15 Rayada Granate
            };

            // Disposición del triángulo oficial (8 en el centro, esquinas mixtas)
            int[][] rackSetup = {
                    {1},
                    {2, 9},
                    {3, 8, 10},
                    {11, 4, 12, 5},
                    {13, 6, 14, 7, 15}
            };

            float startX = 1.65f;
            // Distancia entre centros para que las bolas se toquen de verdad en el triángulo
            float spacing = (float) (BALL_R * 2.0015);

            for (int row = 0; row < rackSetup.length; row++) {
                int[] ballsInRow = rackSetup[row];
                for (int i = 0; i < ballsInRow.length; i++) {
                    int ballNum = ballsInRow[i];
                    float x = (float) (startX + row * spacing * Math.sqrt(3.0) / 2.0);
                    float y = (float) (TABLE_H / 2.0 + (i - row / 2.0) * spacing);

                    createBall(x, y, ballColors[ballNum - 1], false, ballNum);
                }
            }
        }

        /** Crea una bola dinámica en JBox2D con detección continua (bullet) y la registra en {@code balls}. */
        private Body createBall(float x, float y, Color color, boolean cue, int number) {
            BodyDef def = new BodyDef();
            def.type = BodyType.DYNAMIC;
            def.position.x = x;
            def.position.y = y;

            Body body = world.createBody(def);
            body.setBullet(true);

            CircleShape shape = new CircleShape();
            shape.m_radius = (float) BALL_R;

            FixtureDef fixture = new FixtureDef();
            fixture.shape = shape;
            fixture.density = 80f;
            fixture.friction = BALL_BALL_FRICTION;
            fixture.restitution = BALL_BALL_RESTITUTION;

            body.createFixture(fixture);

            // Damping suave; la deceleración física principal la aplica ROLLING_RESISTANCE
            body.setLinearDamping(0.18f);
            body.setAngularDamping(0.40f);

            Ball ball = new Ball(body, color, cue, number);
            body.setUserData(ball);
            balls.add(ball);

            return body;
        }

        /**
         * Aplica la deceleración constante por resistencia de rodadura sobre el paño
         * de billar y detiene las bolas limpiamente sin deslizamientos residuales infinitos.
         */
        private void applyRealisticRollingResistance() {
            float decel = ROLLING_RESISTANCE * (float) PHYSICS_STEP;

            for (Ball ball : balls) {
                Vec2 v = ball.body.getLinearVelocity();
                float speed = v.length();

                if (speed > 0.0001f) {
                    if (speed <= decel + 0.015f) {
                        ball.body.setLinearVelocity(new Vec2(0f, 0f));
                        ball.body.setAngularVelocity(0f);
                    } else {
                        float factor = (speed - decel) / speed;
                        ball.body.setLinearVelocity(new Vec2(v.x * factor, v.y * factor));
                        ball.body.setAngularVelocity(ball.body.getAngularVelocity() * 0.985f);
                    }
                }
            }
        }

        /**
         * Separación posicional para evitar que las bolas penetren o se superpongan
         * incluso tras saques de máxima potencia.
         */
        private void separateOverlaps() {
            float minDist = (float) (BALL_R * 2.0);
            float minDistSq = minDist * minDist;

            for (int i = 0; i < balls.size(); i++) {
                Ball b1 = balls.get(i);
                Vec2 p1 = b1.body.getPosition();

                for (int j = i + 1; j < balls.size(); j++) {
                    Ball b2 = balls.get(j);
                    Vec2 p2 = b2.body.getPosition();

                    float dx = p2.x - p1.x;
                    float dy = p2.y - p1.y;
                    float d2 = dx * dx + dy * dy;

                    if (d2 < minDistSq && d2 > 1e-8f) {
                        float d = (float) Math.sqrt(d2);
                        float overlap = 0.5f * (minDist - d);
                        float nx = dx / d;
                        float ny = dy / d;

                        b1.body.setTransform(new Vec2(p1.x - nx * overlap, p1.y - ny * overlap), b1.body.getAngle());
                        b2.body.setTransform(new Vec2(p2.x + nx * overlap, p2.y + ny * overlap), b2.body.getAngle());
                        p1 = b1.body.getPosition();
                    }
                }
            }
        }

        /** Comprueba qué bolas han entrado en tronera o escapado de la mesa, aplicando falta o eliminación. */
        private void handlePockets() {
            Iterator<Ball> iterator = balls.iterator();

            while (iterator.hasNext()) {
                Ball ball = iterator.next();
                Vec2 p = ball.body.getPosition();
                int pocketIndex = pocketAt(p);
                boolean escaped = p.x < -0.30f || p.x > (float) TABLE_W + 0.30f
                        || p.y < -0.30f || p.y > (float) TABLE_H + 0.30f;

                if (pocketIndex < 0 && !escaped) {
                    continue;
                }

                Vec2 pocket = pocketIndex >= 0
                        ? pockets[pocketIndex]
                        : new Vec2(
                                (float) Math.max(0.0, Math.min(TABLE_W, p.x)),
                                (float) Math.max(0.0, Math.min(TABLE_H, p.y)));

                SoundEffects.playPocket();
                sinkEffects.add(new SinkEffect(
                        OFFSET_X + pocket.x * SCALE,
                        OFFSET_Y + pocket.y * SCALE,
                        ball.color, ball.number));

                if (ball.cue) {
                    // Falta: la blanca vuelve a la linea de cabecera
                    Vec2 respawn = new Vec2(0.55f, (float) TABLE_H / 2f);
                    for (Ball other : balls) {
                        if (!other.cue && other.body.getPosition().sub(respawn).length() < BALL_R * 2.2f) {
                            respawn.x -= 0.15f;
                            break;
                        }
                    }
                    ball.body.setTransform(respawn, 0f);
                    ball.body.setLinearVelocity(new Vec2(0f, 0f));
                    ball.body.setAngularVelocity(0f);
                    ball.body.setAwake(true);
                } else {
                    world.destroyBody(ball.body);
                    iterator.remove();
                }
            }
        }

        /** Devuelve el índice de la tronera que captura ese punto (esquina o lateral), o -1. */
        private int pocketAt(Vec2 position) {
            for (int i = 0; i < pockets.length; i++) {
                float dx = position.x - pockets[i].x;
                float dy = position.y - pockets[i].y;
                boolean corner = (pockets[i].x <= 0f || pockets[i].x >= (float) TABLE_W)
                        && (pockets[i].y <= 0f || pockets[i].y >= (float) TABLE_H);

                // En las esquinas el pano esta recortado; en los laterales no, asi que
                // alli solo cae si entra por la boca y no si pasa cerca sobre el pano.
                float radius = corner ? pocketRadius[i] : pocketRadius[i] * 0.55f;

                if (dx * dx + dy * dy <= radius * radius) {
                    return i;
                }

                if (corner) {
                    // La boca de esquina es un corte a 45 grados entre las bandas
                    if (Math.abs(dx) + Math.abs(dy) <= 0.105f) {
                        return i;
                    }
                } else {
                    // Garganta lateral: dentro de la boca y pegada a la banda
                    float distanceToRail = pockets[i].y <= 0f
                            ? position.y
                            : (float) TABLE_H - position.y;

                    if (Math.abs(dx) <= 0.100f && distanceToRail <= (float) BALL_R * 1.05f) {
                        return i;
                    }
                }
            }
            return -1;
        }

        // =========================================================================
        // MÓDULO 5: GESTIÓN DE PARTIDA Y REINICIO (Futuro: MatchManager.java)
        // =========================================================================

        /**
         * Comprueba si se han metido todas las bolas numeradas e inicia la cuenta atrás
         * para reiniciar automáticamente el juego.
         */
        private void checkAutoRestart(double dt) {
            int objectBallsLeft = countObjectBalls();

            if (objectBallsLeft == 0) {
                if (restartTimer < 0) {
                    restartTimer = RESTART_DELAY;
                } else {
                    restartTimer -= dt;
                    if (restartTimer <= 0) {
                        resetGame();
                    }
                }
            } else {
                restartTimer = -1.0;
            }
        }

        /** Cuenta cuántas bolas numeradas (excluyendo la blanca) quedan sobre la mesa. */
        private int countObjectBalls() {
            int count = 0;
            for (Ball b : balls) {
                if (!b.cue) count++;
            }
            return count;
        }

        /**
         * Reinicia completamente la partida colocando todas las bolas y la blanca.
         */
        private void resetGame() {
            for (Ball b : balls) {
                world.destroyBody(b.body);
            }
            balls.clear();
            impactEffects.clear();

            charging = false;
            power = 0f;
            aimDir = new Vec2(1, 0);
            sinkEffects.clear();
            shotInProgress = false;
            botDelay = -1.0;
            botTurn = false;
            bolaBlanca = null;
            restartTimer = -1.0;

            createBalls();
            SoundEffects.playBallCollision(0.8f);
        }

        // =========================================================================
        // MÓDULO 6: INTELIGENCIA ARTIFICIAL DEL BOT (Futuro fichero: BotAI.java)
        // Al extraerlo necesitará consultar: balls, bolaBlanca, pockets y la constante MAX_IMPULSE.
        // =========================================================================

        /**
         * Gestiona el turno del bot: espera a que las bolas se paren, alterna el
         * turno y lanza un tiro con una pequena pausa para que se vea la jugada.
         */
        private void updateBot(double dt) {
            if (!botMode) return;

            if (ballsMoving()) {
                botDelay = -1.0;
                return;
            }

            if (shotInProgress) {
                shotInProgress = false;
                botTurn = !botTurn;
            }

            if (!botTurn || restartTimer > 0) return;

            if (botDelay < 0) {
                botDelay = 0.9;
                return;
            }

            botDelay -= dt;

            if (botDelay <= 0) {
                botDelay = -1.0;
                botShoot();
            }
        }

        /**
         * Elige la bola y la tronera mas faciles y golpea la blanca contra la
         * posicion de bola fantasma correspondiente.
         */
        private void botShoot() {
            if (bolaBlanca == null) return;

            Vec2 cuePos = bolaBlanca.getPosition();
            Vec2 bestGhost = null;
            double bestCost = Double.MAX_VALUE;

            for (Ball ball : balls) {
                if (ball.cue) continue;

                Vec2 ballPos = ball.body.getPosition();

                for (Vec2 pocket : pockets) {
                    Vec2 toPocket = pocket.sub(ballPos);
                    float distanceToPocket = toPocket.length();
                    if (distanceToPocket < 1e-4f) continue;

                    Vec2 dirToPocket = new Vec2(toPocket.x / distanceToPocket, toPocket.y / distanceToPocket);
                    Vec2 ghost = new Vec2(
                            ballPos.x - dirToPocket.x * (float) (BALL_R * 2.0),
                            ballPos.y - dirToPocket.y * (float) (BALL_R * 2.0));

                    Vec2 toGhost = ghost.sub(cuePos);
                    float distanceToGhost = toGhost.length();
                    if (distanceToGhost < 1e-4f) continue;

                    Vec2 dirToGhost = new Vec2(toGhost.x / distanceToGhost, toGhost.y / distanceToGhost);
                    float alignment = Vec2.dot(dirToGhost, dirToPocket);

                    if (alignment < 0.30f) continue;
                    if (obstructed(cuePos, ballPos, ball)) continue;

                    double cost = distanceToGhost + distanceToPocket * 0.55 + (1.0 - alignment) * 2.4;

                    if (cost < bestCost) {
                        bestCost = cost;
                        bestGhost = ghost;
                    }
                }
            }

            Vec2 aimPoint = bestGhost;

            if (aimPoint == null) {
                // Sin tiro claro: golpea suave hacia la bola mas cercana
                Ball nearest = null;
                float nearestDistance = Float.MAX_VALUE;

                for (Ball ball : balls) {
                    if (ball.cue) continue;

                    float d = ball.body.getPosition().sub(cuePos).length();
                    if (d < nearestDistance) {
                        nearestDistance = d;
                        nearest = ball;
                    }
                }

                if (nearest == null) return;
                aimPoint = nearest.body.getPosition();
            }

            Vec2 direction = aimPoint.sub(cuePos);
            float length = direction.length();
            if (length < 1e-4f) return;

            direction = new Vec2(direction.x / length, direction.y / length);

            float shotPower = (float) Math.min(0.92, Math.max(0.34, 0.34 + length * 0.28));

            aimDir = direction;
            power = 0f;

            bolaBlanca.setAwake(true);
            bolaBlanca.applyLinearImpulse(
                    new Vec2(direction.x * shotPower * MAX_IMPULSE,
                             direction.y * shotPower * MAX_IMPULSE),
                    bolaBlanca.getWorldCenter());

            SoundEffects.playBallCollision(shotPower);
            shotInProgress = true;
        }

        /** Comprueba si hay otra bola tapando la linea entre la blanca y el objetivo. */
        private boolean obstructed(Vec2 cuePos, Vec2 ballPos, Ball ignore) {
            Vec2 seg = ballPos.sub(cuePos);
            float length = seg.length();
            if (length < 1e-4f) return false;

            Vec2 dir = new Vec2(seg.x / length, seg.y / length);

            for (Ball other : balls) {
                if (other == ignore || other.cue) continue;

                Vec2 rel = other.body.getPosition().sub(cuePos);
                float projection = Vec2.dot(rel, dir);

                if (projection <= 0f || projection >= length) continue;

                Vec2 closest = new Vec2(cuePos.x + dir.x * projection, cuePos.y + dir.y * projection);

                if (other.body.getPosition().sub(closest).length() < (float) (BALL_R * 2.0)) {
                    return true;
                }
            }

            return false;
        }

        // =========================================================================
        // MÓDULO 7: GESTOR DE EFECTOS VISUALES (Futuro fichero: VisualEffects.java)
        // Nota: {@code updateSinkEffects}, {@code drawSinkEffects} y {@code drawImpactEffects}
        // pertenecen también a este mismo módulo.
        // =========================================================================

        private void addImpactEffect(double x, double y, float intensity) {
            impactEffects.add(new ImpactEffect(x, y, intensity));
        }

        private void updateImpactEffects(double elapsed) {
            impactEffects.removeIf(effect -> effect.update(elapsed));
        }

        // =========================================================================
        // MÓDULO 8: RENDERIZADO DE MESA Y ESCENA (Futuro fichero: TableRenderer.java)
        // Orquesta el escalado proporcional de la vista y dibuja marco, bandas, paño y troneras.
        // =========================================================================

        /** Dibuja un frame completo escalando la mesa centrada y superponiendo bolas, taco y HUD. */
        private void draw() {
            GraphicsContext g = canvas.getGraphicsContext2D();

            // Escalado uniforme de la mesa al tamano de la ventana (pantalla completa)
            viewScale = Math.min(canvas.getWidth() / VIEW_W, canvas.getHeight() / VIEW_H);
            if (viewScale <= 0.0001) {
                viewScale = 1.0;
            }
            viewOffsetX = (canvas.getWidth() - VIEW_W * viewScale) / 2.0;
            viewOffsetY = (canvas.getHeight() - VIEW_H * viewScale) / 2.0;

            // Relleno de toda la pantalla con el mismo degradado del marco:
            // asi no quedan franjas oscuras arriba ni abajo.
            g.setTransform(1, 0, 0, 1, 0, 0);
            g.setFill(new LinearGradient(0, viewOffsetY, 0, viewOffsetY + VIEW_H * viewScale,
                    false, CycleMethod.NO_CYCLE,
                    new Stop(0.0, Color.web("#4a4a4f")),
                    new Stop(0.5, Color.web("#39393d")),
                    new Stop(1.0, Color.web("#2a2a2e"))));
            g.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
            g.setTransform(viewScale, 0, 0, viewScale, viewOffsetX, viewOffsetY);


            drawTable(g);

            // Linea de tiro y taco solo cuando las bolas estan quietas y es tu turno
            if (!ballsMoving() && restartTimer < 0 && !(botMode && botTurn)) {
                Vec2 currentDir = charging ? aimDir : computeAimDirection();
                drawCueStick(g, currentDir);
                drawAimLine(g, currentDir);
            }

            drawBalls(g);
            drawImpactEffects(g);
            drawSinkEffects(g);
            drawPowerBar(g);
            drawHUD(g);

            if (restartTimer > 0) {
                drawVictoryBanner(g);
            }

            g.setTransform(1, 0, 0, 1, 0, 0);
        }

        /** Actualiza las animaciones de bolas cayendo en tronera (pertenece a VisualEffects.java). */
        private void updateSinkEffects(double elapsed) {
            sinkEffects.removeIf(effect -> effect.update(elapsed));
        }

        /** Dibuja las animaciones de bolas cayendo en tronera (pertenece a VisualEffects.java). */
        private void drawSinkEffects(GraphicsContext g) {
            for (SinkEffect effect : sinkEffects) {
                effect.draw(g);
            }
        }
        /** Degradado del marco en coordenadas de lienzo, reutilizable. */
        private LinearGradient framePaint() {
            if (frameGradient == null) {
                frameGradient = new LinearGradient(0, 0, 0, VIEW_H, false, CycleMethod.NO_CYCLE,
                        new Stop(0.0, Color.web("#4a4a4f")),
                        new Stop(0.5, Color.web("#39393d")),
                        new Stop(1.0, Color.web("#2a2a2e")));
            }
            return frameGradient;
        }

        /** Dibuja el marco exterior, biseles, gomas, troneras, paño azul, marcas y miras. */
        private void drawTable(GraphicsContext g) {
            double tablePxW = TABLE_W * SCALE;
            double tablePxH = TABLE_H * SCALE;

            // Marco exterior azul-grisaceo oscuro, como en la mesa real
            g.setFill(framePaint());
            g.fillRect(0, 0, VIEW_W, VIEW_H);

            // Bisel interior del marco
            g.setStroke(Color.web("#1c1c1e"));
            g.setLineWidth(3);
            g.strokeRoundRect(OFFSET_X - 16, OFFSET_Y - 16, tablePxW + 32, tablePxH + 32, 16, 16);

            g.setStroke(Color.color(1, 1, 1, 0.08));
            g.setLineWidth(1.4);
            g.strokeRoundRect(OFFSET_X - 19, OFFSET_Y - 19, tablePxW + 38, tablePxH + 38, 18, 18);

            drawCushions(g);


            // Troneras por debajo del pano: solo se ve la mitad que queda fuera
            drawPockets(g);

            // Pano azul con luz central
            g.setFill(new RadialGradient(0, 0,
                    OFFSET_X + tablePxW * 0.45, OFFSET_Y + tablePxH * 0.42, tablePxW * 0.72,
                    false, CycleMethod.NO_CYCLE,
                    new Stop(0.0, Color.web("#41abd8")),
                    new Stop(0.55, Color.web("#2b8fbe")),
                    new Stop(1.0, Color.web("#176e9a"))));
            // El pano tapa la mitad interior de cada tronera y redondea las esquinas;
            // asi la boca queda cortada a ras de tela, como en la foto.
            double cornerArc = pocketRadius[0] * SCALE * 2.0;
            g.fillRoundRect(OFFSET_X, OFFSET_Y, tablePxW, tablePxH, cornerArc, cornerArc);

            // Sombra suave de las bandas sobre el pano
            g.setStroke(Color.color(0, 0, 0, 0.26));
            g.setLineWidth(6);
            g.strokeRect(OFFSET_X + 3, OFFSET_Y + 3, tablePxW - 6, tablePxH - 6);

            // Linea de cabecera y puntos de salida
            double headX = OFFSET_X + 0.55 * SCALE;
            g.setStroke(Color.color(1, 1, 1, 0.16));
            g.setLineWidth(1.5);
            g.strokeLine(headX, OFFSET_Y, headX, OFFSET_Y + tablePxH);

            double cueSpotY = OFFSET_Y + (TABLE_H / 2.0) * SCALE;
            g.setFill(Color.color(1, 1, 1, 0.22));
            g.fillOval(headX - 2.5, cueSpotY - 2.5, 5, 5);
            g.fillOval(OFFSET_X + 1.65 * SCALE - 2.5, cueSpotY - 2.5, 5, 5);

            drawRailDiamonds(g, tablePxW, tablePxH);
        }

        /** Dibuja los puntos de referencia (diamantes/miras) sobre los bordes del marco. */
        private void drawRailDiamonds(GraphicsContext g, double tw, double th) {
            g.setFill(Color.web("#f2f2f4"));

            // Miras redondas de las bandas largas
            for (int i = 1; i < 8; i++) {
                if (i == 4) continue; // hueco de la tronera central
                double dx = OFFSET_X + (tw / 8.0) * i;
                drawSingleDiamond(g, dx, OFFSET_Y - 21);
                drawSingleDiamond(g, dx, OFFSET_Y + th + 21);
            }

            // Miras de las bandas cortas
            for (int i = 1; i < 4; i++) {
                double dy = OFFSET_Y + (th / 4.0) * i;
                drawSingleDiamond(g, OFFSET_X - 21, dy);
                drawSingleDiamond(g, OFFSET_X + tw + 21, dy);
            }
        }

        private void drawSingleDiamond(GraphicsContext g, double cx, double cy) {
            g.fillOval(cx - 2.4, cy - 2.4, 4.8, 4.8);
        }

        /**
         * Goma alrededor del pano: tramos cortados en cada tronera y con las puntas
         * achaflanadas hacia la boca, para que la tronera parezca integrada.
         */
        private void drawCushions(GraphicsContext g) {
            double tw = TABLE_W * SCALE;
            double th = TABLE_H * SCALE;
            double r = pocketRadius[0] * SCALE;
            double band = 18.0;
            double bevel = 11.0;
            double x0 = OFFSET_X;
            double y0 = OFFSET_Y;
            double x1 = OFFSET_X + tw;
            double y1 = OFFSET_Y + th;
            double midX = OFFSET_X + tw / 2.0;

            g.setFill(Color.web("#12586e"));

            // Banda superior, partida por la tronera central
            cushionPoly(g,
                    new double[]{x0 + r, x0 + r - bevel, midX - r + bevel, midX - r},
                    new double[]{y0, y0 - band, y0 - band, y0});
            cushionPoly(g,
                    new double[]{midX + r, midX + r - bevel, x1 - r + bevel, x1 - r},
                    new double[]{y0, y0 - band, y0 - band, y0});

            // Banda inferior
            cushionPoly(g,
                    new double[]{x0 + r, x0 + r - bevel, midX - r + bevel, midX - r},
                    new double[]{y1, y1 + band, y1 + band, y1});
            cushionPoly(g,
                    new double[]{midX + r, midX + r - bevel, x1 - r + bevel, x1 - r},
                    new double[]{y1, y1 + band, y1 + band, y1});

            // Bandas cortas
            cushionPoly(g,
                    new double[]{x0, x0 - band, x0 - band, x0},
                    new double[]{y0 + r, y0 + r - bevel, y1 - r + bevel, y1 - r});
            cushionPoly(g,
                    new double[]{x1, x1 + band, x1 + band, x1},
                    new double[]{y0 + r, y0 + r - bevel, y1 - r + bevel, y1 - r});
        }

        private void cushionPoly(GraphicsContext g, double[] xs, double[] ys) {
            g.fillPolygon(xs, ys, xs.length);

            // Filo claro: la goma se ve biselada y no como una franja plana
            g.setStroke(Color.color(1, 1, 1, 0.10));
            g.setLineWidth(1.0);
            g.strokePolygon(xs, ys, xs.length);
            g.setFill(Color.web("#12586e"));
        }

        /** Dibuja las 6 troneras circulares y su collar metálico exterior bajo el paño. */
        private void drawPockets(GraphicsContext g) {
            for (int i = 0; i < pockets.length; i++) {
                Vec2 pocket = pockets[i];

                double cx = OFFSET_X + pocket.x * SCALE;
                double cy = OFFSET_Y + pocket.y * SCALE;
                double r = pocketRadius[i] * SCALE;

                boolean left = pocket.x <= 0f;
                boolean right = pocket.x >= (float) TABLE_W;
                boolean top = pocket.y <= 0f;
                boolean bottom = pocket.y >= (float) TABLE_H;

                // Arco que queda fuera del pano (el resto lo tapa la tela)
                double start;
                double extent;
                if (top && left) {
                    start = 90;
                    extent = 90;
                } else if (top && right) {
                    start = 0;
                    extent = 90;
                } else if (bottom && left) {
                    start = 180;
                    extent = 90;
                } else if (bottom && right) {
                    start = 270;
                    extent = 90;
                } else if (top) {
                    start = 0;
                    extent = 180;
                } else if (bottom) {
                    start = 180;
                    extent = 180;
                } else if (left) {
                    start = 90;
                    extent = 180;
                } else {
                    start = -90;
                    extent = 180;
                }

                // Hueco: el agujero en si
                g.setFill(new RadialGradient(0, 0, cx - r * 0.20, cy - r * 0.55, r * 1.55,
                        false, CycleMethod.NO_CYCLE,
                        new Stop(0.0, Color.web("#151517")),
                        new Stop(0.45, Color.web("#0a0a0c")),
                        new Stop(1.0, Color.web("#000000"))));
                g.fillOval(cx - r, cy - r, r * 2, r * 2);

                // Collar metalico: placa gruesa que solo cae sobre el marco
                double collar = r + 5.0;
                g.setStroke(new LinearGradient(cx, cy - collar, cx, cy + collar,
                        false, CycleMethod.NO_CYCLE,
                        new Stop(0.0, Color.web("#e2e2e6")),
                        new Stop(0.45, Color.web("#b8b8be")),
                        new Stop(1.0, Color.web("#77777f"))));
                g.setLineWidth(9);
                g.strokeArc(cx - collar, cy - collar, collar * 2, collar * 2,
                        start, extent, ArcType.OPEN);

                // Contorno exterior de la placa
                g.setStroke(Color.color(0, 0, 0, 0.45));
                g.setLineWidth(1.2);
                g.strokeArc(cx - collar - 4.5, cy - collar - 4.5,
                        (collar + 4.5) * 2, (collar + 4.5) * 2, start, extent, ArcType.OPEN);

                // Filo interior: donde la placa se junta con el agujero
                g.setStroke(Color.color(0, 0, 0, 0.50));
                g.setLineWidth(1.2);
                g.strokeArc(cx - r, cy - r, r * 2, r * 2, start, extent, ArcType.OPEN);
                g.setStroke(new LinearGradient(cx, cy - collar, cx, cy + collar,
                        false, CycleMethod.NO_CYCLE,
                        new Stop(0.0, Color.web("#d5d5d9")),
                        new Stop(0.45, Color.web("#a6a6ad")),
                        new Stop(1.0, Color.web("#6b6b73"))));
                g.setLineWidth(6);
                g.strokeArc(cx - collar, cy - collar, collar * 2, collar * 2,
                        start, extent, ArcType.OPEN);

                // Contorno exterior del collar
                g.setStroke(Color.color(0, 0, 0, 0.35));
                g.setLineWidth(1.1);
                g.strokeArc(cx - collar - 3, cy - collar - 3, (collar + 3) * 2, (collar + 3) * 2,
                        start, extent, ArcType.OPEN);

                // Filo interior del collar, justo en el borde del agujero
                g.setStroke(Color.color(0, 0, 0, 0.45));
                g.setLineWidth(1.0);
                g.strokeArc(cx - r, cy - r, r * 2, r * 2, start, extent, ArcType.OPEN);
            }
        }

        /**
         * [Método alternativo no invocado actualmente]
         * Tronera de esquina: boca cortada a 45 grados entre las dos bandas y
         * hueco que se adentra en el marco de madera.
         */
        private void drawCornerPocket(GraphicsContext g, double cx, double cy, double dirX, double dirY) {
            double mouth = 0.105 * SCALE;
            double depth = 22.0;

            g.beginPath();
            g.moveTo(cx + dirX * mouth, cy);
            g.lineTo(cx + dirX * mouth, cy - dirY * depth);
            g.quadraticCurveTo(cx - dirX * depth, cy - dirY * depth, cx, cy + dirY * mouth);
            g.closePath();

            g.setFill(new RadialGradient(0, 0,
                    cx + dirX * mouth * 0.45, cy + dirY * mouth * 0.45, mouth * 0.95,
                    false, CycleMethod.NO_CYCLE,
                    new Stop(0.0, Color.web("#000000")),
                    new Stop(0.70, Color.web("#070707")),
                    new Stop(1.0, Color.web("#241a12"))));
            g.fill();

            g.setStroke(Color.web("#33200f"));
            g.setLineWidth(5);
            g.stroke();

            g.setStroke(Color.color(1, 1, 1, 0.08));
            g.setLineWidth(1.3);
            g.stroke();
        }

        /**
         * [Método alternativo no invocado actualmente]
         * Tronera lateral: boca recta sobre la banda con la garganta redondeada
         * hacia el pano.
         */
        private void drawSidePocket(GraphicsContext g, double cx, double cy, double dirY) {
            double halfMouth = 0.100 * SCALE;
            double depth = 20.0;
            double throat = 0.072 * SCALE;

            g.beginPath();
            g.moveTo(cx - halfMouth, cy);
            g.lineTo(cx - halfMouth, cy - dirY * depth);
            g.quadraticCurveTo(cx, cy - dirY * (depth + 12.0), cx + halfMouth, cy - dirY * depth);
            g.lineTo(cx + halfMouth, cy);
            g.quadraticCurveTo(cx, cy + dirY * throat * 2.0, cx - halfMouth, cy);
            g.closePath();

            g.setFill(new RadialGradient(0, 0, cx, cy + dirY * throat * 0.35, halfMouth * 1.1,
                    false, CycleMethod.NO_CYCLE,
                    new Stop(0.0, Color.web("#000000")),
                    new Stop(0.70, Color.web("#070707")),
                    new Stop(1.0, Color.web("#241a12"))));
            g.fill();

            g.setStroke(Color.web("#33200f"));
            g.setLineWidth(5);
            g.stroke();

            g.setStroke(Color.color(1, 1, 1, 0.08));
            g.setLineWidth(1.3);
            g.stroke();
        }

        // =========================================================================
        // MÓDULO 9: TACO Y ASISTENTE DE PUNTERÍA (Futuro fichero: AimRenderer.java)
        // Incluye el dibujado del taco y el raycasting geométrico contra bandas y bolas.
        // =========================================================================

        /** Dibuja el taco alineado con la dirección de tiro y retrocedido según la potencia cargada. */
        private void drawCueStick(GraphicsContext g, Vec2 dir) {
            if (bolaBlanca == null) return;

            Vec2 pos = bolaBlanca.getPosition();

            double cx = OFFSET_X + pos.x * SCALE;
            double cy = OFFSET_Y + pos.y * SCALE;

            double angle = Math.atan2(dir.y, dir.x);

            double pullback = power * 0.28 * SCALE;
            double gap = BALL_R * SCALE + 6 + pullback;
            double stickLength = 190;

            double cos = Math.cos(angle);
            double sin = Math.sin(angle);

            double startX = cx - cos * gap;
            double startY = cy - sin * gap;

            double endX = cx - cos * (gap + stickLength);
            double endY = cy - sin * (gap + stickLength);

            // Sombra del taco
            g.setStroke(Color.color(0, 0, 0, 0.35));
            g.setLineWidth(7);
            g.strokeLine(startX + 4, startY + 4, endX + 4, endY + 4);

            // Cuerpo del taco (madera pulida de fresno)
            g.setStroke(Color.web("#b8860b"));
            g.setLineWidth(6.5);
            g.strokeLine(startX, startY, endX, endY);

            // Empuñadura oscura
            double gripStartX = cx - cos * (gap + stickLength * 0.45);
            double gripStartY = cy - sin * (gap + stickLength * 0.45);
            g.setStroke(Color.web("#2c1608"));
            g.setLineWidth(7);
            g.strokeLine(gripStartX, gripStartY, endX, endY);

            // Casquillo y suela del taco
            g.setStroke(Color.web("#e0e0e0"));
            g.setLineWidth(4);
            double tipEndX = cx - cos * (gap + 9);
            double tipEndY = cy - sin * (gap + 9);
            g.strokeLine(startX, startY, tipEndX, tipEndY);

            g.setStroke(Color.web("#3498db")); // Tiza azul
            g.setLineWidth(4);
            double chalkEndX = cx - cos * (gap + 3);
            double chalkEndY = cy - sin * (gap + 3);
            g.strokeLine(startX, startY, chalkEndX, chalkEndY);
        }

        /** Traza la línea de mira, la bola fantasma de contacto y las direcciones de salida previstas. */
        private void drawAimLine(GraphicsContext g, Vec2 dir) {
            if (bolaBlanca == null) return;

            Vec2 origin = bolaBlanca.getPosition();

            float tWall = raycastWalls(origin, dir);

            float tBall = Float.POSITIVE_INFINITY;
            Ball hitBall = null;

            for (Ball ball : balls) {
                if (ball.cue) continue;

                float t = raycastBall(
                        origin,
                        dir,
                        ball.body.getPosition(),
                        (float) (BALL_R * 2.0)
                );

                if (t > 0.001f && t < tBall) {
                    tBall = t;
                    hitBall = ball;
                }
            }

            float tHit = Math.min(tWall, tBall);

            if (Float.isInfinite(tHit) || tHit <= 0f) {
                tHit = 1.0f;
            }

            Vec2 hitPoint = new Vec2(
                    origin.x + dir.x * tHit,
                    origin.y + dir.y * tHit
            );

            double sx = OFFSET_X + origin.x * SCALE;
            double sy = OFFSET_Y + origin.y * SCALE;

            double ex = OFFSET_X + hitPoint.x * SCALE;
            double ey = OFFSET_Y + hitPoint.y * SCALE;

            // Linea de mira blanca hasta el punto de contacto
            g.setStroke(Color.color(1, 1, 1, 0.88));
            g.setLineWidth(2);
            g.strokeLine(sx, sy, ex, ey);

            if (hitBall == null || tBall >= tWall) {
                return;
            }

            Vec2 target = hitBall.body.getPosition();
            double ghostRadius = BALL_R * SCALE;

            // Bola fantasma en la posicion de impacto
            g.setStroke(Color.color(1, 1, 1, 0.80));
            g.setLineWidth(1.6);
            g.strokeOval(
                    ex - ghostRadius,
                    ey - ghostRadius,
                    ghostRadius * 2,
                    ghostRadius * 2
            );

            float nx = target.x - hitPoint.x;
            float ny = target.y - hitPoint.y;
            float nLen = (float) Math.hypot(nx, ny);

            if (nLen > 0.0001f) {
                nx /= nLen;
                ny /= nLen;

                // Linea corta dorada: salida de la bola golpeada
                float objectLineLength = 0.14f;
                double tx = OFFSET_X + target.x * SCALE;
                double ty = OFFSET_Y + target.y * SCALE;

                g.setStroke(Color.web("#ffd54a"));
                g.setLineWidth(1.7);
                g.setLineDashes(4, 4);
                g.strokeLine(
                        tx, ty,
                        OFFSET_X + (target.x + nx * objectLineLength) * SCALE,
                        OFFSET_Y + (target.y + ny * objectLineLength) * SCALE
                );
                g.setLineDashes();

                // Linea corta azulada: salida de la bola blanca
                float along = dir.x * nx + dir.y * ny;
                float tanX = dir.x - nx * along;
                float tanY = dir.y - ny * along;
                float tanLen = (float) Math.hypot(tanX, tanY);

                if (tanLen > 0.02f) {
                    tanX /= tanLen;
                    tanY /= tanLen;

                    float cueLineLength = 0.26f;

                    g.setStroke(Color.web("#9fe3f2"));
                    g.setLineWidth(1.7);
                    g.setLineDashes(5, 4);
                    g.strokeLine(
                            ex, ey,
                            OFFSET_X + (hitPoint.x + tanX * cueLineLength) * SCALE,
                            OFFSET_Y + (hitPoint.y + tanY * cueLineLength) * SCALE
                    );
                    g.setLineDashes();
                }
            }
        }

        /** Calcula la distancia paramétrica `t` desde `origin` hasta la banda más cercana según `dir`. */
        private float raycastWalls(Vec2 origin, Vec2 dir) {
            float minX = (float) BALL_R;
            float maxX = (float) TABLE_W - minX;
            float minY = (float) BALL_R;
            float maxY = (float) TABLE_H - minY;

            float tx = Float.POSITIVE_INFINITY;
            float ty = Float.POSITIVE_INFINITY;

            if (dir.x > 1e-6f) {
                tx = (maxX - origin.x) / dir.x;
            } else if (dir.x < -1e-6f) {
                tx = (minX - origin.x) / dir.x;
            }

            if (dir.y > 1e-6f) {
                ty = (maxY - origin.y) / dir.y;
            } else if (dir.y < -1e-6f) {
                ty = (minY - origin.y) / dir.y;
            }

            float t = Math.min(tx, ty);

            if (Float.isInfinite(t) || t < 0f) {
                return 10f;
            }

            return t;
        }

        /** Resuelve la intersección rayo-círculo para encontrar el primer choque contra una bola. */
        private float raycastBall(Vec2 origin, Vec2 dir, Vec2 center, float radius) {
            float ox = origin.x - center.x;
            float oy = origin.y - center.y;

            float b = 2f * (ox * dir.x + oy * dir.y);
            float c = ox * ox + oy * oy - radius * radius;

            float disc = b * b - 4f * c;

            if (disc < 0f) {
                return -1f;
            }

            float sqrt = (float) Math.sqrt(disc);
            float t = (-b - sqrt) / 2f;

            if (t < 0.001f) {
                t = (-b + sqrt) / 2f;
            }

            return t > 0.001f ? t : -1f;
        }

        // =========================================================================
        // MÓDULO 10: RENDERIZADO DE BOLAS (Futuro fichero: BallRenderer.java)
        // =========================================================================

        /**
         * Dibuja las bolas con sombreado esférico 3D (gradiente radial especular)
         * y sombras arrojadas realistas sobre el paño.
         */
        private void drawBalls(GraphicsContext g) {
            double radiusPixels = BALL_R * SCALE;

            g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 10));
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);

            for (Ball ball : balls) {
                Vec2 p = ball.body.getPosition();

                double x = OFFSET_X + p.x * SCALE;
                double y = OFFSET_Y + p.y * SCALE;

                // Sombra suave proyectada sobre el paño
                g.setFill(Color.color(0, 0, 0, 0.28));
                g.fillOval(x - radiusPixels + 3.0, y - radiusPixels + 3.5, radiusPixels * 2, radiusPixels * 2);

                // Gradiente radial 3D con reflejo especular en la esquina superior izquierda
                RadialGradient sphereGradient;
                if (ball.cue) {
                    sphereGradient = new RadialGradient(
                            0, 0,
                            x - radiusPixels * 0.35, y - radiusPixels * 0.35,
                            radiusPixels * 1.35,
                            false,
                            CycleMethod.NO_CYCLE,
                            new Stop(0.0, Color.WHITE),
                            new Stop(0.35, Color.web("#f4f4f4")),
                            new Stop(0.85, Color.web("#c8c8c8")),
                            new Stop(1.0, Color.web("#949494"))
                    );
                } else {
                    sphereGradient = new RadialGradient(
                            0, 0,
                            x - radiusPixels * 0.35, y - radiusPixels * 0.35,
                            radiusPixels * 1.35,
                            false,
                            CycleMethod.NO_CYCLE,
                            new Stop(0.0, ball.color.interpolate(Color.WHITE, 0.55)),
                            new Stop(0.28, ball.color),
                            new Stop(0.85, ball.color.darker()),
                            new Stop(1.0, ball.color.darker().darker())
                    );
                }

                g.setFill(sphereGradient);
                g.fillOval(x - radiusPixels, y - radiusPixels, radiusPixels * 2, radiusPixels * 2);

                // Contorno fino de la bola
                g.setStroke(Color.color(0, 0, 0, 0.45));
                g.setLineWidth(0.8);
                g.strokeOval(x - radiusPixels, y - radiusPixels, radiusPixels * 2, radiusPixels * 2);

                if (!ball.cue) {
                    double numberCircleRadius = radiusPixels * 0.46;

                    // Si es bola rayada (9 a 15), dibujamos un anillo distintivo
                    if (ball.number >= 9) {
                        g.setStroke(ball.color);
                        g.setLineWidth(2.5);
                        g.strokeOval(
                                x - numberCircleRadius - 1.8,
                                y - numberCircleRadius - 1.8,
                                (numberCircleRadius + 1.8) * 2,
                                (numberCircleRadius + 1.8) * 2
                        );
                    }

                    // Círculo blanco central para el número
                    g.setFill(Color.WHITE);
                    g.fillOval(
                            x - numberCircleRadius,
                            y - numberCircleRadius,
                            numberCircleRadius * 2,
                            numberCircleRadius * 2
                    );

                    g.setFill(Color.BLACK);
                    g.fillText(String.valueOf(ball.number), x, y);
                }
            }
        }

        /** Dibuja las ondas de impacto activas (pertenece a VisualEffects.java). */
        private void drawImpactEffects(GraphicsContext g) {
            for (ImpactEffect effect : impactEffects) {
                effect.draw(g);
            }
        }

        // =========================================================================
        // MÓDULO 11: INTERFAZ HUD Y BANNER (Futuro fichero: HudRenderer.java)
        // =========================================================================

        /** Dibuja la barra vertical de potencia en el margen derecho de la mesa. */
        private void drawPowerBar(GraphicsContext g) {
            double barX = VIEW_W - 55;
            double barY = OFFSET_Y;
            double barW = 24;
            double barH = TABLE_H * SCALE;

            // Fondo de la barra
            g.setFill(Color.web("#1e1e1e"));
            g.fillRect(barX, barY, barW, barH);

            double fillH = power * barH;

            // Gradiente de potencia: de verde a rojo
            Color powerColor = Color.color(
                    Math.min(1.0, power * 1.5),
                    Math.max(0.0, 1.0 - power * 0.8),
                    0.0
            );

            g.setFill(powerColor);
            g.fillRect(barX, barY + barH - fillH, barW, fillH);

            g.setStroke(Color.web("#888888"));
            g.setLineWidth(1.5);
            g.strokeRect(barX, barY, barW, barH);

            g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 11));
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.BOTTOM);
            g.setFill(Color.WHITE);
            g.fillText("POTENCIA", barX + barW / 2, barY - 6);
        }

        /** Dibuja la barra superior con controles, indicador de turno (en modo bot) y bolas restantes. */
        private void drawHUD(GraphicsContext g) {
            int left = countObjectBalls();
            // Modo de juego y turno
            if (botMode) {
                g.setTextAlign(TextAlignment.CENTER);
                g.setTextBaseline(VPos.TOP);
                g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 12));
                g.setFill(botTurn ? Color.web("#ff8a65") : Color.web("#8be9fd"));
                g.fillText(botTurn ? "TURNO DEL BOT" : "TU TURNO", VIEW_W / 2.0, 12);
            }

            g.setTextAlign(TextAlignment.LEFT);
            g.setTextBaseline(VPos.TOP);
            g.setFont(Font.font("Segoe UI", FontWeight.NORMAL, 12));
            g.setFill(Color.WHITE);
            g.fillText(
                    "Apunta con el ratón. Pulsa y arrastra abajo para potencia. Suelta para tirar.  |  [R] Reiniciar partida",
                    OFFSET_X,
                    12
            );

            g.setTextAlign(TextAlignment.RIGHT);
            g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 12));
            g.setFill(left > 0 ? Color.web("#f1c40f") : Color.web("#2ecc71"));
            g.fillText("Bolas restantes: " + left + " / 15", OFFSET_X + TABLE_W * SCALE, 12);
        }

        /**
         * Banner de felicitación y cuenta atrás cuando se meten todas las bolas.
         */
        private void drawVictoryBanner(GraphicsContext g) {
            double bannerW = 480;
            double bannerH = 150;
            double bx = OFFSET_X + (TABLE_W * SCALE - bannerW) / 2.0;
            double by = OFFSET_Y + (TABLE_H * SCALE - bannerH) / 2.0;

            // Fondo translúcido elegante
            g.setFill(Color.color(0.05, 0.05, 0.05, 0.88));
            g.fillRoundRect(bx, by, bannerW, bannerH, 18, 18);

            // Borde dorado brillante
            g.setStroke(Color.web("#f1c40f"));
            g.setLineWidth(3);
            g.strokeRoundRect(bx, by, bannerW, bannerH, 18, 18);

            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);

            g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 22));
            g.setFill(Color.web("#f1c40f"));
            g.fillText("¡TODAS LAS BOLAS EMBOCADAS!", bx + bannerW / 2, by + 40);

            g.setFont(Font.font("Segoe UI", FontWeight.NORMAL, 15));
            g.setFill(Color.WHITE);
            g.fillText(
                    String.format("¡Enhorabuena! Reiniciando partida en %.1f s...", Math.max(0.1, restartTimer)),
                    bx + bannerW / 2,
                    by + 82
            );

            g.setFont(Font.font("Segoe UI", FontPosture.ITALIC, 12));
            g.setFill(Color.web("#aaaaaa"));
            g.fillText("(O pulsa 'R' para jugar de inmediato)", bx + bannerW / 2, by + 115);
        }

        // =========================================================================
        // MÓDULO 12: MODELOS DE DATOS Y EFECTOS (Futuros: WallData.java, Ball.java, SinkEffect.java, ImpactEffect.java)
        // =========================================================================

        /** Normal de la banda, usada para el rebote y el efecto inducido. */
        private static class WallData {
            final Vec2 normal;

            WallData(float nx, float ny) {
                this.normal = new Vec2(nx, ny);
            }
        }

        /**
         * Animacion de una bola entrando en la tronera: se encoge y pierde opacidad
         * mientras cae al fondo.
         */
        private static class SinkEffect {
            private static final double DURATION = 0.45;

            private final double x;
            private final double y;
            private final Color color;
            private final int number;
            private double life = 0.0;

            SinkEffect(double x, double y, Color color, int number) {
                this.x = x;
                this.y = y;
                this.color = color;
                this.number = number;
            }

            boolean update(double dt) {
                life += dt;
                return life >= DURATION;
            }

            void draw(GraphicsContext g) {
                double t = Math.min(1.0, life / DURATION);
                double radius = BALL_R * SCALE * (1.0 - 0.35 * t);
                double fall = 2.5 * t * t;

                if (radius <= 0.5) {
                    return;
                }

                g.setGlobalAlpha(Math.max(0.0, 1.0 - 0.85 * t));

                g.setFill(color);
                g.fillOval(x - radius, y - radius + fall, radius * 2, radius * 2);

                if (number > 0) {
                    g.setFill(Color.WHITE);
                    g.fillOval(x - radius * 0.42, y - radius * 0.42 + fall, radius * 0.84, radius * 0.84);

                    g.setFill(Color.BLACK);
                    g.setFont(Font.font("Segoe UI", FontWeight.BOLD, Math.max(6.0, radius * 0.9)));
                    g.setTextAlign(TextAlignment.CENTER);
                    g.setTextBaseline(VPos.CENTER);
                    g.fillText(String.valueOf(number), x, y + fall);
                }

                g.setGlobalAlpha(1.0);
            }
        }

        /** Modelo de bola que vincula el cuerpo físico de JBox2D con su color y número. */
        private static class Ball {
            final Body body;
            final Color color;
            final boolean cue;
            final int number;

            Ball(Body body, Color color, boolean cue, int number) {
                this.body = body;
                this.color = color;
                this.cue = cue;
                this.number = number;
            }
        }

        /**
         * Efecto visual de onda/chispa en el punto exacto de choque entre bolas.
         */
        private static class ImpactEffect {
            final double x, y;
            double radius = 2.0;
            final double maxRadius;
            double alpha = 0.85;

            ImpactEffect(double x, double y, float intensity) {
                this.x = x;
                this.y = y;
                this.maxRadius = Math.min(18.0, 5.0 + intensity * 8.0);
            }

            boolean update(double dt) {
                radius += 35.0 * dt;
                alpha -= 2.8 * dt;
                return alpha <= 0 || radius >= maxRadius;
            }

            void draw(GraphicsContext g) {
                if (alpha <= 0) return;
                g.setStroke(Color.color(1, 1, 0.7, Math.max(0, alpha)));
                g.setLineWidth(1.8);
                g.strokeOval(x - radius, y - radius, radius * 2, radius * 2);
            }
        }

        // =========================================================================
        // MÓDULO 13: AUDIO PROCEDURAL (Futuro fichero: SoundEffects.java)
        // =========================================================================

        /**
         * Sistema de audio sintetizado procedural para sonidos de billar
         * (clack de bolas de resina y caída en tronera).
         */
        private static class SoundEffects {
            private static Clip[] ballClips;
            private static int clipIndex = 0;
            private static Clip pocketClip;
            private static boolean soundAvailable = true;

            static {
                try {
                    ballClips = new Clip[8];
                    for (int i = 0; i < ballClips.length; i++) {
                        ballClips[i] = generateBallClackClip();
                    }
                    pocketClip = generatePocketClip();
                } catch (Throwable t) {
                    soundAvailable = false;
                }
            }

            private static Clip generateBallClackClip() throws Exception {
                int sampleRate = 44100;
                int numSamples = (int) (sampleRate * 0.035); // 35 ms
                byte[] buffer = new byte[numSamples * 2];

                for (int i = 0; i < numSamples; i++) {
                    double t = (double) i / sampleRate;
                    double decay = Math.exp(-t * 140.0);
                    double freq1 = 2500.0 * Math.exp(-t * 25.0);
                    double freq2 = 1520.0;
                    double sample = (0.65 * Math.sin(2 * Math.PI * freq1 * t)
                            + 0.35 * Math.sin(2 * Math.PI * freq2 * t)) * decay;

                    short s = (short) (sample * 28000);
                    buffer[i * 2] = (byte) (s & 0xff);
                    buffer[i * 2 + 1] = (byte) ((s >> 8) & 0xff);
                }

                AudioFormat format = new AudioFormat(sampleRate, 16, 1, true, false);
                DataLine.Info info = new DataLine.Info(Clip.class, format);
                Clip clip = (Clip) AudioSystem.getLine(info);
                clip.open(format, buffer, 0, buffer.length);
                return clip;
            }

            private static Clip generatePocketClip() throws Exception {
                int sampleRate = 44100;
                int numSamples = (int) (sampleRate * 0.08); // 80 ms
                byte[] buffer = new byte[numSamples * 2];

                for (int i = 0; i < numSamples; i++) {
                    double t = (double) i / sampleRate;
                    double decay = Math.exp(-t * 45.0);
                    double sample = Math.sin(2 * Math.PI * 180.0 * (1.0 - t * 4.5) * t) * decay;

                    short s = (short) (sample * 24000);
                    buffer[i * 2] = (byte) (s & 0xff);
                    buffer[i * 2 + 1] = (byte) ((s >> 8) & 0xff);
                }

                AudioFormat format = new AudioFormat(sampleRate, 16, 1, true, false);
                DataLine.Info info = new DataLine.Info(Clip.class, format);
                Clip clip = (Clip) AudioSystem.getLine(info);
                clip.open(format, buffer, 0, buffer.length);
                return clip;
            }

            public static void playBallCollision(float intensity) {
                if (!soundAvailable || ballClips == null) return;
                try {
                    Clip clip = ballClips[clipIndex];
                    clipIndex = (clipIndex + 1) % ballClips.length;
                    if (clip.isRunning()) clip.stop();
                    clip.setFramePosition(0);

                    if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                        FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                        float vol = Math.min(1.0f, Math.max(0.08f, intensity));
                        float dB = (float) (Math.log10(vol) * 20.0);
                        if (dB < -30.0f) dB = -30.0f;
                        gain.setValue(dB);
                    }
                    clip.start();
                } catch (Throwable ignored) {
                }
            }

            public static void playPocket() {
                if (!soundAvailable || pocketClip == null) return;
                try {
                    if (pocketClip.isRunning()) pocketClip.stop();
                    pocketClip.setFramePosition(0);
                    pocketClip.start();
                } catch (Throwable ignored) {
                }
            }
        }
    }
}
