package dev.xpotato.mc.weather;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import net.minecraft.server.level.ServerPlayer;



import net.fabricmc.fabric.api.networking.v1.*;
final class WeatherSync {
    static void install(){
        PayloadTypeRegistry.playS2C().register(Local.ID,Local.CODEC);
        PayloadTypeRegistry.playS2C().register(Sky.ID,Sky.CODEC);
        PayloadTypeRegistry.playS2C().register(Ring.ID,Ring.CODEC);
    }
    record Local(float east, float south, float degrees, float humidity, int day)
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

    record Sky(float cover, float intensity, boolean snow) implements CustomPacketPayload {
        static final Type<Sky> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("principia_weather","sky"));
        static final StreamCodec<RegistryFriendlyByteBuf,Sky> CODEC = StreamCodec.of(
                (b,v) -> b.writeFloat(v.cover).writeFloat(v.intensity).writeBoolean(v.snow),
                b -> new Sky(b.readFloat(),b.readFloat(),b.readBoolean()));
        @Override public Type<Sky> type() { return ID; }
    }

    record Ring(long sectors,float present,float later,boolean snow) implements CustomPacketPayload {
        static final Type<Ring> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("principia_weather","horizon"));
        static final StreamCodec<RegistryFriendlyByteBuf,Ring> CODEC = StreamCodec.of(
                (b,v) -> b.writeLong(v.sectors).writeFloat(v.present).writeFloat(v.later).writeBoolean(v.snow),
                b -> new Ring(b.readLong(),b.readFloat(),b.readFloat(),b.readBoolean()));
        @Override public Type<Ring> type() { return ID; }
    }

    static void after(ServerPlayer player) {
        if(player.tickCount%10!=0 || player.connection==null || !ServerPlayNetworking.canSend(player,Local.ID)) return;
        var level = player.serverLevel();
        if (player.tickCount%20==0 && ServerPlayNetworking.canSend(player,Sky.ID)) {
            WeatherMod.outlook(level,player.blockPosition()).ifPresent(view -> {
                    ServerPlayNetworking.send(player,new Sky((float)view.now().cover(),
                            (float)view.now().intensity(),view.snow()));
                    if (ServerPlayNetworking.canSend(player,Ring.ID))
                        ServerPlayNetworking.send(player,new Ring(WeatherMod.horizon(level,player.blockPosition()),
                                (float)view.now().intensity(),(float)view.later().intensity(),view.snow()));
            });
        }
        var air = WeatherMod.sampleLocal(level,player.blockPosition()).orElse(null);
        int day = player.tickCount % 20 == 0 ? WeatherMod.calendar(level).map(WorldCalendar::dayOfYear).orElse(0) : 0;
        ServerPlayNetworking.send(player,new Local(
            air == null ? 0 : (float)air.eastMps(), air == null ? 0 : (float)air.southMps(),
            air == null ? Float.NaN : (float)(air.kelvin()-273.15),
            air == null ? Float.NaN : (float)air.relativeHumidity(), day));
    }
}
