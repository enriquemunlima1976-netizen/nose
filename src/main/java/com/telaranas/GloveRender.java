package com.telaranas;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Dibuja los guantes en tercera y primera persona. */
public final class GloveRender {
    private GloveRender() {}

    private static final ResourceLocation TEXTURE = new ResourceLocation(Telaranas.MODID, "textures/entity/guantes.png");
    private static final ModelLayerLocation WIDE = new ModelLayerLocation(new ResourceLocation(Telaranas.MODID, "guantes"), "wide");
    private static final ModelLayerLocation SLIM = new ModelLayerLocation(new ResourceLocation(Telaranas.MODID, "guantes"), "slim");
    private static ModelPart wide, slim;

    private static LayerDefinition shape(boolean thin) {
        float w = thin ? 3F : 4F;
        int u = thin ? 32 : 0;
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("right", CubeListBuilder.create()
                .texOffs(u, 0).addBox(1F - w, 5F, -2F, w, 5F, 4F, new CubeDeformation(0.32F))
                .texOffs(u, 16).addBox(1F - w, 3.6F, -2F, w, 2F, 4F, new CubeDeformation(0.58F))
                .texOffs(u + 20, 16).addBox(0.4F - w - 0.6F, 4F, -1F, 1F, 1.2F, 2F), PartPose.ZERO);
        root.addOrReplaceChild("left", CubeListBuilder.create().mirror()
                .texOffs(u, 0).addBox(-1F, 5F, -2F, w, 5F, 4F, new CubeDeformation(0.32F))
                .texOffs(u, 16).addBox(-1F, 3.6F, -2F, w, 2F, 4F, new CubeDeformation(0.58F))
                .texOffs(u + 20, 16).addBox(w - 1F + 0.2F, 4F, -1F, 1F, 1.2F, 2F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static boolean isSlim(AbstractClientPlayer p) {
        return "slim".equals(p.getModelName());
    }

    private static void draw(ModelPart part, PoseStack pose, MultiBufferSource buffers, int light) {
        part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
    }

    static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                float swing, float amount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible() || !Gloves.worn(p)) return;
            ModelPart gloves = isSlim(p) ? slim : wide;
            pose.pushPose();
            getParentModel().rightArm.translateAndRotate(pose);
            draw(gloves.getChild("right"), pose, buffers, light);
            pose.popPose();
            pose.pushPose();
            getParentModel().leftArm.translateAndRotate(pose);
            draw(gloves.getChild("left"), pose, buffers, light);
            pose.popPose();
        }
    }

    @Mod.EventBusSubscriber(modid = Telaranas.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        public static void shapes(EntityRenderersEvent.RegisterLayerDefinitions e) {
            e.registerLayerDefinition(WIDE, () -> shape(false));
            e.registerLayerDefinition(SLIM, () -> shape(true));
        }

        @SubscribeEvent
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static void layers(EntityRenderersEvent.AddLayers e) {
            wide = e.getEntityModels().bakeLayer(WIDE);
            slim = e.getEntityModels().bakeLayer(SLIM);
            for (String skin : e.getSkins()) {
                LivingEntityRenderer renderer = e.getSkin(skin);
                if (renderer != null) renderer.addLayer(new Layer(renderer));
            }
        }
    }

    @Mod.EventBusSubscriber(modid = Telaranas.MODID, value = Dist.CLIENT)
    public static final class FirstPerson {
        @SubscribeEvent
        public static void arm(RenderArmEvent e) {
            AbstractClientPlayer p = e.getPlayer();
            if (!Gloves.worn(p) || wide == null) return;
            boolean right = e.getArm() == HumanoidArm.RIGHT;
            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            pose.translate((right ? -5 : 5) / 16F, (isSlim(p) ? 2.5F : 2F) / 16F, 0);
            draw((isSlim(p) ? slim : wide).getChild(right ? "right" : "left"), pose, e.getMultiBufferSource(), e.getPackedLight());
            pose.popPose();
        }
    }
}
