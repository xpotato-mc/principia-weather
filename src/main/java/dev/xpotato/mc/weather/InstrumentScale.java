package dev.xpotato.mc.weather;

/** Display scales only. Equipment and crops must use the unrounded atmosphere. */
final class InstrumentScale {
    private InstrumentScale() {}

    enum From { N, NE, E, SE, S, SW, W, NW, CALM }
    private static final From[] ROSE = From.values();

    static double celsius(double kelvin) {
        return Math.round((kelvin - 273.15) * 10) / 10.0;
    }

    static int percent(double relativeHumidity) {
        return (int) Math.round(relativeHumidity * 100);
    }

    // Keep the indicated wind on the correct side of the 2, 5 and 16 m/s mill thresholds.
    static double speed(double horizontalMps) {
        return Math.floor(horizontalMps * 10) / 10.0;
    }

    /** Flow vector is east/south. Bearing is clockwise from north towards its source. */
    static From from(double east, double south) {
        if (speed(Math.hypot(east, south)) == 0) return From.CALM;
        var sector = Math.round(Math.atan2(-east, south) / (Math.PI / 4));
        return ROSE[Math.floorMod(sector, 8)];
    }
}
