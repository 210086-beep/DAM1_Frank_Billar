package es.sanalberto.frank.billar;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import org.jbox2d.common.Vec2;

import static es.sanalberto.frank.billar.BillarConfig.*;

/**
 * Renderizado del taco y del asistente de puntería mediante raycasting.
 */
public class AimRenderer {

    private final GameState state;
    private final InputController input;

    public AimRenderer(GameState state, InputController input) {
        this.state = state;
        this.input = input;
    }

    /** Dibuja el taco alineado con la dirección de tiro y retrocedido según la potencia cargada. */
    public void drawCueStick(GraphicsContext g, Vec2 dir) {
        if (state.bolaBlanca == null) return;

        Vec2 pos = state.bolaBlanca.getPosition();

        double cx = OFFSET_X + pos.x * SCALE;
        double cy = OFFSET_Y + pos.y * SCALE;

        double angle = Math.atan2(dir.y, dir.x);

        double pullback = input.getPower() * 0.28 * SCALE;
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
    public void drawAimLine(GraphicsContext g, Vec2 dir) {
        if (state.bolaBlanca == null) return;

        Vec2 origin = state.bolaBlanca.getPosition();

        float tWall = raycastWalls(origin, dir);

        float tBall = Float.POSITIVE_INFINITY;
        Ball hitBall = null;

        for (Ball ball : state.balls) {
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
}
