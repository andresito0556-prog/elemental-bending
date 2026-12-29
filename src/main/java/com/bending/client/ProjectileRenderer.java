package com.bending.client;

import com.bending.entity.BendingProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class ProjectileRenderer extends EntityRenderer<BendingProjectile> {
    public ProjectileRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public void render(BendingProjectile e, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        float age = e.tickCount + partial;
        BlockState state;
        pose.pushPose();
        pose.translate(0, 0.3, 0);
        if (e.kind() == BendingProjectile.ICE) {
            Vec3 v = e.getDeltaMovement();
            pose.mulPose(Axis.YP.rotationDegrees((float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG)));
            pose.mulPose(Axis.XP.rotationDegrees((float) (-Mth.atan2(v.y, v.horizontalDistance()) * Mth.RAD_TO_DEG)));
            pose.scale(0.25f, 0.25f, 1.2f);
            state = Blocks.PACKED_ICE.defaultBlockState();
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(age * 20));
            pose.mulPose(Axis.XP.rotationDegrees(age * 27));
            float s = e.kind() == BendingProjectile.ROCK ? 0.9f : 0.5f;
            pose.scale(s, s, s);
            state = (e.kind() == BendingProjectile.ROCK ? Blocks.COBBLESTONE : Blocks.MAGMA_BLOCK).defaultBlockState();
            if (e.kind() == BendingProjectile.FIRE) light = 0xF000F0;
        }
        pose.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffer, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(e, yaw, partial, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BendingProjectile e) { return InventoryMenu.BLOCK_ATLAS; }
}
