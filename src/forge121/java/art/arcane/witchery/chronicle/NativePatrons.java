package art.arcane.witchery.chronicle;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static art.arcane.witchery.chronicle.NativeJournal.*;
import static art.arcane.witchery.chronicle.NativeWitchery.*;
import static net.minecraft.world.effect.MobEffects.*;

enum NativePatrons {
    EMBERS(Items.BLAZE_POWDER, FIRE_RESISTANCE), SOULS(Items.SOUL_SAND, REGENERATION),
    SECRETS(Items.LAPIS_LAZULI, NIGHT_VISION), DESIRE(Items.GOLD_INGOT, LUCK),
    TORMENT(Items.GHAST_TEAR, DAMAGE_BOOST);

    final Item cost;
    final Holder<MobEffect> boon;
    NativePatrons(Item item, Holder<MobEffect> effect) { cost = item; boon = effect; }

    static void use(ServerPlayer p, ItemStack offer) {
        var d = book(p);
        String signed = d.getString("patron");
        int debt = d.getInt("debt");
        for (var patron : values()) {
            if (patron.name().equals(signed)) {
                if (offer.isEmpty() && debt < OathBook.debtLimit(d) && d.getLong("boonAfter") <= now(p)) {
                    buff(p, patron.boon, 1200);
                    d.putInt("debt", debt + 1);
                    d.putLong("boonAfter", now(p) + 1200);
                    tell(p, signed + " • boon invoked for 60s. Debt " + (debt + 1) + "/3.");
                    return;
                }
                if (debt > 0 && offer.is(patron.cost)) {
                    d.putInt("debt", debt - 1); offer.shrink(1);
                    tell(p, signed + " • repaid one. Debt " + (debt - 1) + "/3.");
                    return;
                }
            } else if (offer.is(patron.cost) && offer.getCount() >= 2 && OathBook.canChangePatron(d,now(p)) && d.getLong("boonAfter") <= now(p)) {
                d.putString("patron", patron.name()); d.remove("witnessFee"); d.remove("witnessName"); offer.shrink(2);
                train(p, ChronicleRules.Path.DEMONOLOGIST);
                tell(p, "Pledged to " + patron + ". Offer an empty hand to invoke.");
                return;
            }
        }
        tell(p, (signed.isEmpty() ? "Unpledged" : signed) + " • debt " + debt + "/3. Invoke with an empty hand. Pay with one offering.");
        tell(p, "Sign with two blaze powder, soul sand, lapis, gold ingots or ghast tears. Clear debt and wait for your boon to end first.");
    }
}
