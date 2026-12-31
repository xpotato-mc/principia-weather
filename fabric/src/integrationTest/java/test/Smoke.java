package test;
import net.minecraft.gametest.framework.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import dev.xpotato.mc.weather.WeatherMod;
public class Smoke implements FabricGameTest {
    @GameTest(template=FabricGameTest.EMPTY_STRUCTURE)
    public void integration(GameTestHelper h) {
        long blocks=BuiltInRegistries.BLOCK.keySet().stream().filter(k->k.getNamespace().equals("xpotato_core")).count();
        h.assertTrue(blocks==126,"Expected 126 ore and storage blocks");
        for(String id:new String[]{"anemometer","calendar","thermo_hygrometer","pinwheel","weather_vane","windsock"})
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("principia_weather:"+id)),id);
        h.assertTrue(WeatherMod.calendar(h.getLevel()).isPresent(),"calendar");
        h.assertTrue(WeatherMod.sampleLocal(h.getLevel(),h.absolutePos(net.minecraft.core.BlockPos.ZERO)).isPresent(),"wind");
        h.succeed();
    }
}
