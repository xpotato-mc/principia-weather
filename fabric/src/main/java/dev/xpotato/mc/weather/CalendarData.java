package dev.xpotato.mc.weather;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** One counter per save. Tick boundaries and sleep signals are never persisted. */
final class CalendarData extends SavedData {
    private static final Factory<CalendarData> FACTORY = new Factory<>(CalendarData::new, CalendarData::load,null);
    private long days;
    private long start;
    private boolean slept;
    private boolean ticking;

    private static CalendarData load(CompoundTag tag, HolderLookup.Provider lookup) {
        var data = new CalendarData();
        data.days = Math.max(0, tag.getLong("Days"));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        tag.putLong("Days", days);
        return tag;
    }

    private static CalendarData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(FACTORY, "principia_weather_calendar");
    }

    static WorldCalendar read(ServerLevel overworld) {
        return WorldCalendar.at(overworld.getGameTime(), overworld.getDayTime(), get(overworld).effectiveDays(overworld));
    }

    // Player ticks may sample the new morning before LevelTickEvent.Post commits it.
    private long effectiveDays(ServerLevel level) {
        if (ticking && days < Long.MAX_VALUE && WorldCalendar.crossedDawn(start, level.getDayTime(),
                level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT), slept, -1f)) {
            return days + 1;
        }
        return days;
    }

    static void before(ServerLevel level) {
        if (Level.OVERWORLD.equals(level.dimension())) {
            var data = get(level);
            data.start = level.getDayTime();
            data.slept = level.players().stream().anyMatch(p -> p.isSleepingLongEnough());
            data.ticking = true;
        }
    }

    static void after(ServerLevel level) {
        if (Level.OVERWORLD.equals(level.dimension())) {
            var data = get(level);
            long next = data.effectiveDays(level);
            data.ticking = false;
            if (next != data.days) {
                data.days = next;
                data.setDirty();
            }
        }
    }
}
