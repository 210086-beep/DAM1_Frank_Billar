package es.sanalberto.frank.billar;

import javafx.scene.paint.Color;
import org.jbox2d.callbacks.ContactImpulse;
import org.jbox2d.callbacks.ContactListener;
import org.jbox2d.collision.Manifold;
import org.jbox2d.collision.shapes.CircleShape;
import org.jbox2d.collision.shapes.PolygonShape;
import org.jbox2d.common.Vec2;
import org.jbox2d.dynamics.*;
import org.jbox2d.dynamics.contacts.Contact;

import java.util.Iterator;

import static es.sanalberto.frank.billar.BillarConfig.*;

public class PhysicsEngine {

    private final GameState state;
    private final InputController input;

    public PhysicsEngine(GameState state, InputController input) {
        this.state = state;
        this.input = input;
    }

    /** Inicializa el mundo Box2D sin gravedad, las troneras, las bandas y el triángulo de bolas. */
    public void initPhysics() {
        state.world = new World(new Vec2(0, 0));

        setupCollisionListener();

        // Troneras en el borde real de la mesa: cuatro esquinas y dos laterales
        state.pockets = new Vec2[]{
                new Vec2(0f, 0f),
                new Vec2((float) TABLE_W / 2f, 0f),
                new Vec2((float) TABLE_W, 0f),
                new Vec2(0f, (float) TABLE_H),
                new Vec2((float) TABLE_W / 2f, (float) TABLE_H),
                new Vec2((float) TABLE_W, (float) TABLE_H)
        };

        // Boca de esquina algo mas generosa que la de los laterales
        state.pocketRadius = new float[]{
                0.105f, 0.105f, 0.105f,
                0.105f, 0.105f, 0.105f
        };

        createWalls();
        createBalls();
    }

    /** Ejecuta un paso fijo de física, rodadura, separación de solapes, troneras y reinicio. */
    public void stepPhysics() {
        state.world.step((float) PHYSICS_STEP, 10, 8);
        applyRealisticRollingResistance();
        separateOverlaps();
        handlePockets();
        checkAutoRestart(PHYSICS_STEP);
    }

    /**
     * Listener de contactos con fisica mejorada:
     * 1) Bola-bola: impulso elastico con restitucion dependiente de la velocidad,
     *    friccion tangencial limitada por Coulomb (throw) y transferencia de giro.
     * 2) Bola-banda: restitucion segun la fuerza del golpe, friccion alta y
     *    transferencia de velocidad tangencial a efecto (english).
     */
    private void setupCollisionListener() {
        state.world.setContactListener(new ContactListener() {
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
            state.impactEffects.add(new ImpactEffect(midX, midY, approach));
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

        Body body = state.world.createBody(def);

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
        state.bolaBlanca = createBall(0.55f, (float) TABLE_H / 2f, Color.WHITE, true, 0);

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

    /** Crea una bola dinámica en JBox2D con detección continua (bullet) y la registra en {@code state.balls}. */
    private Body createBall(float x, float y, Color color, boolean cue, int number) {
        BodyDef def = new BodyDef();
        def.type = BodyType.DYNAMIC;
        def.position.x = x;
        def.position.y = y;

        Body body = state.world.createBody(def);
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
        state.balls.add(ball);

        return body;
    }

    /**
     * Aplica la deceleración constante por resistencia de rodadura sobre el paño
     * de billar y detiene las bolas limpiamente sin deslizamientos residuales infinitos.
     */
    private void applyRealisticRollingResistance() {
        float decel = ROLLING_RESISTANCE * (float) PHYSICS_STEP;

        for (Ball ball : state.balls) {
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

        for (int i = 0; i < state.balls.size(); i++) {
            Ball b1 = state.balls.get(i);
            Vec2 p1 = b1.body.getPosition();

            for (int j = i + 1; j < state.balls.size(); j++) {
                Ball b2 = state.balls.get(j);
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
        Iterator<Ball> iterator = state.balls.iterator();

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
                    ? state.pockets[pocketIndex]
                    : new Vec2(
                    (float) Math.max(0.0, Math.min(TABLE_W, p.x)),
                    (float) Math.max(0.0, Math.min(TABLE_H, p.y)));

            SoundEffects.playPocket();
            state.sinkEffects.add(new SinkEffect(
                    OFFSET_X + pocket.x * SCALE,
                    OFFSET_Y + pocket.y * SCALE,
                    ball.color, ball.number));

            if (ball.cue) {
                // Falta: la blanca vuelve a la linea de cabecera
                Vec2 respawn = new Vec2(0.55f, (float) TABLE_H / 2f);
                for (Ball other : state.balls) {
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
                state.world.destroyBody(ball.body);
                iterator.remove();
            }
        }
    }

    /** Devuelve el índice de la tronera que captura ese punto (esquina o lateral), o -1. */
    private int pocketAt(Vec2 position) {
        for (int i = 0; i < state.pockets.length; i++) {
            float dx = position.x - state.pockets[i].x;
            float dy = position.y - state.pockets[i].y;
            boolean corner = (state.pockets[i].x <= 0f || state.pockets[i].x >= (float) TABLE_W)
                    && (state.pockets[i].y <= 0f || state.pockets[i].y >= (float) TABLE_H);

            // En las esquinas el pano esta recortado; en los laterales no, asi que
            // alli solo cae si entra por la boca y no si pasa cerca sobre el pano.
            float radius = corner ? state.pocketRadius[i] : state.pocketRadius[i] * 0.55f;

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
                float distanceToRail = state.pockets[i].y <= 0f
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
    // MÓDULO 5: GESTIÓN DE PARTIDA Y REINICIO
    // =========================================================================

    /**
     * Comprueba si se han metido todas las bolas numeradas e inicia la cuenta atrás
     * para reiniciar automáticamente el juego.
     */
    private void checkAutoRestart(double dt) {
        int objectBallsLeft = countObjectBalls();

        if (objectBallsLeft == 0) {
            if (state.restartTimer < 0) {
                state.restartTimer = RESTART_DELAY;
            } else {
                state.restartTimer -= dt;
                if (state.restartTimer <= 0) {
                    resetGame();
                }
            }
        } else {
            state.restartTimer = -1.0;
        }
    }

    /** Cuenta cuántas bolas numeradas (excluyendo la blanca) quedan sobre la mesa. */
    public int countObjectBalls() {
        int count = 0;
        for (Ball b : state.balls) {
            if (!b.cue) count++;
        }
        return count;
    }

    /**
     * Reinicia completamente la partida colocando todas las bolas y la blanca.
     */
    public void resetGame() {
        for (Ball b : state.balls) {
            state.world.destroyBody(b.body);
        }
        state.balls.clear();
        state.impactEffects.clear();

        input.resetInput();
        state.sinkEffects.clear();
        state.shotInProgress = false;
        state.botDelay = -1.0;
        state.botTurn = false;
        state.bolaBlanca = null;
        state.restartTimer = -1.0;

        createBalls();
        SoundEffects.playBallCollision(0.8f);
    }
}
