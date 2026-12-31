package dev.xpotato.mc.weather;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.*;
import java.util.function.Consumer;
public final class WeatherClient implements net.fabricmc.api.ClientModInitializer {
    public interface Listener { void accept(Object event); }
    public static final Event<Listener> EVENT=EventFactory.createArrayBacked(Listener.class,
        listeners->event->{for(var listener:listeners) listener.accept(event);});
    public void onInitializeClient(){
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(WindMarker.HEAD.get(),MarkerRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(WeatherSync.Ring.ID,(msg,ctx) -> {
            if (!(msg.present()>=0 && msg.present()<=1 && msg.later()>=0 && msg.later()<=1)) return;
            var level=ctx.player().level();
            if (net.minecraft.world.level.Level.OVERWORLD.equals(level.dimension()))
                EVENT.invoker().accept(new HorizonEvent(level,msg.sectors(),msg.present(),msg.later(),msg.snow()));
        });
        ClientPlayNetworking.registerGlobalReceiver(WeatherSync.Sky.ID,(msg,ctx) -> {
            if (!(msg.cover()>=0 && msg.cover()<=1 && msg.intensity()>=0 && msg.intensity()<=msg.cover())) return;
            if (net.minecraft.world.level.Level.OVERWORLD.equals(ctx.player().level().dimension()))
                EVENT.invoker().accept(new RegionalWeatherEvent(ctx.player().level(),
                        new RegionalWeather(msg.cover(),msg.intensity()),msg.snow()));
        });
        ClientPlayNetworking.registerGlobalReceiver(WeatherSync.Local.ID,(msg,ctx) -> {
            if (msg.day() > 96 || !Float.isFinite(msg.east()) || !Float.isFinite(msg.south())) return;
            EVENT.invoker().accept(new LocalWeatherEvent(ctx.player().level(),msg.east(),msg.south(),
                msg.degrees(),msg.humidity(),msg.day()));
        });
    }

}
