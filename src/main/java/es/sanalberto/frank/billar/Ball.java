package es.sanalberto.frank.billar;

import javafx.scene.paint.Color;
import org.jbox2d.dynamics.Body;

/** Modelo de bola que vincula el cuerpo físico de JBox2D con su color y número. */
public class Ball {
    public final Body body;
    public final Color color;
    public final boolean cue;
    public final int number;

    public Ball(Body body, Color color, boolean cue, int number) {
        this.body = body;
        this.color = color;
        this.cue = cue;
        this.number = number;
    }
}
