package art.arcane.witchery.block.entity;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.entity.ResidentGuardianTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class ResidentAlarmTests {
    @GameTest(template = "qa_coven_arena")
    public static void alarmsRecognizeAResidentGroupAcrossReload(GameTestHelper test) {
        var level = test.getLevel();
        var first = ResidentGuardianTests.resident(test, "female");
        var second = ResidentGuardianTests.resident(test, "male");
        var pos = test.absolutePos(new BlockPos(3, 2, 3));
        second.moveTo(pos, 0, 0);
        test.assertTrue(level.addFreshEntity(second), "Add the other living resident");
        try {
            var alarm = new FetishAlarm();
            var state = new CompoundTag();
            state.putInt("AlarmMode", FetishAlarm.Mode.UNKNOWN_CREATURES.ordinal());
            alarm.load(state);
            test.assertTrue(alarm.detect(level, pos, 2).intruders().contains(second), "Unknown at start");
            alarm.toggle(ResidentGuardianTests.sample(first), level);
            alarm.save(state);
            var restored = new FetishAlarm();
            restored.load(state);
            test.assertFalse(restored.detect(level, pos, 2).intruders().contains(second), "Named MCA resident is known");
            restored.cycle();
            test.assertFalse(restored.detect(level, pos, 2).triggered(), "One resident satisfies the group");
            second.discard();
            test.assertTrue(restored.detect(level, pos, 2).triggered(), "Missing group must trigger an alarm");
        } finally {
            second.discard();
        }
        test.succeed();
    }
}
