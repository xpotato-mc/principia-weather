package dev.xpotato.mc.weather;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;


final class WeatherSync {
    static void install(IEventBus bus) {
        bus.addListener(WeatherSync::register);
        NeoForge.EVENT_BUS.addListener(WeatherSync::after);
    }

    private record Local(float east, float south, float degrees, float humidity, int day)
            implements CustomPacketPayload {
        static final Type<Local> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("principia_weather","local"));
        static final StreamCodec<RegistryFriendlyByteBuf,Local> CODEC = StreamCodec.of(
            (b,v) -> {
                b.writeFloat(v.east).writeFloat(v.south).writeByte(v.day);
                if (v.day != 0) b.writeFloat(v.degrees).writeFloat(v.humidity);
            }, b -> {
                float east = b.readFloat(), south = b.readFloat();
                int day = b.readUnsignedByte();
                return day == 0 ? new Local(east,south,Float.NaN,Float.NaN,0)
                    : new Local(east,south,b.readFloat(),b.readFloat(),day);
            });
        @Override public Type<Local> type() { return ID; }
    }

    private record Sky(float cover, float intensity, boolean snow) implements CustomPacketPayload {
        static final Type<Sky> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("principia_weather","sky"));
        static final StreamCodec<RegistryFriendlyByteBuf,Sky> CODEC = StreamCodec.of(
                (b,v) -> b.writeFloat(v.cover).writeFloat(v.intensity).writeBoolean(v.snow),
                b -> new Sky(b.readFloat(),b.readFloat(),b.readBoolean()));
        @Override public Type<Sky> type() { return ID; }
    }

    private record Ring(long sectors,float present,float later,boolean snow) implements CustomPacketPayload {
        static final Type<Ring> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("principia_weather","horizon"));
        static final StreamCodec<RegistryFriendlyByteBuf,Ring> CODEC = StreamCodec.of(
                (b,v) -> b.writeLong(v.sectors).writeFloat(v.present).writeFloat(v.later).writeBoolean(v.snow),
                b -> new Ring(b.readLong(),b.readFloat(),b.readFloat(),b.readBoolean()));
        @Override public Type<Ring> type() { return ID; }
    }

    private static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(Ring.ID,Ring.CODEC,(msg,ctx) -> {
            if (!(msg.present>=0 && msg.present<=1 && msg.later>=0 && msg.later<=1)) return;
            var level=ctx.player().level();
            if (net.minecraft.world.level.Level.OVERWORLD.equals(level.dimension()))
                NeoForge.EVENT_BUS.post(new HorizonEvent(level,msg.sectors,msg.present,msg.later,msg.snow));
        });
        event.registrar("1").optional().playToClient(Sky.ID,Sky.CODEC,(msg,ctx) -> {
            if (!(msg.cover>=0 && msg.cover<=1 && msg.intensity>=0 && msg.intensity<=msg.cover)) return;
            if (net.minecraft.world.level.Level.OVERWORLD.equals(ctx.player().level().dimension()))
                NeoForge.EVENT_BUS.post(new RegionalWeatherEvent(ctx.player().level(),
                        new RegionalWeather(msg.cover,msg.intensity),msg.snow));
        });
        event.registrar("1").optional().playToClient(Local.ID,Local.CODEC,(msg,ctx) -> {
            if (msg.day > 96 || !Float.isFinite(msg.east) || !Float.isFinite(msg.south)) return;
            NeoForge.EVENT_BUS.post(new LocalWeatherEvent(ctx.player().level(),msg.east,msg.south,
                msg.degrees,msg.humidity,msg.day));
        });
    }

    private static void after(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0
                || player.connection == null || player.connection.getConnection().channel() == null
                || !NetworkRegistry.hasChannel(player.connection,Local.ID.id())) return;
        var level = player.serverLevel();
        if (player.tickCount%20==0 && NetworkRegistry.hasChannel(player.connection,Sky.ID.id())) {
            WeatherMod.outlook(level,player.blockPosition()).ifPresent(view -> {
                    PacketDistributor.sendToPlayer(player,new Sky((float)view.now().cover(),
                            (float)view.now().intensity(),view.snow()));
                    if (NetworkRegistry.hasChannel(player.connection,Ring.ID.id()))
                        PacketDistributor.sendToPlayer(player,new Ring(WeatherMod.horizon(level,player.blockPosition()),
                                (float)view.now().intensity(),(float)view.later().intensity(),view.snow()));
            });
        }
        var air = WeatherMod.sampleLocal(level,player.blockPosition()).orElse(null);
        int day = player.tickCount % 20 == 0 ? WeatherMod.calendar(level).map(WorldCalendar::dayOfYear).orElse(0) : 0;
        PacketDistributor.sendToPlayer(player,new Local(
            air == null ? 0 : (float)air.eastMps(), air == null ? 0 : (float)air.southMps(),
            air == null ? Float.NaN : (float)(air.kelvin()-273.15),
            air == null ? Float.NaN : (float)air.relativeHumidity(), day));
    }
}
