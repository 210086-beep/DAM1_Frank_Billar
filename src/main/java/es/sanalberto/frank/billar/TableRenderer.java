package es.sanalberto.frank.billar;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ArcType;
import org.jbox2d.common.Vec2;

import static es.sanalberto.frank.billar.BillarConfig.*;

/**
 * Renderizado de la mesa de billar: marco, biseles, gomas, troneras, paño y miras.
 */
public class TableRenderer {

    private final GameState state;
    private LinearGradient frameGradient;

    public TableRenderer(GameState state) {
        this.state = state;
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
    public void drawTable(GraphicsContext g) {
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
        double cornerArc = state.pocketRadius[0] * SCALE * 2.0;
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
        double r = state.pocketRadius[0] * SCALE;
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
        for (int i = 0; i < state.pockets.length; i++) {
            Vec2 pocket = state.pockets[i];

            double cx = OFFSET_X + pocket.x * SCALE;
            double cy = OFFSET_Y + pocket.y * SCALE;
            double r = state.pocketRadius[i] * SCALE;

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
}
