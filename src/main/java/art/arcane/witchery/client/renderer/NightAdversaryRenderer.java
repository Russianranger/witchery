package art.arcane.witchery.client.renderer;

import art.arcane.witchery.chronicle.NightAdversary;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

public final class NightAdversaryRenderer extends MobRenderer<NightAdversary, HumanoidModel<NightAdversary>> {
    private static final ResourceLocation ROBES = ResourceLocation.parse("minecraft:textures/entity/zombie/zombie.png");
    private static final ResourceLocation DUST = ResourceLocation.parse("minecraft:textures/entity/zombie/husk.png");
    private static final ResourceLocation VEIL = ResourceLocation.parse("minecraft:textures/entity/zombie/drowned.png");

    public NightAdversaryRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(LayerDefinition.create(
                HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 64).bakeRoot()), 0.48F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override protected void scale(NightAdversary foe, PoseStack pose, float tick) {
        if (foe.boss()) pose.scale(1.15F, 1.15F, 1.15F);
    }

    @Override public ResourceLocation getTextureLocation(NightAdversary foe) {
        return switch (foe.faction()) {
            case BLOOD -> ROBES;
            case ASH -> DUST;
            case VEIL -> VEIL;
        };
    }
}
