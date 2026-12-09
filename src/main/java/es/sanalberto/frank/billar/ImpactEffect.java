package es.sanalberto.frank.billar;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public class ImpactEffect {
    final double x, y;
    double radius = 2.0;
    final double maxRadius;
    double alpha = 0.85;

    public  ImpactEffect(double x, double y, float intensity) {
        this.x = x;
        this.y = y;
        this.maxRadius = Math.min(18.0, 5.0 + intensity * 8.0);
    }

    public boolean update(double dt) {
        radius += 35.0 * dt;
        alpha -= 2.8 * dt;
        return alpha <= 0 || radius >= maxRadius;
    }

    public void draw(GraphicsContext g) {
        if (alpha <= 0) return;
        g.setStroke(Color.color(1, 1, 0.7, Math.max(0, alpha)));
        g.setLineWidth(1.8);
        g.strokeOval(x - radius, y - radius, radius * 2, radius * 2);
    }
}
