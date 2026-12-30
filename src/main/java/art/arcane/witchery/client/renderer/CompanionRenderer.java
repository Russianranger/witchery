package art.arcane.witchery.client.renderer;

import art.arcane.witchery.entity.CovenCompanion;
import art.arcane.witchery.familiar.FamiliarBinding.Type;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;

import java.util.ArrayList;
import java.util.List;

/** Painted cuboids, with separate pivots for the wings, neck, tail and articulated coils. */
public final class CompanionRenderer<T extends CovenCompanion> extends MobRenderer<T, CompanionRenderer.Body<T>> {
    private static final ResourceLocation BASE = ResourceLocation.parse("minecraft:textures/block/white_concrete.png");

    public CompanionRenderer(EntityRendererProvider.Context context, Type species) {
        super(context, new Body<>(species), species == Type.WOLF ? 0.45F : 0.26F);
    }

    @Override public ResourceLocation getTextureLocation(T pet) { return BASE; }

    static final class Body<T extends CovenCompanion> extends EntityModel<T> {
        private enum Motion { STILL, HEAD, LEFT, RIGHT, FRONT, BACK, TAIL, COIL, COLLAR }
        private record Part(ModelPart model, int tint, Motion motion) {}
        private final List<Part> parts = new ArrayList<>();
        private final Type species;
        private boolean sitting;
        private int collar;
        private static final int GOLD = 0xffc461, EYE = 0x70ffdc, DARK = 0x171529, BONE = 0xffe3b0;

        Body(Type species) {
            this.species = species;
            switch (species) {
                case RAVEN -> {
                    fixed(0x262544, 0, 17, 0, 5, 6, 7);
                    fixed(0x564778, 0, 17, -3, 4, 4, 2);
                    head(DARK, 12, -3, 5, 5, 5);
                    detail(GOLD, 12, -3, 0, 0.5F, -3, 2, 1.5F, 3);
                    for (int side : new int[]{-1, 1}) {
                        detail(EYE, 12, -3, side * 1.7F, -0.3F, -2.55F, 1, 1, 0.5F);
                        fixed(GOLD, side, 22, 0, 1, 4, 1);
                        fixed(0x92643c, side, 23.5F, -1, 1.3F, 1, 3);
                        wing(side, 2.5F, 15, 0x3a365f);
                    }
                    box(Motion.TAIL, DARK, 0, 17, 3, -2, 0, 0, 4, 1.5F, 6);
                    band(14.5F, -3);
                }
                case SNAKE -> {
                    for (int i = 0; i < 8; i++) {
                        float width = 3.4F - i * 0.24F;
                        box(Motion.COIL, i % 2 == 0 ? 0x126359 : 0x39a781, 0, 23, i * 1.45F - 3,
                                -width / 2, 1 - width, -1, width, width, 2);
                    }
                    head(0x267d62, 19, -4, 4, 3, 4);
                    detail(BONE, 19, -4, 0, 1.4F, -0.5F, 3.5F, 0.6F, 3);
                    for (int side : new int[]{-1, 1}) {
                        detail(GOLD, 19, -4, side * 1.8F, -0.4F, -1.5F, 0.7F, 1, 1);
                        detail(0xe04b67, 19, -4, side * 0.35F, 1, -3, 0.3F, 0.3F, 2);
                    }
                    band(20.5F, -3);
                }
                case WOLF -> {
                    fixed(0x54607b, 0, 15, 0, 7, 7, 12);
                    fixed(0xafc6d8, 0, 16, -5, 8, 8, 4);
                    head(0x7389ab, 12, -6, 7, 6, 6);
                    detail(0xd5e1e5, 12, -6, 0, 1.6F, -4, 4, 3, 3);
                    detail(DARK, 12, -6, 0, 0.7F, -5.5F, 2, 1, 1);
                    for (int side : new int[]{-1, 1}) {
                        detail(0x37425d, 12, -6, side * 2.5F, -4, 0, 2, 3, 2);
                        detail(EYE, 12, -6, side * 2, -0.4F, -3, 1, 1, 0.5F);
                        limb(side, 2.3F, 17, -4, 7, 0x657894);
                        limb(-side, 2.3F, 17, 4, 7, 0x414f69);
                    }
                    box(Motion.TAIL, 0x94afcc, 0, 14, 5, -1.5F, -1, 0, 3, 3, 8);
                    band(16, -7);
                }
                case IMP -> {
                    fixed(0x952c44, 0, 16, 0, 5, 6, 4);
                    head(0xd65048, 11, -1, 6, 5, 5);
                    for (int side : new int[]{-1, 1}) {
                        detail(DARK, 11, -1, 2 * side, -3, 0, 1.5F, 3, 1.5F);
                        detail(GOLD, 11, -1, 1.6F * side, 0, -2.6F, 1.4F, 0.9F, 0.4F);
                        detail(0xa33744, 11, -1, 3.5F * side, -1, 0, 2, 1.6F, 1);
                        wing(side, 2, 14, 0x592343);
                        limb(side, 1.3F, 19, 0, 5, 0x672346);
                        limb(-side, 3.3F, 14, -1, 5, 0xc5434b);
                    }
                    band(14, -2);
                }
                default -> throw new IllegalArgumentException(species.name());
            }
        }

        private void box(Motion motion, int color, float x, float y, float z, float dx, float dy, float dz,
                         float w, float h, float d) {
            var mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("part", CubeListBuilder.create().texOffs(0, 0)
                    .addBox(dx, dy, dz, w, h, d), PartPose.offset(x, y, z));
            parts.add(new Part(LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("part"), color, motion));
        }

        private void fixed(int tint, float x, float y, float z, float w, float h, float d) {
            box(Motion.STILL, tint, x, y, z, -w/2, -h/2, -d/2, w, h, d);
        }

        private void head(int tint, float y, float z, float w, float h, float d) {
            detail(tint, y, z, 0, 0, 0, w, h, d);
        }

        private void detail(int tint, float y, float z, float dx, float dy, float dz, float w, float h, float d) {
            box(Motion.HEAD, tint, 0, y, z, dx-w/2, dy-h/2, dz-d/2, w, h, d);
        }

        private void band(float y, float z) {
            box(Motion.COLLAR, GOLD, 0, y, z, -2, -0.5F, -0.6F, 4, 1, 1.2F);
        }

        private void limb(int side, float x, float y, float z, float height, int tint) {
            box(side > 0 ? Motion.FRONT : Motion.BACK, tint, x * side, y, z, -1, 0, -1, 2, height, 2);
        }

        private void wing(int side, float x, float y, int tint) {
            var motion = side > 0 ? Motion.LEFT : Motion.RIGHT;
            box(motion, tint, side * x, y, 1, side > 0 ? 0 : -6, 0, -2, 6, 1, 6);
            box(motion, DARK, side * x, y, 1, side > 0 ? 4 : -8, 0, 0, 4, 1, 6);
        }

        @Override public void setupAnim(T pet, float swing, float stride, float tick, float yaw, float pitch) {
            sitting = pet.isInSittingPose() || pet.isOrderedToSit();
            collar = pet.color() == 0 ? GOLD : DyeColor.byId(pet.color()).getTextColor();
            float walk = Mth.cos(swing * 0.67F) * stride;
            float flap = sitting || pet.onGround() ? 1.35F : Mth.sin(tick * 1.1F) * 0.75F;
            for (Part part : parts) {
                var m = part.model;
                m.resetPose();
                switch (part.motion) {
                    case HEAD -> {
                        m.yRot = Mth.clamp(yaw, -50F, 50F) * Mth.DEG_TO_RAD;
                        m.xRot = pitch * 0.009F;
                    }
                    case FRONT, BACK -> m.xRot = sitting ? -0.9F : walk * (part.motion == Motion.FRONT ? 1 : -1);
                    case LEFT, RIGHT -> m.zRot = part.motion == Motion.LEFT ? flap : -flap;
                    case TAIL -> {
                        m.yRot = Mth.sin(tick * 0.21F) * 0.24F;
                        m.xRot = species == Type.WOLF ? -0.36F : 0.25F;
                    }
                    case COIL -> {
                        float phase = m.z;
                        m.x += Mth.sin(phase * 0.65F + tick * (sitting ? 0.03F : 0.22F)) * (phase + 4) * 0.23F;
                        if (sitting) {
                            m.x = Mth.sin(phase * 0.75F) * 2;
                            m.z = Mth.cos(phase * 0.75F) * 2 - 0.8F;
                        }
                    }
                    case COLLAR -> m.visible = pet.isTame();
                    default -> {}
                }
            }
        }

        @Override public void renderToBuffer(PoseStack pose, VertexConsumer out, int light, int overlay,
                                              float r, float g, float b, float alpha) {
            pose.pushPose();
            if (sitting && species != Type.SNAKE) pose.translate(0, 0.11, 0);
            for (Part part : parts) {
                int tint = part.motion == Motion.COLLAR ? collar : part.tint;
                part.model.render(pose, out, light, overlay, r * ((tint >> 16) & 255) / 255F,
                        g * ((tint >> 8) & 255) / 255F, b * (tint & 255) / 255F, alpha);
            }
            pose.popPose();
        }
    }
}
