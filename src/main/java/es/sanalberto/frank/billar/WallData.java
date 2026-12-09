package es.sanalberto.frank.billar;

import org.jbox2d.common.Vec2;

public class WallData {

    public final Vec2 normal;

    public WallData(float nx, float ny) {
        this.normal = new Vec2(nx, ny);
    }
}
