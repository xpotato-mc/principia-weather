package dev.xpotato.mc.weather;

/**
 * The solar clock may jump. Dates instead count observed dawns since Weather was installed.
 * Calendar labels start at one. The weather grid uses only monotonic game time.
 */
public record WorldCalendar(long gameTime, long dayTime, long elapsedDays) {
    public enum Season { SPRING, SUMMER, AUTUMN, WINTER }

    public static final int TICKS_PER_DAY = 24_000;
    public static final int DAYS_PER_SEASON = 24;
    public static final int DAYS_PER_YEAR = 4 * DAYS_PER_SEASON;

    public WorldCalendar {
        if (gameTime < 0 || elapsedDays < 0) throw new IllegalArgumentException("Negative elapsed time");
    }

    public static WorldCalendar at(long gameTime, long dayTime, long elapsedDays) {
        return new WorldCalendar(gameTime, dayTime, elapsedDays);
    }

    public int tickOfDay() { return Math.floorMod(dayTime, TICKS_PER_DAY); }

    public long year() { return elapsedDays / DAYS_PER_YEAR + 1; }

    public int dayOfYear() { return (int) (elapsedDays % DAYS_PER_YEAR) + 1; }

    public int dayOfSeason() { return (int) (elapsedDays % DAYS_PER_SEASON) + 1; }

    public Season season() {
        return switch ((dayOfYear() - 1) / DAYS_PER_SEASON) {
            case 0 -> Season.SPRING;
            case 1 -> Season.SUMMER;
            case 2 -> Season.AUTUMN;
            default -> Season.WINTER;
        };
    }

    /** Positive in midsummer, negative in midwinter. Reduce to one year before conversion. */
    public double seasonalOffsetC(double amplitudeC) {
        double days = dayOfYear() - 1 + (double) tickOfDay() / TICKS_PER_DAY;
        return amplitudeC * Math.sin(2 * Math.PI * (days - DAYS_PER_SEASON / 2.0) / DAYS_PER_YEAR);
    }

    /** Inspect only a single vanilla tick, never the gap between two level ticks. */
    static boolean crossedDawn(long before, long after, boolean daylight, boolean slept, float rate) {
        if (!daylight || after <= before
                || Math.floorDiv(after, TICKS_PER_DAY) == Math.floorDiv(before, TICKS_PER_DAY)) return false;
        if (slept) return true;
        // Vanilla uses a negative rate. NeoForge may advance the solar clock by a fractional rate.
        long delta = after - before;
        return delta > 0 && delta <= (rate < 0 ? 1 : Math.ceil(rate));
    }
}
