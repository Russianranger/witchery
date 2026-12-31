package art.arcane.witchery.chronicle;

/** Pure rules shared by the Forge 47 and 52 adapters. */
final class FieldRules {
    private FieldRules() {}
    static int omen(long day) {
        int phase = Math.floorMod(day, 8);
        return phase == 7 ? 7 : Math.floorMod(phase + Math.floorDiv(day, 8), 7);
    }
    static int shelter(boolean prepared) { return prepared ? 900 : 240; }
    static int watchCost(int next) {
        if (next < 1 || next > 5) throw new IllegalArgumentException("Gravewatch tier");
        return 500 << (2 * (next - 1));
    }
    static int assist(int current, int earned) {
        return Math.max(0, Math.min(3, current + earned));
    }
    static int bark(boolean rooted, boolean mature, boolean trail, boolean soil, boolean movingStep) {
        return rooted ? (mature && !trail && soil ? 2 : 1) : (mature && trail && movingStep ? 1 : 0);
    }
}
