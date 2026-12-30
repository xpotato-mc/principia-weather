package dev.xpotato.mc.weather;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

final class InstrumentItem extends Item {
    enum Kind { THERMO_HYGROMETER, ANEMOMETER, CALENDAR }
    private static final String KEY = "reading.principia_weather.";
    private final Kind kind;

    InstrumentItem(Kind kind) {
        super(new Item.Properties().stacksTo(1));
        this.kind = kind;
    }

    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                         List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.isSpectator() || !player.isAlive()) return InteractionResultHolder.pass(stack);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        player.displayClientMessage(read(server, player), true);
        player.getCooldowns().addCooldown(this, 10);
        return InteractionResultHolder.consume(stack);
    }

    private static Component stage(RegionalWeather sample, boolean snow) {
        if (snow && sample.stage()==RegionalWeather.Stage.LIGHT) return Component.translatable(KEY+"stage.light_snow");
        if (snow && sample.stage()==RegionalWeather.Stage.STEADY) return Component.translatable(KEY+"stage.snow");
        return Component.translatable(KEY + "stage." + sample.stage().name().toLowerCase(Locale.ROOT));
    }

    private Component read(ServerLevel level, Player player) {
        if (kind == Kind.CALENDAR) {
            var date = WeatherMod.calendar(level).orElse(null);
            if (date == null) return Component.translatable(KEY + "no_date");
            var season = Component.translatable(KEY + "season." + date.season().name().toLowerCase(Locale.ROOT));
            return Component.translatable(KEY + "date", date.year(), season, date.dayOfSeason());
        }

        var pos = player.blockPosition();
        if (kind == Kind.ANEMOMETER && player.isShiftKeyDown()) {
            var cloud = WeatherMod.cloudSignal(level,pos).orElse(null);
            var outlook = WeatherMod.outlook(level,pos).orElse(null);
            if (cloud == null || outlook == null) return Component.translatable(KEY + "no_air");
            return Component.translatable(KEY + (cloud.persistent() ? "cloud_sustained" : "cloud"),
                    InstrumentScale.percent(cloud.potential()), stage(outlook.now(),outlook.snow()), stage(outlook.later(),outlook.snow()));
        }
        var air = (kind == Kind.ANEMOMETER ? WeatherMod.sampleLocal(level,pos)
                : WeatherMod.sample(level,pos)).orElse(null);
        if (air == null) return Component.translatable(KEY + "no_air");
        if (kind == Kind.THERMO_HYGROMETER) {
            if (player.isShiftKeyDown()) {
                double c = air.kelvin() - 273.15;
                double rh = air.relativeHumidity();
                return Component.translatable(KEY + "moisture",
                        Math.round(10 * Moisture.dewPointC(c, rh)) / 10.0,
                        Math.round(Moisture.vapourPressurePa(c, rh)));
            }
            return Component.translatable(KEY + "climate", InstrumentScale.celsius(air.kelvin()),
                    InstrumentScale.percent(air.relativeHumidity()));
        }
        var from = InstrumentScale.from(air.eastMps(), air.southMps());
        if (from == InstrumentScale.From.CALM) return Component.translatable(KEY + "calm");
        var bearing = Component.translatable(KEY + "from." + from.name().toLowerCase(Locale.ROOT));
        return Component.translatable(KEY + "wind", bearing, InstrumentScale.speed(air.horizontalSpeedMps()));
    }
}
