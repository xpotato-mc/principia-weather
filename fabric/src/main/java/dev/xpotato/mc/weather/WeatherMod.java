package dev.xpotato.mc.weather;

import dev.xpotato.mc.domain.Atmosphere;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.Level;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
public final class WeatherMod implements net.fabricmc.api.ModInitializer {
    private static final WeakHashMap<ServerLevel,WeatherGrid> grids=new WeakHashMap<>();

    static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("principia_weather",path);}
    static void item(String path,Item item){
        Registry.register(BuiltInRegistries.ITEM,id(path),item);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(g->g.accept(item));
    }
    private static double amplitudeC;
    public void onInitialize(){
        var config=new java.util.Properties();
        var path=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("principia-weather.properties");
        if(java.nio.file.Files.exists(path)) try(var in=java.nio.file.Files.newBufferedReader(path)){
            config.load(in);
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
        amplitudeC=Double.parseDouble(config.getProperty("seasonalAmplitudeC","0"));
        if(!(amplitudeC>=0 && amplitudeC<=20)) throw new IllegalArgumentException("seasonalAmplitudeC");
        WeatherSync.install();
        WindMarker.install();
        item("thermo_hygrometer",new InstrumentItem(InstrumentItem.Kind.THERMO_HYGROMETER));
        item("anemometer",new InstrumentItem(InstrumentItem.Kind.ANEMOMETER));
        item("calendar",new InstrumentItem(InstrumentItem.Kind.CALENDAR));
        ServerWorldEvents.UNLOAD.register((server,level)->grids.remove(level));
        ServerTickEvents.START_WORLD_TICK.register(level->{
            CalendarData.before(level);
            for(var entity:level.getAllEntities()) FlightEvents.before(entity);
        });
        ServerTickEvents.END_WORLD_TICK.register(level->{
            CalendarData.after(level);
            for(var player:level.players()) WeatherSync.after(player);
        });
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
        double amplitude = seasonal ? amplitudeC : 0.0;
        double season = amplitude > 0 ? CalendarData.read(level).seasonalOffsetC(amplitude) : 0;
        double c = Math.clamp(normal + 3*day - (rain ? 2 : 0) + season, -40., 50.);
        double rh = Moisture.relative(normal, season, c, wet, rain);
        return Optional.of(new Atmosphere(tick,273.15+c,
                wind.seaPa()*Math.exp(-height/8434.),rh,wind.east(),0,wind.south()));
    }
}
