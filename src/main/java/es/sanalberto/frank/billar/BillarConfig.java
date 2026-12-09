package es.sanalberto.frank.billar;

public class BillarConfig {
    // =========================================================================
    // MÓDULO 1: CONSTANTES Y ESTADO GLOBAL (Futuro fichero: BillarConfig.java)
    // =========================================================================

    // --- Parámetros de mesa y escala visual (compartidos por Física y Render) ---
    // Escala: 1 metro = 300 píxeles
    public static final double SCALE = 300.0;

    // Margen visual de la mesa
    public static final double OFFSET_X = 40.0;
    public static final double OFFSET_Y = 40.0;

    // Dimensiones mesa en metros (reglamentaria 8 pies)
    public static final double TABLE_W = 2.4;
    public static final double TABLE_H = 1.2;

    // Radio de bola en metros
    public static final double BALL_R = 0.045;

    // --- Parámetros del motor físico (futuro PhysicsEngine.java) ---
    // Paso de física fijo (120 Hz para máxima precisión en choques)
    public static final double PHYSICS_STEP = 1.0 / 120.0;

    // Coeficiente de restitución (elasticidad casi perfecta entre bolas de resina fenólica)
    public static final float BALL_BALL_RESTITUTION = 0.98f;

    // Fricción entre bolas durante el choque (cut-induced throw)
    public static final float BALL_BALL_FRICTION = 0.04f;

    // Deceleración constante por resistencia de rodadura sobre el paño (m/s^2)
    public static final float ROLLING_RESISTANCE = 0.22f;

    // Potencia máxima del golpe
    public static final float MAX_IMPULSE = 6.2f;

    // Radio de detección de troneras
    public static final float POCKET_RADIUS = (float) (BALL_R * 1.95);

    public static final double RESTART_DELAY = 2.5;

    // --- Viewport y escalado proporcional de pantalla (futuro TableRenderer.java) ---
    // Resolucion logica de la mesa: se escala a la ventana sin deformarse
    public static final double VIEW_W = TABLE_W * SCALE + OFFSET_X * 2 + 80;
    public static final double VIEW_H = TABLE_H * SCALE + OFFSET_Y * 2;

}

