package dev.xpotato.mc.weather;

import dev.xpotato.mc.domain.Atmosphere;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

@Mod("principia_weather")
public final class WeatherMod {
    private static final WeakHashMap<ServerLevel,WeatherGrid> grids=new WeakHashMap<>();

    private static final net.neoforged.neoforge.common.ModConfigSpec.DoubleValue AMPLITUDE;
    private static final net.neoforged.neoforge.common.ModConfigSpec CONFIG;
    static {
        var builder = new net.neoforged.neoforge.common.ModConfigSpec.Builder();
        AMPLITUDE = builder.comment("Seasonal outdoor temperature amplitude in degrees Celsius. 0 disables it. Try 8 for a 16 degree annual range.")
                .defineInRange("seasonalAmplitudeC", 0.0, 0.0, 20.0);
        CONFIG = builder.build();
    }

    public WeatherMod(IEventBus bus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, CONFIG, "principia-weather-server.toml");
        WeatherSync.install(bus);
        WindMarker.install(bus);
        var items = DeferredRegister.createItems("principia_weather");
        var climate = items.register("thermo_hygrometer", () -> new InstrumentItem(InstrumentItem.Kind.THERMO_HYGROMETER));
        var wind = items.register("anemometer", () -> new InstrumentItem(InstrumentItem.Kind.ANEMOMETER));
        var calendar = items.register("calendar", () -> new InstrumentItem(InstrumentItem.Kind.CALENDAR));
        items.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(climate.get());
                event.accept(wind.get());
                event.accept(calendar.get());
                WindMarker.ITEMS.getEntries().forEach(entry -> event.accept(entry.get()));
            }
        });
        NeoForge.EVENT_BUS.addListener(WeatherMod::unload);
        NeoForge.EVENT_BUS.addListener(FlightEvents::before);
        NeoForge.EVENT_BUS.addListener(CalendarData::before);
        NeoForge.EVENT_BUS.addListener(CalendarData::sleep);
        NeoForge.EVENT_BUS.addListener(CalendarData::after);
    }

    private static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) grids.remove(level);
    }

    /** Every dimension shares the overworld calendar, independent of local atmosphere support. */
    public static Optional<WorldCalendar> calendar(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Server thread required");
        return Optional.ofNullable(level.getServer().overworld()).map(CalendarData::read);
    }

    /** Regional outdoor estimate only. No shelter, roof, machinery or player effects. */
    public static Optional<Atmosphere> sample(ServerLevel level, BlockPos pos) {
        return sample(level, pos, true);
    }

    /** Resolved at the observation point, never fed back into the regional grid. */
    public static Optional<Atmosphere> sampleLocal(ServerLevel level, BlockPos pos) {
        return sample(level,pos).map(air -> {
            var cursor = new BlockPos.MutableBlockPos();
            var flow = LocalWind.resolve(air.eastMps(),air.southMps(),(dx,dy,dz) -> {
                cursor.setWithOffset(pos,dx,dy,dz);
                if (!level.isInWorldBounds(cursor)) return LocalWind.Cell.UNKNOWN;
                var chunk = level.getChunkSource().getChunkNow(cursor.getX()>>4,cursor.getZ()>>4);
                if (chunk==null) return LocalWind.Cell.UNKNOWN;
                var state = chunk.getBlockState(cursor);
                return state.isCollisionShapeFullBlock(level,cursor) || !state.getFluidState().isEmpty()
                        ? LocalWind.Cell.BLOCKED : LocalWind.Cell.OPEN;
            });
            return new Atmosphere(air.tick(),air.kelvin(),air.pressurePa(),air.relativeHumidity(),
                    flow.east(),flow.up(),flow.south());
        });
    }

    /** Current humidity and recent pressure history, not a forecast of vanilla rain. */
    public static Optional<CloudSignal> cloudSignal(ServerLevel level, BlockPos pos) {
        return sample(level,pos).map(air -> CloudSignal.sample(grids.get(level),
                pos.getX(),pos.getZ(),air.tick(),air.relativeHumidity()));
    }

    /** For consumers that exclude seasonal effects while retaining daylight and precipitation. */
    public static Optional<Atmosphere> sampleWithoutSeasons(ServerLevel level, BlockPos pos) {
        return sample(level, pos, false);
    }

    public record Outlook(RegionalWeather now, RegionalWeather later, boolean snow) {}

    /** Independent of the vanilla rain switch so a global shower cannot generate its own signal. */
    public static Optional<Outlook> outlook(ServerLevel level, BlockPos pos) {
        return sample(level,pos,true,false).map(air -> {
            var grid = grids.get(level);
            int x=pos.getX(), z=pos.getZ();
            var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
            boolean wet=chunk.getNoiseBiome(x>>2,pos.getY()>>2,z>>2).value().hasPrecipitation();
            double rh=air.relativeHumidity();
            return new Outlook(RegionalWeather.sample(grid,x,z,air.tick(),rh,wet),
                    RegionalWeather.sample(grid,x,z,air.tick()+RegionalWeather.OUTLOOK_TICKS,rh,wet), air.kelvin() <= 273.15);
        });
    }

    static long horizon(ServerLevel level,BlockPos pos) {
        return sample(level,pos,true,false).map(a -> Horizon.sample(grids.get(level),pos.getX(),pos.getZ(),
                a.tick(),a.relativeHumidity())).orElse(0L);
    }

    private static Optional<Atmosphere> sample(ServerLevel level, BlockPos pos, boolean seasonal) {
        return sample(level,pos,seasonal,true);
    }

    private static Optional<Atmosphere> sample(ServerLevel level, BlockPos pos, boolean seasonal, boolean vanillaRain) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Server thread required");
        if (!Level.OVERWORLD.equals(level.dimension()) || !level.isInWorldBounds(pos)) return Optional.empty();
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if (chunk==null) return Optional.empty();
        // Biome blending via Level#getBiome may touch a neighbouring chunk.
        var biome=chunk.getNoiseBiome(pos.getX()>>2,pos.getY()>>2,pos.getZ()>>2).value();
        var grid=grids.computeIfAbsent(level,l->new WeatherGrid(l.getSeed(),l.dimension().location().toString()));
        long tick=level.getGameTime();
        var wind=grid.sample(pos.getX(),pos.getZ(),tick);
        int height=pos.getY()-level.getSeaLevel();
        boolean wet=biome.hasPrecipitation();
        boolean rain=vanillaRain && wet && level.isRaining();
        double day=Math.cos((level.getDayTime()%24000-6000)*Math.PI/12000);
        double normal = 5 + 18 * biome.getBaseTemperature() - .0065 * height;
        double amplitude = seasonal ? AMPLITUDE.get() : 0.0;
        double season = amplitude > 0 ? CalendarData.read(level).seasonalOffsetC(amplitude) : 0;
        double c = Math.clamp(normal + 3*day - (rain ? 2 : 0) + season, -40., 50.);
        double rh = Moisture.relative(normal, season, c, wet, rain);
        return Optional.of(new Atmosphere(tick,273.15+c,
                wind.seaPa()*Math.exp(-height/8434.),rh,wind.east(),0,wind.south()));
    }
}
