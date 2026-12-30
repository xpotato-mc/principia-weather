package dev.xpotato.mc.weather;

import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;

/** Client-side model at the player, not observed precipitation. Discard on level change. */
public final class RegionalWeatherEvent extends Event {
    public final Level level;
    public final RegionalWeather model;
    public final boolean snow;

    RegionalWeatherEvent(Level level, RegionalWeather model, boolean snow) {
        this.level=level;
        this.model=model;
        this.snow=snow;
    }
}
