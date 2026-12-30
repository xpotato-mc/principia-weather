package dev.xpotato.mc.weather;

/** Diagnostic only. No rain events or chunk reads. */
public record CloudSignal(double potential, boolean persistent) {
    private static final int STEP = 600;

    // Estimate lift from low pressure and a falling pressure trend, with a moisture gate.
    static double score(double humidity, double pressure, double earlier) {
        double wet = Math.clamp((humidity-.35)/.45,0.,1.);
        double low = Math.clamp((101800-pressure)/1600,0.,1.);
        double falling = Math.clamp((earlier-pressure)/45,0.,1.);
        return wet * (.75*low + .25*falling);
    }

    public static CloudSignal sample(WeatherGrid grid, int x, int z, long tick, double humidity) {
        double p = grid.sample(x,z,tick).seaPa();
        double sum = 0;
        boolean sustained = tick >= 3*STEP;
        for (int i=1; i<=3; i++) {
            double prior = grid.sample(x,z,Math.max(0,tick-i*STEP)).seaPa();
            double value = score(humidity,p,prior);
            sum += value;
            sustained &= value >= .35;
            p = prior;
        }
        return new CloudSignal(sum/3, sustained);
    }
}
