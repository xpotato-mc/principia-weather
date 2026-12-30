package dev.xpotato.mc.weather;

/** Diagnostic humidity over liquid water. No stored water or material transfer. */
public final class Moisture {
    private Moisture() {}

    // Same liquid-water approximation as Core Atmosphere.airDensityKgPerM3.
    private static double saturation(double c) {
        return 610.94 * Math.exp(17.625 * c / (243.04 + c));
    }

    static double relative(double normalC, double seasonC, double airC, boolean wet, boolean rain) {
        // Regional moisture supply tracks only part of the seasonal swing.
        // Daytime heating alone never adds vapour. Rain supplies additional moisture.
        double source = Math.clamp(normalC + .75 * seasonC, -40., 50.);
        double capacity = saturation(airC);
        double pa = (wet ? .60 : .25) * saturation(source);
        if (wet && rain) pa = Math.max(pa, .90 * capacity);
        return Math.min(1., pa / capacity);
    }

    public static double vapourPressurePa(double airC, double rh) {
        if (!(airC >= -40 && airC <= 50 && rh >= 0 && rh <= 1))
            throw new IllegalArgumentException("Expected -40..50 Celsius and fractional RH");
        return rh * saturation(airC);
    }

    /** Celsius. Completely dry air has no finite dew point. */
    public static double dewPointC(double airC, double rh) {
        double pa = vapourPressurePa(airC, rh);
        if (pa == 0) return Double.NEGATIVE_INFINITY;
        if (rh == 1) return airC;
        double log = Math.log(pa / 610.94);
        return Math.min(airC, 243.04 * log / (17.625 - log));
    }

    /** At or below the dew point. This is not a frost-point calculation. */
    public static boolean condensationRisk(double airC, double rh, double surfaceC) {
        if (!Double.isFinite(surfaceC)) throw new IllegalArgumentException("Invalid surface temperature");
        return surfaceC <= dewPointC(airC, rh);
    }
}
