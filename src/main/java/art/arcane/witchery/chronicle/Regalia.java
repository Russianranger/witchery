package art.arcane.witchery.chronicle;

import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

import java.util.List;

public final class Regalia extends ArmorItem implements DyeableLeatherItem {
    private final Faction faction;

    public Regalia(Faction faction, Type type) {
        super(ArmorMaterials.LEATHER, type, new Properties().rarity(Rarity.UNCOMMON));
        this.faction = faction;
    }

    @Override public int getColor(ItemStack stack) {
        if (hasCustomColor(stack)) return DyeableLeatherItem.super.getColor(stack);
        return switch (faction) {
            case BLOOD -> 0x9c193a;
            case ASH -> 0xba6934;
            case VEIL -> 0x6542a4;
        };
    }

    static int count(Player player, Faction faction) {
        int worn = 0;
        for (Type type : Type.values()) {
            var item = player.getItemBySlot(type.getSlot()).getItem();
            if (item instanceof Regalia piece && piece.faction == faction && piece.getType() == type) worn++;
        }
        return worn;
    }

    static String blessing(Faction faction) {
        return switch (faction) {
            case BLOOD -> "Night vision";
            case ASH -> "Fire resistance";
            case VEIL -> "Slow falling";
        };
    }

    /** Two matching pieces already help before the first boss. Two pairs may be mixed. */
    static void onGift(Chronicle book) {
        if (book.stage() < 2 || book.character.level() < 10) return;
        for (var faction : Faction.values()) {
            if (count(book.player, faction) < 2) continue;
            var effect = switch (faction) {
                case BLOOD -> MobEffects.NIGHT_VISION;
                case ASH -> MobEffects.FIRE_RESISTANCE;
                case VEIL -> MobEffects.SLOW_FALLING;
            };
            book.player.addEffect(new MobEffectInstance(effect, 400, 0));
        }
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flags) {
        lines.add(Component.literal("§6" + faction.title + " regalia • 2 seals • RPG Lv 10"));
        lines.add(Component.literal("2 • " + blessing(faction) + " for 20s on a path cast"));
        lines.add(Component.literal("4 • Matching focus deals +25% damage and recovers 3s faster"));
    }
}
