package dev.xpotato.mc.weather;

/** Additional horizontal drag only. Velocities in blocks/tick, weather in m/s. */
public final class Flight {
    private Flight() {}
    public record Delta(double x,double z) {}
    public static Delta impulse(double vx,double vy,double vz,double east,double south,double drag) {
        double u=east/20, w=south/20;
        double speed=Math.sqrt(vx*vx+vy*vy+vz*vz);
        double relative=Math.sqrt((vx-u)*(vx-u)+vy*vy+(vz-w)*(vz-w));
        double x=drag*((u-vx)*relative+vx*speed);
        double z=drag*((w-vz)*relative+vz*speed);
        double scale=Math.min(1,.012/Math.max(1e-12,Math.hypot(x,z)));
        return new Delta(x*scale,z*scale);
    }
}
