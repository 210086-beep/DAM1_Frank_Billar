package es.sanalberto.frank.billar;

import org.jbox2d.common.Vec2;

import static es.sanalberto.frank.billar.BillarConfig.*;

public class BotAI {

    private final GameState state;
    private final InputController input;

    public BotAI(GameState state, InputController input) {
        this.state = state;
        this.input = input;
    }

    /**
     * Gestiona el turno del bot: espera a que las bolas se paren, alterna el
     * turno y lanza un tiro con una pequena pausa para que se vea la jugada.
     */
    public void updateBot(double dt) {
        if (!state.botMode) return;

        if (input.ballsMoving()) {
            state.botDelay = -1.0;
            return;
        }

        if (state.shotInProgress) {
            state.shotInProgress = false;
            state.botTurn = !state.botTurn;
        }

        if (!state.botTurn || state.restartTimer > 0) return;

        if (state.botDelay < 0) {
            state.botDelay = 0.9;
            return;
        }

        state.botDelay -= dt;

        if (state.botDelay <= 0) {
            state.botDelay = -1.0;
            botShoot();
        }
    }

    /**
     * Elige la bola y la tronera mas faciles y golpea la blanca contra la
     * posicion de bola fantasma correspondiente.
     */
    private void botShoot() {
        if (state.bolaBlanca == null) return;

        Vec2 cuePos = state.bolaBlanca.getPosition();
        Vec2 bestGhost = null;
        double bestCost = Double.MAX_VALUE;

        for (Ball ball : state.balls) {
            if (ball.cue) continue;

            Vec2 ballPos = ball.body.getPosition();

            for (Vec2 pocket : state.pockets) {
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

            for (Ball ball : state.balls) {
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

        state.bolaBlanca.setAwake(true);
        state.bolaBlanca.applyLinearImpulse(
                new Vec2(direction.x * shotPower * MAX_IMPULSE,
                        direction.y * shotPower * MAX_IMPULSE),
                state.bolaBlanca.getWorldCenter());

        SoundEffects.playBallCollision(shotPower);
        state.shotInProgress = true;
    }

    /** Comprueba si hay otra bola tapando la linea entre la blanca y el objetivo. */
    private boolean obstructed(Vec2 cuePos, Vec2 ballPos, Ball ignore) {
        Vec2 seg = ballPos.sub(cuePos);
        float length = seg.length();
        if (length < 1e-4f) return false;

        Vec2 dir = new Vec2(seg.x / length, seg.y / length);

        for (Ball other : state.balls) {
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
}
