package dev.xpotato.mc.weather;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** One counter per save. Tick boundaries and sleep signals are never persisted. */
final class CalendarData extends SavedData {
    private static final Factory<CalendarData> FACTORY = new Factory<>(CalendarData::new, CalendarData::load);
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
                level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT), slept, level.getDayTimePerTick())) {
            return days + 1;
        }
        return days;
    }

    static void before(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level && Level.OVERWORLD.equals(level.dimension())) {
            var data = get(level);
            data.start = level.getDayTime();
            data.slept = false;
            data.ticking = true;
        }
    }

    static void sleep(SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof ServerLevel level && Level.OVERWORLD.equals(level.dimension())) {
            get(level).slept = true;
        }
    }

    static void after(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && Level.OVERWORLD.equals(level.dimension())) {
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
