package es.sanalberto.frank.billar;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import static es.sanalberto.frank.billar.BillarConfig.*;

/**
 * Renderizado de interfaz sobre el lienzo: barra de potencia, HUD superior y banner de victoria.
 */
public class HudRenderer {

    private final GameState state;
    private final InputController input;
    private final PhysicsEngine physics;

    public HudRenderer(GameState state, InputController input, PhysicsEngine physics) {
        this.state = state;
        this.input = input;
        this.physics = physics;
    }

    /** Dibuja la barra vertical de potencia en el margen derecho de la mesa. */
    public void drawPowerBar(GraphicsContext g) {
        double barX = VIEW_W - 55;
        double barY = OFFSET_Y;
        double barW = 24;
        double barH = TABLE_H * SCALE;

        // Fondo de la barra
        g.setFill(Color.web("#1e1e1e"));
        g.fillRect(barX, barY, barW, barH);

        float power = input.getPower();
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
    public void drawHUD(GraphicsContext g) {
        int left = physics.countObjectBalls();
        // Modo de juego y turno
        if (state.botMode) {
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.TOP);
            g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 12));
            g.setFill(state.botTurn ? Color.web("#ff8a65") : Color.web("#8be9fd"));
            g.fillText(state.botTurn ? "TURNO DEL BOT" : "TU TURNO", VIEW_W / 2.0, 12);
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
    public void drawVictoryBanner(GraphicsContext g) {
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
                String.format("¡Enhorabuena! Reiniciando partida en %.1f s...", Math.max(0.1, state.restartTimer)),
                bx + bannerW / 2,
                by + 82
        );

        g.setFont(Font.font("Segoe UI", FontPosture.ITALIC, 12));
        g.setFill(Color.web("#aaaaaa"));
        g.fillText("(O pulsa 'R' para jugar de inmediato)", bx + bannerW / 2, by + 115);
    }
}
