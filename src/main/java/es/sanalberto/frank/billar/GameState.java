package es.sanalberto.frank.billar;

import org.jbox2d.common.Vec2;
import org.jbox2d.dynamics.Body;
import org.jbox2d.dynamics.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Estado compartido de la partida entre física, entrada, bot y renderizado.
 */
public class GameState {

    public World world;
    public Body bolaBlanca;
    public final List<Ball> balls = new ArrayList<>();
    public Vec2[] pockets;
    public float[] pocketRadius;
    public final List<ImpactEffect> impactEffects = new ArrayList<>();
    public final List<SinkEffect> sinkEffects = new ArrayList<>();
    public double restartTimer = -1.0;
    public double viewScale = 1.0;
    public double viewOffsetX = 0.0;
    public double viewOffsetY = 0.0;
    public boolean botMode = false;
    public boolean botTurn = false;
    public double botDelay = -1.0;
    public boolean shotInProgress = false;
}
