package art.arcane.witchery.chronicle;

import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.Locale;

public enum Faction {
    BLOOD("Vampire Thrall", "The Red Countess", "Blood", 3, 30, 3),
    ASH("Roaming Witch Hunter", "Warden of Ash", "Ash", 4, 40, 2),
    VEIL("Hollow Sister", "Hollow Matron", "Veil", 5, 50, 3);

    final String raider, champion, title;
    final int seals, level, size;

    Faction(String raider, String champion, String title, int seals, int level, int size) {
        this.raider = raider;
        this.champion = champion;
        this.title = title;
        this.seals = seals;
        this.level = level;
        this.size = size;
    }

    static Faction tonight(long day) {
        return switch (ChronicleRules.Moon.on(day)) {
            case BLOOD, GHOSTS -> BLOOD;
            case PACK, TRIAL -> ASH;
            case BLIGHT, COVEN -> VEIL;
            default -> null;
        };
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String focusId() {
        return switch (this) {
            case BLOOD -> "blood_scepter";
            case ASH -> "ash_brand";
            case VEIL -> "hollow_bough";
        };
    }

    Item focus() { return WitcheryItems.FOCI.get(this).get(); }
    Item sigil() { return WitcheryItems.SIGILS.get(this).get(); }

    Item weapon() {
        return switch (this) {
            case BLOOD -> Items.IRON_SWORD;
            case ASH -> Items.IRON_AXE;
            case VEIL -> Items.GOLDEN_HOE;
        };
    }
}
