package dev.xpotato.mc.weather;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="principia_weather",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class MarkerRenderer implements BlockEntityRenderer<WindMarker.Head> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(WindMarker.HEAD.get(),MarkerRenderer::new);
    }
    private final BlockRenderDispatcher blocks;
    private MarkerRenderer(BlockEntityRendererProvider.Context ctx){ blocks=ctx.getBlockRenderDispatcher(); }

    private record Parts(BlockRenderDispatcher blocks,PoseStack pose,MultiBufferSource output,int light,int overlay) {
        void part(Block material,float x,float y,float z,float w,float h,float d) {
            pose.pushPose();
            pose.translate(x-w/2,y-h/2,z-d/2);
            pose.scale(w,h,d);
            blocks.renderSingleBlock(material.defaultBlockState(),pose,output,light,overlay);
            pose.popPose();
        }
    }
    @Override public void render(WindMarker.Head head,float partial,PoseStack pose,MultiBufferSource output,int light,int overlay) {
        var state=head.getBlockState();
        double now=head.getLevel().getGameTime()+(double)partial;
        double dt=head.last<0 ? 0 : Math.clamp(now-head.last,0.,4.);
        int force=state.getValue(WindMarker.FORCE);
        double target=state.getValue(WindMarker.BEARING)*22.5;
        if(head.last<0){ head.yaw=target; head.lift=force; }
        head.last=now;
        head.yaw+=net.minecraft.util.Mth.wrapDegrees(target-head.yaw)*(1-Math.exp(-.32*dt));
        head.lift+=(force-head.lift)*(1-Math.exp(-.23*dt));
        head.spin=(head.spin+dt*head.lift*6)%360;
        pose.pushPose();
        pose.translate(.5,.6875,.5);
        pose.mulPose(Axis.YP.rotationDegrees((float)head.yaw));
        pose.scale(.0625f,.0625f,.0625f);
        var p=new Parts(blocks,pose,output,light,overlay);
        if(state.is(WindMarker.WHEEL.get())) {
            pose.translate(0,0,-2);
            pose.mulPose(Axis.ZP.rotationDegrees((float)head.spin));
            for(int i=0;i<4;i++) {
                p.part(i%2==0?Blocks.RED_WOOL:Blocks.WHITE_WOOL,.8f,2.6f,0,2.2f,4.2f,.45f);
                pose.mulPose(Axis.ZP.rotationDegrees(90));
            }
            p.part(Blocks.OAK_PLANKS,0,0,.2f,2,2,3);
        } else if(state.is(WindMarker.VANE.get())) {
            var wood=Blocks.DARK_OAK_PLANKS;
            p.part(wood,0,0,0,1,1,13);
            p.part(wood,0,1.8f,0,2,3,5);
            p.part(wood,0,3,-2,2,3,2);
            p.part(Blocks.RED_WOOL,0,4.8f,-2,1,1,2);
            p.part(Blocks.YELLOW_WOOL,0,3.4f,-3.8f,1,1,1.7f);
            p.part(wood,0,3,3,1,2,2);
            p.part(wood,0,4,4,1,1,2);
            p.part(wood,0,0,5,1,3,2);
        } else {
            pose.translate(0,0,1);
            pose.mulPose(Axis.XP.rotationDegrees((float)(85-26*head.lift)));
            for(int i=0;i<5;i++) {
                pose.mulPose(Axis.YP.rotationDegrees((float)(head.lift*2*Math.sin(now*.47-i))));
                float width=3.5f-.45f*i;
                p.part(i%2==0?Blocks.RED_WOOL:Blocks.WHITE_WOOL,0,0,.65f,width,width,1.32f);
                pose.translate(0,0,1.3);
            }
        }
        pose.popPose();
    }
}
