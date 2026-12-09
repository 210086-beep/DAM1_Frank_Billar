package es.sanalberto.frank.billar;

import javafx.scene.canvas.GraphicsContext;

/**
 * Gestor de efectos visuales efímeros (ondas de impacto y caída en tronera).
 */
public class VisualEffects {

    private final GameState state;

    public VisualEffects(GameState state) {
        this.state = state;
    }

    public void updateImpactEffects(double elapsed) {
        state.impactEffects.removeIf(effect -> effect.update(elapsed));
    }

    public void updateSinkEffects(double elapsed) {
        state.sinkEffects.removeIf(effect -> effect.update(elapsed));
    }

    public void drawImpactEffects(GraphicsContext g) {
        for (ImpactEffect effect : state.impactEffects) {
            effect.draw(g);
        }
    }

    public void drawSinkEffects(GraphicsContext g) {
        for (SinkEffect effect : state.sinkEffects) {
            effect.draw(g);
        }
    }
}
