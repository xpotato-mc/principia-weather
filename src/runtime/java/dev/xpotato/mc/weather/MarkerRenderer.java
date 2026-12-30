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

    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(WindMarker.Head head) {
        var bounds=new net.minecraft.world.phys.AABB(head.getBlockPos());
        return head.getBlockState().is(WindMarker.SOCK.get()) ? bounds.inflate(.32,0,.32) : bounds;
    }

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
            // The beak and the stepped point of the arrow both face local -Z.
            for (var piece : VaneModel.PARTS)
                p.part(piece.block(),0,piece.y(),piece.z(),piece.width(),piece.height(),piece.length());
        } else {
            // Offset the swivel so even a limp sleeve clears the mast.
            p.part(Blocks.DARK_OAK_PLANKS,0,0,1.15f,.65f,.65f,2.8f);
            pose.translate(0,0,2.3);
            pose.mulPose(Axis.XP.rotationDegrees((float)(88-27*head.lift)));
            for(int i=0;i<7;i++) {
                double wave=now*.47-i*.92;
                pose.mulPose(Axis.YP.rotationDegrees((float)(head.lift*(.55+.21*i)*Math.sin(wave))));
                // More sag at the free end, strongest in a light breeze.
                double bend=head.lift*(3-head.lift)*1.45 + .24*head.lift*Math.cos(wave);
                pose.mulPose(Axis.XP.rotationDegrees((float)bend));
                float width=2.5f-.22f*i;
                p.part(i%2==0?Blocks.RED_WOOL:Blocks.WHITE_WOOL,0,0,.65f,width,width,1.38f);
                pose.translate(0,0,1.3);
            }
        }
        pose.popPose();
    }
}
