package art.arcane.witchery.client.renderer;

import art.arcane.witchery.chronicle.Faction;
import art.arcane.witchery.chronicle.NightAdversary;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

/** A painted humanoid rig with faction silhouettes and a distinct crown for each champion. */
public final class NightAdversaryRenderer extends MobRenderer<NightAdversary, NightAdversaryRenderer.Robes> {
    private static final ResourceLocation BASE = ResourceLocation.parse("minecraft:textures/block/white_concrete.png");

    public NightAdversaryRenderer(EntityRendererProvider.Context context) {
        super(context, new Robes(), 0.48F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override protected void scale(NightAdversary foe, PoseStack pose, float tick) {
        if (foe.boss()) pose.scale(1.12F, 1.12F, 1.12F);
    }

    @Override public ResourceLocation getTextureLocation(NightAdversary foe) { return BASE; }

    static final class Robes extends HumanoidModel<NightAdversary> {
        private static final int INK = 0x201c31, LEATHER = 0x432e31, BRASS = 0xf4b44c;
        private final ModelPart mask = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-4.1F,-4,-4.1F,8.2F,4.2F,8.2F));
        private final ModelPart eyes = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-3,-4.8F,-4.2F,2.3F,0.9F,0.5F)
                .addBox(0.7F,-4.8F,-4.2F,2.3F,0.9F,0.5F));
        private final ModelPart collar = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-5,-1,-3,10,3,6)
                .addBox(-4.25F,9,-2.25F,8.5F,1.5F,4.5F));
        private final ModelPart clasp = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-1,0,-3.25F,2,3,0.5F)
                .addBox(-1.5F,8.75F,-2.5F,3,2,0.5F));
        private final ModelPart cape = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-4,1,2.5F,8,16,0.75F));
        private final ModelPart fangs = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F,-2,-4.4F,1,1.6F,0.5F)
                .addBox(1.5F,-2,-4.4F,1,1.6F,0.5F));
        private final ModelPart brim = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-6.5F,-6,-6.5F,13,1,13).addBox(-4,-10,-4,8,4,8));
        private final ModelPart hood = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F,-8.5F,-4.5F,9,2.5F,9)
                .addBox(-4.5F,-6,-4.5F,1,7,9).addBox(3.5F,-6,-4.5F,1,7,9)
                .addBox(-3.5F,-10,0,7,2,5));
        private final ModelPart crown = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-4.75F,-8,-4.75F,9.5F,1.5F,9.5F)
                .addBox(-4.75F,-10,-4.75F,1.5F,2,1.5F).addBox(3.25F,-10,-4.75F,1.5F,2,1.5F)
                .addBox(-1,-11,-4.75F,2,3,1.5F));
        private Faction faction;
        private boolean boss;

        Robes() {
            super(LayerDefinition.create(createMesh(CubeDeformation.NONE, 0), 64, 64).bakeRoot());
            cape.xRot = 0.22F;
        }

        private static ModelPart bake(CubeListBuilder cubes) {
            var mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("part", cubes, PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("part");
        }

        @Override public void setupAnim(NightAdversary foe, float swing, float stride, float tick, float yaw, float pitch) {
            super.setupAnim(foe, swing, stride, tick, yaw, pitch);
            faction = foe.faction();
            boss = foe.boss();
        }

        @Override public void renderToBuffer(PoseStack pose, VertexConsumer out, int light, int overlay,
                                              float r, float g, float b, float alpha) {
            int dye = switch (faction) {
                case BLOOD -> 0x992640;
                case ASH -> 0xbd6c34;
                case VEIL -> 0x663b95;
            };
            int glow = switch (faction) {
                case BLOOD -> 0xff4960;
                case ASH -> 0xffd75e;
                case VEIL -> 0x93ffef;
            };
            paint(pose, out, light, overlay, alpha, INK, leftLeg, rightLeg, head);
            paint(pose, out, light, overlay, alpha, dye, body, leftArm, rightArm);
            pose.pushPose();
            body.translateAndRotate(pose);
            paint(pose, out, light, overlay, alpha, LEATHER, collar);
            paint(pose, out, light, overlay, alpha, boss ? BRASS : glow, clasp);
            if (boss || faction == Faction.BLOOD) paint(pose, out, light, overlay, alpha, dye, cape);
            pose.popPose();
            pose.pushPose();
            head.translateAndRotate(pose);
            paint(pose, out, light, overlay, alpha, dye, mask);
            paint(pose, out, light, overlay, alpha, glow, eyes);
            switch (faction) {
                case BLOOD -> paint(pose, out, light, overlay, alpha, 0xffe6c9, fangs);
                case ASH -> paint(pose, out, light, overlay, alpha, LEATHER, brim);
                case VEIL -> paint(pose, out, light, overlay, alpha, dye, hood);
            }
            if (boss) paint(pose, out, light, overlay, alpha, BRASS, crown);
            pose.popPose();
        }

        private void paint(PoseStack pose, VertexConsumer out, int light, int overlay, float alpha,
                           int rgb, ModelPart... parts) {
            for (var part : parts) part.render(pose, out, light, overlay, ((rgb >> 16) & 255) / 255F,
                    ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F, alpha);
        }
    }
}
