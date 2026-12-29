package dev.xpotato.mc.weather;

import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;

/** Client game thread. Horizontal m/s, Celsius, fractional RH. Day 0 means wind only.
 * Missing climate in other dimensions is represented by NaN. */
public final class LocalWeatherEvent extends Event {
    public final Level level;
    public final float east, south, degrees, humidity;
    public final int day;

    LocalWeatherEvent(Level level, float east, float south, float degrees, float humidity, int day) {
        this.level = level;
        this.east = east;
        this.south = south;
        this.degrees = degrees;
        this.humidity = humidity;
        this.day = day;
    }
}
