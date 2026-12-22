package com.leyendas.mod.client;

import com.leyendas.mod.LeyendasMod;
import com.leyendas.mod.Villain;
import com.leyendas.mod.Villains;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class VillainRenderer extends HumanoidMobRenderer<Villain, HumanoidModel<Villain>> {
    public VillainRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(Villain villain) {
        return new ResourceLocation(LeyendasMod.MODID, "textures/entity/" + villain.villainType().id + ".png");
    }

    @Override
    protected void scale(Villain villain, PoseStack pose, float partialTick) {
        float s = villain.villainType().scale;
        pose.scale(s, s, s);
    }

    @Mod.EventBusSubscriber(modid = LeyendasMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void onRegister(EntityRenderersEvent.RegisterRenderers event) {
            Villains.TYPES.values().forEach(t -> event.registerEntityRenderer(t.get(), VillainRenderer::new));
        }
    }
}
