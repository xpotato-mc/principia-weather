package dev.xpotato.mc.weather;

import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;

/** Model projected onto eight bearings at 160 m, starting east and turning south. */
public final class HorizonEvent extends Event {
    public final Level level;
    public final float present, approaching;
    public final boolean snow;
    private final long sectors;

    HorizonEvent(Level level,long sectors,float present,float approaching,boolean snow) {
        this.level=level;
        this.sectors=sectors;
        this.present=present;
        this.approaching=approaching;
        this.snow=snow;
    }
    public float cover(int i) { return ((sectors >>> (8*i)) & 15)/15f; }
    public float rain(int i) { return ((sectors >>> (8*i+4)) & 15)/15f; }
}
