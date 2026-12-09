package es.sanalberto.frank.billar;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.jbox2d.common.Vec2;

import static es.sanalberto.frank.billar.BillarConfig.*;

/**
 * Renderizado 3D de las bolas de billar con gradiente radial, sombra y numeración.
 */
public class BallRenderer {

    private final GameState state;

    public BallRenderer(GameState state) {
        this.state = state;
    }

    /**
     * Dibuja las bolas con sombreado esférico 3D (gradiente radial especular)
     * y sombras arrojadas realistas sobre el paño.
     */
    public void drawBalls(GraphicsContext g) {
        double radiusPixels = BALL_R * SCALE;

        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 10));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);

        for (Ball ball : state.balls) {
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
}
