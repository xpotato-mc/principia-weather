package dev.xpotato.mc.weather;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WindMarker extends Block implements EntityBlock {
    static final IntegerProperty BEARING=IntegerProperty.create("bearing",0,15);
    static final IntegerProperty FORCE=IntegerProperty.create("force",0,3);
    static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("principia_weather");
    static final Supplier<WindMarker> WHEEL=BLOCKS.register("pinwheel",WindMarker::new);
    static final Supplier<WindMarker> VANE=BLOCKS.register("weather_vane",WindMarker::new);
    static final Supplier<WindMarker> SOCK=BLOCKS.register("windsock",WindMarker::new);
    private static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,"principia_weather");
    static final Supplier<BlockEntityType<Head>> HEAD=TYPES.register("wind_marker",()->
            BlockEntityType.Builder.of(Head::new,WHEEL.get(),VANE.get(),SOCK.get()).build(null));
    static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("principia_weather");
    static void install(IEventBus bus) {
        ITEMS.register("pinwheel",()->new BlockItem(WHEEL.get(),new Item.Properties()));
        ITEMS.register("weather_vane",()->new BlockItem(VANE.get(),new Item.Properties()));
        ITEMS.register("windsock",()->new BlockItem(SOCK.get(),new Item.Properties()));
        BLOCKS.register(bus);
        TYPES.register(bus);
        ITEMS.register(bus);
    }

    public static final class Head extends BlockEntity {
        double last=-1, yaw, spin, lift;
        public Head(BlockPos p,BlockState s){ super(HEAD.get(),p,s); }
    }
    private WindMarker() {
        super(Properties.of().noOcclusion().noCollission().strength(.5f).sound(SoundType.WOOD));
        registerDefaultState(defaultBlockState().setValue(BEARING,0).setValue(FORCE,0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        b.add(BEARING,FORCE);
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){ return new Head(p,s); }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter level,BlockPos p,CollisionContext c) {
        return box(3,0,3,13,16,13);
    }
    @Override protected boolean canSurvive(BlockState s,LevelReader level,BlockPos p) {
        return Block.canSupportCenter(level,p.below(),Direction.UP);
    }
    @Override protected void neighborChanged(BlockState s,Level level,BlockPos p,Block b,BlockPos from,boolean moving) {
        if (!level.isClientSide && !s.canSurvive(level,p)) level.destroyBlock(p,true);
    }
    @Override protected void onPlace(BlockState s,Level level,BlockPos p,BlockState old,boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(p,this,1);
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        var air=WeatherMod.sampleLocal(level,pos).orElse(null);
        double speed=air==null ? 0 : air.horizontalSpeedMps();
        int force=speed<.1 ? 0 : speed<2 ? 1 : speed<5 ? 2 : 3;
        int bearing=force==0 ? state.getValue(BEARING)
                : Math.floorMod((int)Math.round(Math.atan2(air.eastMps(),air.southMps())*8/Math.PI),16);
        var next=state.setValue(BEARING,bearing).setValue(FORCE,force);
        if (next!=state) level.setBlock(pos,next,Block.UPDATE_CLIENTS);
        level.scheduleTick(pos,this,10+random.nextInt(4));
    }
}
