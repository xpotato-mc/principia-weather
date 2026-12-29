package dev.xpotato.mc.weather;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

final class FlightEvents {
    private static TagKey<EntityType<?>> tag(String name) {
        return TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.fromNamespaceAndPath("principia_weather",name));
    }
    private static final TagKey<EntityType<?>> LIGHT=tag("wind_light"), MEDIUM=tag("wind_medium"),
            HEAVY=tag("wind_heavy"), BULLET=tag("wind_bullet");
    static void before(EntityTickEvent.Pre event) {
        var e=event.getEntity();
        if (!(e.level() instanceof ServerLevel level) || e instanceof net.minecraft.world.entity.LivingEntity) return;
        var type=e.getType();
        double drag=type.is(BULLET)?.00008:type.is(HEAVY)?.0007:type.is(MEDIUM)?.003:type.is(LIGHT)?.009:0;
        if (drag==0 || e.isPassenger() || e.onGround() || e.isInWater() || e.isInLava() || e.noPhysics) return;
        var v=e.getDeltaMovement();
        if (v.lengthSqr()<1e-7) return;
        var pos=e.blockPosition();
        var air=WeatherMod.sample(level,pos).orElse(null);
        if (air==null) return;
        double x=air.eastMps(), z=air.southMps(), speed=Math.hypot(x,z);
        if (speed<.1) return;
        for(int i=1;i<=6;i++){
            var p=pos.offset((int)Math.round(-i*x/speed),0,(int)Math.round(-i*z/speed));
            var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
            if(chunk==null || chunk.getBlockState(p).isSolidRender(level,p)) return;
        }
        var d=Flight.impulse(v.x,v.y,v.z,x,z,drag);
        e.setDeltaMovement(v.add(d.x(),0,d.z()));
    }
}
