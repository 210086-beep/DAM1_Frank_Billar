package es.sanalberto.frank.billar;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

public class SinkEffect {
    private static final double DURATION = 0.45;

    private final double x;
    private final double y;
    private final Color color;
    private final int number;
    private double life = 0.0;

    public SinkEffect(double x, double y, Color color, int number) {
        this.x = x;
        this.y = y;
        this.color = color;
        this.number = number;
    }

    public boolean update(double dt) {
        life += dt;
        return life >= DURATION;
    }

    public void draw(GraphicsContext g) {
        double t = Math.min(1.0, life / DURATION);
        double radius = BillarConfig.BALL_R * BillarConfig.SCALE * (1.0 - 0.35 * t);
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
