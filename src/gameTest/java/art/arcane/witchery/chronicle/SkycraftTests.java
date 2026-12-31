package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.infusion.InfusionEnergy;
import art.arcane.witchery.infusion.SymbolSpell;
import art.arcane.witchery.item.WitcheryIngredient;
import art.arcane.witchery.registry.WitcheryEntities;
import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class SkycraftTests {
    @GameTest(template = "qa_coven_arena")
    public static void pannierSurvivesPackingAndUsesOnlyOneSeat(GameTestHelper t) {
        var pilot = PerkTests.reader(t).player;
        var guest = PerkTests.reader(t).player;
        var first = WitcheryEntities.BROOM.get().create(t.getLevel());
        first.setPos(pilot.position());
        first.equip(new ItemStack(WitcheryIngredient.ENCHANTED_BROOM.item()));
        first.getPersistentData().putUUID("BroomKeeper", pilot.getUUID());
        t.assertTrue(pilot.startRiding(first, true), "mount personal broom");
        pilot.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.GOLD_INGOT, 13));
        t.assertTrue(!first.transfer(guest, pilot.getOffhandItem()), "other players cannot pack the pilot's goods");
        t.assertTrue(!first.transfer(pilot, new ItemStack(Items.GOLD_INGOT, 45)), "reject detached stack");
        t.assertTrue(first.transfer(pilot, pilot.getOffhandItem()) && pilot.getOffhandItem().isEmpty(), "pack once");
        t.assertTrue(!first.setTandem(pilot, true), "cargo occupies the seat");
        pilot.stopRiding();
        var packed = first.getPickResult();
        first.discard();
        var second = WitcheryEntities.BROOM.get().create(t.getLevel());
        second.setPos(pilot.position());
        second.equip(ItemStack.of(packed.save(new CompoundTag())));
        second.getPersistentData().putUUID("BroomKeeper", pilot.getUUID());
        t.assertTrue(pilot.startRiding(second, true), "re-mount");
        t.assertTrue(second.cargo().getCount() == 13 && second.transfer(pilot, ItemStack.EMPTY), "retrieve cargo");
        t.assertTrue(second.cargo().isEmpty() && pilot.getInventory().countItem(Items.GOLD_INGOT) == 13, "no duplication");
        t.assertTrue(!second.transfer(pilot, ItemStack.EMPTY), "no second retrieval");
        t.assertTrue(second.setTandem(pilot, true) && guest.startRiding(second), "guest can board");
        pilot.stopRiding();
        t.assertTrue(!guest.isPassenger() && !second.tandem(), "guest cannot inherit controls");
        t.succeed();
    }

    @GameTest(template = "qa_coven_arena")
    public static void glyphsRequireSuccessfulCastAndRespectEnergyAndCooldown(GameTestHelper t) {
        var b = PerkTests.reader(t);
        var p = b.player;
        var wand = new ItemStack(WitcheryItems.getRequired("mysticbranch").get());
        var spell = SymbolSpell.FLIPENDO;
        String write = "write0_" + spell;
        new Ledger(b, Ledger.Section.SKY).execute(write);
        t.assertTrue(!b.data.contains("folio0"), "unknown spells cannot be inscribed");
        InfusionEnergy.grant(p, InfernalInfusion.ID, 2);
        spell.cast(t.getLevel(), p, 1, wand);
        t.assertTrue(Skycraft.rank(b, spell) == 1 && !InfusionEnergy.canSpend(p, 2), "learned a paid bolt");
        new Ledger(b, Ledger.Section.SKY).execute(write);
        t.assertTrue(b.data.getInt("folio0") == spell.id(), "saved the learned spell");
        t.assertTrue(!Skycraft.quick(p, wand, 4) && InfusionEnergy.canSpend(p, 1), "no accidental tap");
        Skycraft.quick(p, wand, 20);
        t.assertTrue(!InfusionEnergy.canSpend(p, 1) && !b.data.contains("castingSign"), "paid again and cleared channel");
        InfusionEnergy.recharge(p, 1);
        Skycraft.quick(p, wand, 20);
        t.assertTrue(InfusionEnergy.canSpend(p, 1), "cooldown prevents duplicate casts");
        b.data.remove("skyWait");
        InfusionEnergy.grant(p, InfernalInfusion.ID, 0);
        Skycraft.quick(p, wand, 20);
        t.assertTrue(!b.data.contains("castingSign") && !b.data.contains("signWait"), "failed cast cannot trigger a sign");
        b.data.putInt("folio0", SymbolSpell.TORMENTUM.id());
        b.data.putInt("glyph_TORMENTUM", 3);
        t.assertTrue(!Skycraft.quick(p, wand, 20), "forged curse refused");
        t.succeed();
    }
}
