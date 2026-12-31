package art.arcane.witchery.chronicle;

import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.world.WitcheryDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.chronicle.PathPerks.give;
import static net.minecraft.world.effect.MobEffects.*;

/** Realm rewards cross the veil as a bounded counter, never as items from the temporary inventory. */
final class Beyond {
    private static final String[] WEATHER = {"Moon bloom", "Silver mist", "Starfall", "Ember rain"};
    static int climate(long day) { return Math.floorMod(day, WEATHER.length); }
    static void page(Ledger l) {
        var b = l.b;
        var d = b.data;
        int memory = d.getInt("memories"), sanctuary = d.getInt("sanctuary");
        boolean well = Homestead.linked(b, SPIRIT_WELL);
        l.note("Spirit memories • " + memory + "/32", "Today • " + WEATHER[climate(b.day())]
                + ". Wake safely after meeting a spirit or defeating a Nightmare. Spend memories at a Spirit Well.");
        int price = 2 << Math.min(sanctuary, 3);
        l.row("Dream sanctuary " + sanctuary + "/3", "Upgrade for " + price
                        + " memories. Near your next arrival, gain sight, healing and finally protection.",
                "sanctuary" + sanctuary, well && sanctuary < 3 && memory >= price, () -> {
                    d.putInt("memories", memory - price);
                    d.putInt("sanctuary", sanctuary + 1);
                });
        l.row("Visit the spirit broker", "Exchange 2 memories at a Spirit Well for one Lucid Thread. Once per day.",
                "broker" + b.day(), well && memory >= 2 && (!d.contains("broker") || b.day() > d.getLong("broker")), () -> {
                    d.putLong("broker", b.day());
                    d.putInt("memories", memory - 2);
                    l.give(WitcheryItems.LUCID_THREAD.get(), 1);
                });
        boolean awake = d.getInt("depth") == 0 && d.getBoolean("circuit");
        int lap = Math.min(d.getInt("laps"), 1000000);
        l.row("Descend again • circuit " + (lap + 1),
                "Nexus • 1 Prism Shard • repeat with stronger enemies and extra shards. Difficulty caps at seven ascents.",
                "repeat" + lap, awake && Homestead.linked(b, MIRROR_NEXUS) && b.character.level() >= 80, () -> {
                    if (!l.pay(WitcheryItems.PRISM_SHARD.get(), 1)) return;
                    d.putInt("ascent", Math.min(7, Math.max(1, lap)));
                    d.putInt("depth", 1);
                    d.putInt("seed", l.p.getRandom().nextInt());
                });
        if (d.getInt("depth") == 1) {
            l.row(d.getBoolean("corrupt") ? "Corrupted route" : "Corrupt this circuit",
                    "At the Nexus • 1 crying obsidian • raises intensity by 2 until the circuit ends. Break the gold seal and sneak inside the blue flame ring before the burst for extra loot.",
                    "corrupt" + d.getInt("seed"), !d.getBoolean("corrupt") && Homestead.linked(b, MIRROR_NEXUS), () -> {
                        if (l.pay(Items.CRYING_OBSIDIAN, 1)) d.putBoolean("corrupt", true);
                    });
        }
        if (d.getInt("depth") > 0) l.note("Mirror intensity " + pressure(d),
                "At intensity 1+, break the gold seal then crouch inside a blue flame ring. Move away before the purple burst. Defeat the champion to collect.");
    }
    static int pressure(CompoundTag d) {
        return Math.max(0, Math.min(7, d.getInt("ascent"))) + (d.getBoolean("corrupt") ? 2 : 0);
    }

    static void begin(Chronicle b, CompoundTag session) {
        int weather = climate(b.day());
        session.putInt("Weather", weather);
        session.putInt("Sanctuary", Math.min(3, b.data.getInt("sanctuary")));
        session.putDouble("Y", b.player.getY());
        b.notifyPlayer(WEATHER[weather] + " • Explore 48 blocks from camp, then greet a spirit or gather cotton for the season's gift.");
    }
    static void shelter(ServerPlayer p, CompoundTag session) {
        int level = session.getInt("Sanctuary");
        if (level == 0 || p.level().dimension() != WitcheryDimensions.DREAM) return;
        var center = new Vec3(session.getDouble("X"), session.getDouble("Y"), session.getDouble("Z"));
        if (p.distanceToSqr(center) > Math.pow(4 + 2 * level, 2)) return;
        give(p, NIGHT_VISION, 15);
        if (level >= 2 && p.getHealth() < p.getMaxHealth()) give(p, REGENERATION, 4);
        if (level >= 3) give(p, DAMAGE_RESISTANCE, 3);
        p.serverLevel().sendParticles(ParticleTypes.END_ROD, center.x, center.y + 1, center.z, 5, 1, 1, 1, .02);
    }
    static void blessing(ServerPlayer p, CompoundTag session, DreamBounties.Task task) {
        if (session.getBoolean("Gift") || !session.contains("Weather")
                || task != DreamBounties.Task.COTTON && task != DreamBounties.Task.WHISPER) return;
        double dx = p.getX() - session.getDouble("X"), dz = p.getZ() - session.getDouble("Z");
        if (dx * dx + dz * dz < 48 * 48) return;
        switch (session.getInt("Weather")) {
            case 0 -> give(p, REGENERATION, 12);
            case 1 -> give(p, INVISIBILITY, 45);
            case 2 -> give(p, SLOW_FALLING, 60);
            case 3 -> give(p, FIRE_RESISTANCE, 60);
            default -> { return; }
        }
        session.putBoolean("Gift", true);
        p.sendSystemMessage(Component.literal("Seasonal gift • one extra memory on waking"));
    }
    static void wake(Chronicle b, CompoundTag session) {
        int amount = (session.getBoolean("WHISPER") ? 1 : 0) + (session.getBoolean("NIGHTMARE") ? 2 : 0)
                + (session.getBoolean("Gift") ? 1 : 0);
        if (amount == 0) return;
        if (session.getBoolean("WHISPER") && !b.data.getBoolean("routeClue")) {
            b.data.putBoolean("routeClue", true);
            b.notifyPlayer("A whispered route • one extra Mirror door");
        }
        b.data.putInt("memories", Math.min(32, b.data.getInt("memories") + amount));
        b.notifyPlayer("Recovered memories • " + b.data.getInt("memories") + " / 32");
    }

    static void prepare(Chronicle b, NightAdversary boss, int theme) {
        if (theme < 0) return;
        int pressure = pressure(b.data);
        if (pressure > 0) {
            boss.getPersistentData().putInt("Pressure", pressure);
            boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(boss.getMaxHealth() * (1 + .08 * pressure));
            boss.setHealth(boss.getMaxHealth());
        }
    }

    static boolean delay(NightAdversary boss, BlockPos room, Vec3 hit) {
        var tag = boss.getPersistentData();
        int pressure = Math.min(9, tag.getInt("Pressure"));
        if (pressure <= 0 || !tag.getBoolean("SigilBroken") || tag.getBoolean("FrostSpent")) return false;
        int cycle = 180 - 5 * pressure;
        int phase = boss.tickCount % cycle;
        if (phase < 25 || phase >= 85) return false;
        int side = Math.floorMod((boss.tickCount / cycle) + 3, 4);
        Vec3 center = Vec3.atBottomCenterOf(room.offset(side < 2 ? 2 : 6, -2, side % 2 == 0 ? 2 : -2));
        if (hit.distanceToSqr(center) > 3.25) return false;
        tag.putBoolean("FrostSpent", true);
        tag.putInt("FrostDelay", 60);
        return true;
    }

    static void chamber(NightAdversary boss, ServerLevel level, ServerPlayer p, BlockPos room, int theme) {
        if (room == null || theme < 0 || theme >= Adventures.ROOMS.length || boss.tickCount % 5 != 0) return;
        var tag = boss.getPersistentData();
        int intensity = Math.min(9, tag.getInt("Pressure"));
        if (intensity <= 0 || !tag.getBoolean("SigilBroken")) return;
        int cycle = 180 - 5 * intensity;
        int remaining = tag.getInt("FrostDelay");
        if (remaining > 0) tag.putInt("FrostDelay", remaining - 5);
        int age = boss.tickCount - (tag.getBoolean("FrostSpent") ? 60 - tag.getInt("FrostDelay") : 0);
        int phase = age % cycle;
        if (phase < 25 || phase > 85) return;
        int side = Math.floorMod((age / cycle) + theme, 4);
        var center = Vec3.atBottomCenterOf(room.offset(side < 2 ? 2 : 6, -2, side % 2 == 0 ? 2 : -2));
        boolean within = p.distanceToSqr(center) < 2.25;
        if (phase == 85) {
            if (within && boss.hasLineOfSight(p)) switch (theme) {
                case 0 -> give(p, MOVEMENT_SLOWDOWN, 4);
                case 1 -> give(p, DIG_SLOWDOWN, 4);
                case 2 -> p.setSecondsOnFire(2);
                case 3 -> p.setTicksFrozen(p.getTicksRequiredToFreeze() + 20);
                case 4 -> give(p, WEAKNESS, 4);
                default -> { }
            }
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y + .2, center.z, 30, .8, .4, .8, .03);
            return;
        }
        if (phase <= 60 && within && p.isShiftKeyDown() && !tag.getBoolean("HiddenCache")) {
            tag.putBoolean("HiddenCache", true);
            p.displayClientMessage(Component.literal("Cache found • leave the circle before the burst!"), true);
        }
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            level.sendParticles(phase <= 60 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.WITCH,
                    center.x + 1.5 * Math.cos(angle), center.y + .2, center.z + 1.5 * Math.sin(angle), 1, 0, 0, 0, 0);
        }
    }
    static void treasure(Chronicle b, NightAdversary boss) {
        var data = boss.getPersistentData();
        int intensity = Math.min(9, data.getInt("Pressure"));
        if (intensity <= 0) return;
        Adventures.reward(b, WitcheryItems.PRISM_SHARD.get(), (intensity + 2) / 3);
        if (data.getBoolean("HiddenCache")) Adventures.reward(b, WitcheryItems.LUCID_THREAD.get(), 1);
    }
}
