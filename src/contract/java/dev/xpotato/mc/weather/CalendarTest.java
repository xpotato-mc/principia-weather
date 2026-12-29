package dev.xpotato.mc.weather;

import static dev.xpotato.mc.weather.WorldCalendar.*;

public final class CalendarTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        for (int d = 0; d < DAYS_PER_YEAR; d++) {
            var date = at(0, 0, d);
            double value = date.seasonalOffsetC(8);
            check(date.seasonalOffsetC(0) == 0 && Math.abs(value) <= 8, "disabled and bounded");
            check(value == at(1, 24000, d + DAYS_PER_YEAR).seasonalOffsetC(8), "annual repeat");
            check(Math.abs(value + at(0, 0, d + 48).seasonalOffsetC(8)) < 1e-12, "opposite seasons");
            double last = at(0, 23999, d).seasonalOffsetC(8);
            check(Math.abs(last - at(0, 0, d + 1).seasonalOffsetC(8)) < 0.000023, "continuous dawn");
        }
        check(at(0, 0, 36).seasonalOffsetC(8) == 8 && at(0, 0, 84).seasonalOffsetC(8) == -8, "peaks");
        check(at(0, 0, 12).seasonalOffsetC(8) == 0, "spring midpoint");
        var start = WorldCalendar.at(0, 0, 0);
        check(start.year() == 1 && start.dayOfYear() == 1 && start.dayOfSeason() == 1,
                "one-based calendar");
        check(start.tickOfDay() == 0 && start.season() == Season.SPRING, "spring dawn");
        var seasons = Season.values();
        for (int day = 0; day < 3 * DAYS_PER_YEAR; ++day) {
            long dawn = (long) day * TICKS_PER_DAY;
            var date = WorldCalendar.at(dawn, dawn, day);
            check(date.year() == day / DAYS_PER_YEAR + 1, "year");
            check(date.dayOfYear() == day % DAYS_PER_YEAR + 1, "day of year");
            check(date.season() == seasons[day / DAYS_PER_SEASON % seasons.length], "season");
            check(date.dayOfSeason() == day % DAYS_PER_SEASON + 1, "day of season");
            var end = WorldCalendar.at(dawn + 23999, dawn + 23999, day);
            check(end.season() == date.season() && end.dayOfYear() == date.dayOfYear()
                    && end.tickOfDay() == 23999, "last tick before dawn");
        }
        check(DAYS_PER_SEASON == 24 && DAYS_PER_YEAR == 96, "season length");
        check(crossedDawn(23999, 24000, true, false, -1), "natural dawn");
        check(crossedDawn(23998, 24001, true, false, 2.5f), "accelerated clock");
        check(!crossedDawn(23999, 23999, true, false, .5f), "fractional clock");
        check(!crossedDawn(13000, 24001, true, false, -1), "command jump");
        check(!crossedDawn(96000, 0, true, false, -1), "command rewind");
        check(crossedDawn(13000, 24001, true, true, -1), "sleep");
        check(!crossedDawn(24001, 24002, true, false, -1), "no second dawn");
        check(!crossedDawn(13000, 24001, false, true, -1), "paused daylight cycle");
        check(!crossedDawn(13000, 16001, true, true, -1), "modified wake before dawn");
        var sleep = WorldCalendar.at(13001, 24000, 1);
        check(sleep.gameTime() == 13001 && sleep.tickOfDay() == 0 && sleep.dayOfYear() == 2,
                "sleep does not grant elapsed ticks");
        check(WorldCalendar.at(24001, 0, 24).dayOfYear() == 25, "solar clock reset");
        check(WorldCalendar.at(24001, -1, 0).tickOfDay() == 23999, "negative solar tick");
        check(WorldCalendar.at(Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE).year() > Integer.MAX_VALUE, "long ticks");
        try {
            WorldCalendar.at(-1, 0, 0);
            throw new AssertionError("negative elapsed time accepted");
        } catch (IllegalArgumentException expected) {}
        System.out.println("WorldCalendar checks passed");
    }
}
