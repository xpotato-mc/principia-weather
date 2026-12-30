package dev.xpotato.mc.weather;

/** Bounded, stateless terrain probes. Velocities in m/s, offsets in blocks. */
public final class LocalWind {
    private LocalWind() {}
    public enum Cell { OPEN, BLOCKED, UNKNOWN }
    @FunctionalInterface public interface Probe { Cell at(int x, int y, int z); }
    public record Flow(double east, double up, double south) {}
    private static final Flow STILL = new Flow(0,0,0);

    public static Flow resolve(double east, double south, Probe probe) {
        double speed = Math.hypot(east, south);
        if (speed < .1) return STILL;
        double axis = Math.max(Math.abs(east),Math.abs(south));
        return new Scan(east/axis, south/axis, probe).flow(east, south, speed);
    }

    private record Scan(double x, double z, Probe probe) {
        private static int nearest(double v) {
            return (int)Math.copySign(Math.floor(Math.abs(v)+.5), v);
        }
        private Cell at(int along, int y, int side) {
            return probe.at(nearest(along*x)-nearest(side*z), y, nearest(along*z)+nearest(side*x));
        }
        private boolean clear(int distance, int y, int side) {
            for (int a=0;a<=distance;a++) if (at(a,y,side)!=Cell.OPEN) return false;
            return true;
        }
        private boolean wall(int side) {
            // Check a continuous wall, not just two isolated pillars.
            for (int a=-2; a<=2; a++) if (at(a,0,side)!=Cell.BLOCKED) return false;
            return true;
        }
        Flow flow(double east, double south, double speed) {
            for (int i=1;i<=6;i++) if (at(-i,0,0)!=Cell.OPEN) return STILL;
            Flow base = new Flow(east,0,south);
            for (int i=1;i<=4;i++) {
                Cell front = at(i,0,0);
                if (front==Cell.UNKNOWN) return base;
                if (front==Cell.BLOCKED) {
                    double f = (5-i)*.18;
                    boolean top = clear(i,1,0);
                    boolean left = clear(i,0,-1);
                    boolean right = clear(i,0,1);
                    double diverted = f*speed/Math.max(1,(top?1:0)+(left?1:0)+(right?1:0));
                    double side = left==right ? 0 : right ? diverted : -diverted;
                    return new Flow(east*(1-f)-side*south/speed, top?diverted:0, south*(1-f)+side*east/speed);
                }
            }
            // A narrow street or a crest above an exposed upwind slope.
            boolean street = (wall(-1)||(clear(2,0,-1)&&wall(-2)))
                    && (wall(1)||(clear(2,0,1)&&wall(2)));
            boolean crest = at(0,-1,0)==Cell.BLOCKED && at(-2,-1,0)==Cell.OPEN
                    && at(-4,-1,0)==Cell.OPEN && at(-4,-2,0)==Cell.OPEN
                    && at(0,1,0)==Cell.OPEN;
            double gain = street ? 1.15 : crest ? 1.10 : 1;
            return gain==1 ? base : new Flow(east*gain,0,south*gain);
        }
    }
}
