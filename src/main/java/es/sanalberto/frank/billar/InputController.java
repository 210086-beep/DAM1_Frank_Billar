package es.sanalberto.frank.billar;

import javafx.scene.canvas.Canvas;
import javafx.scene.input.MouseEvent;
import org.jbox2d.common.Vec2;

import static es.sanalberto.frank.billar.BillarConfig.*;

public class InputController {

    // =========================================================================
    // MÓDULO 3: ENTRADA DE RATÓN Y DISPARO
    // =========================================================================

    private final GameState state;

    private float mouseX = 0f;
    private float mouseY = 0f;
    private boolean charging = false;
    private float power = 0f;
    private double dragStartScreenY = 0;
    private Vec2 aimDir = new Vec2(1, 0);

    public InputController(GameState state) {
        this.state = state;
    }

    /** Registra los manejadores de eventos de ratón sobre el lienzo. */
    public void setupMouse(Canvas canvas) {
        canvas.setOnMousePressed(this::press);
        canvas.setOnMouseDragged(this::drag);
        canvas.setOnMouseReleased(this::release);
        canvas.setOnMouseMoved(this::move);
        canvas.setOnMouseExited(e -> {
            charging = false;
            power = 0f;
        });
    }

    public void resetInput() {
        charging = false;
        power = 0f;
        aimDir = new Vec2(1, 0);
    }

    public boolean isCharging() {
        return charging;
    }

    public float getPower() {
        return power;
    }

    public Vec2 getAimDir() {
        return aimDir;
    }

    private void move(MouseEvent e) {
        updateMouse(e);
    }

    /** Inicia la carga de potencia del tiro si es el turno del jugador y las bolas están quietas. */
    private void press(MouseEvent e) {
        if (state.botMode && state.botTurn) return;
        if (ballsMoving() || state.restartTimer > 0) return;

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

        double dy = (e.getY() - dragStartScreenY) / Math.max(0.0001, state.viewScale);
        power = (float) Math.max(0.0, Math.min(dy / 180.0, 1.0));
    }

    /** Libera el taco y aplica el impulso lineal a la bola blanca si supera el umbral mínimo. */
    private void release(MouseEvent e) {
        updateMouse(e);

        if (!charging) return;

        charging = false;

        if (ballsMoving() || state.restartTimer > 0 || (state.botMode && state.botTurn)) {
            power = 0f;
            return;
        }

        if (power > 0.03f && state.bolaBlanca != null) {
            Vec2 impulse = new Vec2(
                    aimDir.x * power * MAX_IMPULSE,
                    aimDir.y * power * MAX_IMPULSE
            );

            state.bolaBlanca.setAwake(true);
            state.bolaBlanca.applyLinearImpulse(impulse, state.bolaBlanca.getWorldCenter());
            SoundEffects.playBallCollision(power);
            state.shotInProgress = true;
        }

        power = 0f;
    }

    /** Convierte la posición del ratón en pantalla a coordenadas lógicas de la mesa (metros). */
    private void updateMouse(MouseEvent e) {
        // Deshace el escalado de pantalla completa para trabajar en unidades de mesa
        double localX = (e.getX() - state.viewOffsetX) / state.viewScale;
        double localY = (e.getY() - state.viewOffsetY) / state.viewScale;

        mouseX = (float) ((localX - OFFSET_X) / SCALE);
        mouseY = (float) ((localY - OFFSET_Y) / SCALE);
    }

    /** Calcula el vector unitario desde la bola blanca hacia el puntero del ratón. */
    public Vec2 computeAimDirection() {
        if (state.bolaBlanca == null) return new Vec2(1, 0);

        Vec2 pos = state.bolaBlanca.getPosition();

        float dx = mouseX - pos.x;
        float dy = mouseY - pos.y;

        float len = (float) Math.hypot(dx, dy);

        if (len < 0.001f) {
            return new Vec2(1, 0);
        }

        return new Vec2(dx / len, dy / len);
    }

    /** Indica si alguna bola mantiene velocidad lineal apreciable sobre el paño. */
    public boolean ballsMoving() {
        for (Ball ball : state.balls) {
            Vec2 v = ball.body.getLinearVelocity();
            if (v.lengthSquared() > 0.0002f) {
                return true;
            }
        }
        return false;
    }
}
