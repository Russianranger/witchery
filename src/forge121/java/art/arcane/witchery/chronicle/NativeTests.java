package art.arcane.witchery.chronicle;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.gametest.GameTestHolder;
import static art.arcane.witchery.chronicle.NativeWitchery.*;

@net.minecraftforge.gametest.GameTestDontPrefix
@GameTestHolder(namespace = "witchery")
public final class NativeTests {
    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void pathsAndHazards(GameTestHelper test) {
        for (var study : ChronicleRules.Path.values()) {
            test.assertTrue(study.rank(0) == 1 && study.rank(study.threshold(6)) == 6, "Six ranks");
            test.assertTrue(NativeJournal.study(study).first() != NativeJournal.study(study).second(), "Different choices");
        }
        test.assertTrue(RouteRules.mask(0, 3, 3) == 17 && FieldRules.shelter(true) == 900, "Field rules");
        test.assertTrue(FieldRules.watchCost(5) == 128000, "Fourfold cost");
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void stationAndJournal(GameTestHelper test) {
        var p = test.makeMockServerPlayerInLevel();
        var pos = p.blockPosition();
        var d = NativeJournal.book(p);
        NativeJournal.station(p, pos, HEARTH.get(), InteractionHand.MAIN_HAND);
        NativeJournal.aid(p, 3);
        test.assertTrue(d.getInt("aid") == 3, "Commission progress");
        NativeJournal.station(p, pos, HEARTH.get(), InteractionHand.MAIN_HAND);
        test.assertTrue(!d.contains("day") && d.contains("won"), "Settlement");
        var payment = new ItemStack(Items.AMETHYST_SHARD);
        NativeTrials.invest(p, pos, payment);
        NativeTrials.invest(p, pos, new ItemStack(THREAD.get()));
        test.assertTrue(d.getInt("watch") == 1 && payment.isEmpty() && d.getInt("bank") == 0, "Paid ward");
        test.succeed();
    }

    @GameTest(template = "qa_coven_arena", batch = "witchery")
    public static void fittingExchange(GameTestHelper test) {
        var p = test.makeMockServerPlayerInLevel();
        var tool = new ItemStack(NativeWorkshop.WAND.get());
        var table = (NativeWorkshop)tool.getItem();
        var swift = NativeWorkshop.PARTS.get(NativeWorkshop.Part.SWIFT_GRIP).get();
        var comet = NativeWorkshop.PARTS.get(NativeWorkshop.Part.COMET_CORE).get();
        table.exchange(p, tool, new ItemStack(swift));
        var fitting = new ItemStack(comet);
        table.exchange(p, tool, fitting);
        test.assertTrue(!fitting.isEmpty(), "Locked slot refuses exchange");
        table.exchange(p, tool, new ItemStack(THREAD.get()));
        table.exchange(p, tool, fitting);
        table.exchange(p, tool, new ItemStack(NativeWorkshop.PARTS.get(NativeWorkshop.Part.MIRROR_GRIP).get()));
        var result = NativeWorkshop.read(tool.copy());
        test.assertTrue(NativeWorkshop.Part.MIRROR_GRIP.in(result) && NativeWorkshop.Part.COMET_CORE.in(result)
                && p.getInventory().contains(new ItemStack(swift)) && fitting.isEmpty(), "Refund and copy");
        test.succeed();
    }
}
