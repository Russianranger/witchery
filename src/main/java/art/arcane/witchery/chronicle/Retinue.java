package art.arcane.witchery.chronicle;

import art.arcane.witchery.entity.WitchBroom;
import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

import static art.arcane.witchery.chronicle.ChronicleRules.Path.NECROMANCER;
import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.chronicle.PathPerks.give;
import static net.minecraft.world.effect.MobEffects.*;

final class Retinue {
    enum Role {
        SCOUT(1, "Speed"), SENTRY(1, "Expose target"), SHIELD(2, "Resistance"),
        CHILLER(3, "Slow target"), REAPER(3, "Strength"), ARCHER(2, "Weaken target"),
        RUNNER(1, "Jump"), CHAPLAIN(4, "Heal its keeper"), KNIGHT(6, "Strength and resistance"),
        LICH(8, "Regenerate the host");
        final int cost;
        final String gift;
        Role(int cost, String gift) { this.cost = cost; this.gift = gift; }
    }
    static final String[] FORMATIONS = {"Follow", "Line", "Ring", "Hold", "Assault"};
    static final String[] ORDERS = {"Follow", "Stay", "Guard", "Scout", "Assist", "Passive"};
    static String[] skills(String type) {
        return switch (type) {
            case "CAT" -> new String[]{"Hex", "Guardian"};
            case "TOAD" -> new String[]{"Alchemist", "Gardener"};
            case "OWL" -> new String[]{"Lookout", "Aeronaut"};
            case "RAVEN" -> new String[]{"Gravekeeper", "Prospector"};
            case "SNAKE" -> new String[]{"Venom", "Cleanse"};
            case "WOLF" -> new String[]{"Pack", "Bodyguard"};
            case "IMP" -> new String[]{"Broker", "Embers"};
            default -> new String[0];
        };
    }

    static boolean has(Chronicle b, String skill) {
        return skill.equals(b.data.getString("skill_" + b.species())) && FamiliarBinding.nearby(b.player) != null;
    }
    static List<Mob> squad(Chronicle b) {
        var p = b.player;
        var nearby = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), m -> GraveHost.bound(p, m));
        nearby.sort(Comparator.comparingDouble((Mob m) -> m.distanceToSqr(p)).thenComparing(Mob::getUUID));
        return nearby.subList(0, Math.min(16, nearby.size()));
    }
    static Role role(Mob mob, Chronicle b) {
        var data = mob.getPersistentData();
        if (!b.character.key().equals(data.getString("RetinueSlot")) || !data.hasUUID("RetinueKeeper")
                || !b.player.getUUID().equals(data.getUUID("RetinueKeeper"))) return null;
        for (var role : Role.values()) if (role.name().equals(data.getString("RetinueRole"))) return role;
        return null;
    }
    static int command(Chronicle b) {
        return 2 + 2 * NECROMANCER.rank(b.training(NECROMANCER)) + (has(b, "Gravekeeper") ? 2 : 0);
    }
    static int spent(Chronicle b, List<Mob> squad) {
        int used = 0;
        for (var mob : squad) {
            Role role = role(mob, b);
            if (role != null) used += role.cost;
        }
        return used;
    }
    static void page(Ledger l) {
        var b = l.b;
        var p = l.p;
        var d = b.data;
        if (l.section == Ledger.Section.BOND) {
            var pet = FamiliarBinding.nearby(p);
            String type = b.species();
            if (pet == null) { l.note("No familiar nearby", "Summon your bonded companion within 16 blocks."); return; }
            String id = pet.getUUID().toString();
            l.note(type + " • " + b.trust(type) + "/16", "Trust 8 unlocks training • current order " + d.getString("order_" + type));
            for (var skill : skills(type)) l.row((has(b, skill) ? "★ " : "") + skill, "Learn for one lapis • replaces this species’ training",
                    id + skill, b.trust(type) >= 8 && !has(b, skill), () -> {
                        if (l.pay(Items.LAPIS_LAZULI, 1)) {
                            d.putString("skill_" + type, skill);
                            l.mark("skill");
                        }
                    });
            for (var order : ORDERS) l.row(order, "Give " + type + " a new order", id + order, true, () -> {
                d.putString("order_" + type, order);
                pet.setOrderedToSit(order.equals("Stay"));
                pet.setTarget(null);
                pet.getNavigation().stop();
                l.mark("order");
            });
            CompanionCare.familiar(l, pet, type);
            String charm = "collar_" + type;
            l.row("Spirit collar • " + d.getInt(charm) + "/3", "Spirit Well • 1 gold ingot • heal a wounded companion automatically",
                    "collar" + id, Homestead.linked(b, SPIRIT_WELL) && d.getInt(charm) == 0, () -> {
                        if (!l.pay(Items.GOLD_INGOT, 1)) return;
                        d.putInt(charm, 3);
                        l.mark("collar");
                    });
            return;
        }
        if (b.active() != NECROMANCER || !b.available(NECROMANCER)) {
            l.note("Study Necromancy first", "Select the Necromancer path before issuing orders.");
            return;
        }
        if (l.section == Ledger.Section.VAULT) { SoulReliquary.ledger(l); return; }
        var squad = squad(b);
        int used = spent(b, squad), max = command(b);
        l.note("Command " + used + "/" + max, "Pinned troop first, then nearest. Promotions spend command while in formation.");
        for (String formation : FORMATIONS)
            l.row((d.getString("formation").equals(formation) ? "★ " : "") + formation, "Order your nearby bound undead", formation, true, () -> {
                d.putString("formation", formation);
                d.putLong("guardPos", p.blockPosition().asLong());
                d.putString("guardDim", Homestead.dimension(b));
                l.mark("formation");
            });
        if (squad.isEmpty()) { l.note("No troops in range", "Raise or deploy bound undead within 16 blocks."); return; }
        var mob = squad.get(0);
        Role old = role(mob, b);
        String target = mob.getUUID().toString();
        l.note("Nearest • " + mob.getName().getString(), old == null ? "Unpromoted" : old.name());
        boolean pinned = d.hasUUID("leadTroop") && mob.getUUID().equals(d.getUUID("leadTroop"));
        if (old != null) {
            CompanionCare.veteran(l, mob);
            l.row(pinned ? "Release priority" : "Prioritize nearest • " + old.cost + " command",
                    "One promoted troop can take first command when deployed.", "lead" + target + pinned, true, () -> {
                        if (pinned) d.remove("leadTroop"); else d.putUUID("leadTroop", mob.getUUID());
                    });
        }
        for (var member : squad) {
            var r = role(member, b);
            if (r != null) l.note((d.hasUUID("leadTroop") && member.getUUID().equals(d.getUUID("leadTroop")) ? "★ " : "")
                    + member.getName().getString(), r + " • " + r.cost + " command • " + (int)member.getHealth() + " health");
        }
        l.row("Stand down", "Remove this troop’s promotion", "clear" + target, old != null, () -> mob.getPersistentData().remove("RetinueRole"));
        for (var role : Role.values()) {
            l.row(role + " • " + role.cost, role.gift + " • Soul Forge • " + role.cost + " iron ingots",
                    role + target, Homestead.linked(b, SOUL_FORGE) && old != role && used + role.cost - (old == null ? 0 : old.cost) <= max, () -> {
                        if (!l.pay(Items.IRON_INGOT, role.cost)) return;
                        var data = mob.getPersistentData();
                        data.putUUID("RetinueKeeper", p.getUUID());
                        data.putString("RetinueSlot", b.character.key());
                        data.putString("RetinueRole", role.name());
                        if (!d.contains("formation")) d.putString("formation", "Follow");
                        l.mark("promote");
                    });
        }
    }

    static Mob foe(Chronicle b) {
        var p = b.player;
        return p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(12),
                m -> PathPerks.hostile(p, m) && p.canAttack(m) && p.hasLineOfSight(m)).stream()
                .min(Comparator.comparingDouble(m -> m.distanceToSqr(p))).orElse(null);
    }
    static void tick(Chronicle b) {
        if ((b.player.tickCount + b.player.getId()) % 60 != 0) return;
        var p = b.player;
        String species = b.species();
        if (!species.isEmpty()) companion(b, species);
        String formation = b.data.getString("formation");
        if (formation.isEmpty() || b.active() != NECROMANCER || !b.available(NECROMANCER)) return;
        var members = squad(b);
        if (b.data.hasUUID("leadTroop")) {
            var priority = b.data.getUUID("leadTroop");
            members.sort(Comparator.comparing(mob -> !priority.equals(mob.getUUID())));
        }
        int left = command(b), i = 0;
        var enemy = formation.equals("Assault") && !members.isEmpty() ? foe(b) : null;
        for (var mob : members) {
            var role = role(mob, b);
            if (role != null && left >= role.cost) {
                left -= role.cost;
                var target = mob.getTarget();
                boolean hostile = target != null && PathPerks.hostile(p, target) && target.distanceToSqr(mob) < 144
                        && mob.hasLineOfSight(target);
                switch (role) {
                    case SCOUT -> give(mob, MOVEMENT_SPEED, 4);
                    case SENTRY -> { if (hostile) give(target, GLOWING, 5); }
                    case SHIELD -> give(mob, DAMAGE_RESISTANCE, 4);
                    case CHILLER -> { if (hostile) give(target, MOVEMENT_SLOWDOWN, 3); }
                    case REAPER -> give(mob, DAMAGE_BOOST, 4);
                    case ARCHER -> { if (hostile) give(target, WEAKNESS, 3); }
                    case RUNNER -> give(mob, JUMP, 4);
                    case CHAPLAIN -> { if (hostile) OracleBrew.restore(p, 1); }
                    case KNIGHT -> { give(mob, DAMAGE_BOOST, 4); give(mob, DAMAGE_RESISTANCE, 4); }
                    case LICH -> members.forEach(ally -> OracleBrew.restore(ally, 1));
                }
            }
            double theta = Math.PI * 2 * i / members.size();
            Vec3 goal = switch (formation) {
                case "Ring" -> p.position().add(Math.cos(theta) * 4, 0, Math.sin(theta) * 4);
                case "Line" -> p.position().add(i - (members.size() - 1) * 0.5, 0, 3);
                case "Hold" -> Homestead.dimension(b).equals(b.data.getString("guardDim"))
                        ? Vec3.atBottomCenterOf(BlockPos.of(b.data.getLong("guardPos"))) : p.position();
                default -> p.position();
            };
            i++;
            if (enemy != null && mob.canAttack(enemy) && mob.hasLineOfSight(enemy)) mob.setTarget(enemy);
            if (mob.getTarget() == null && mob.distanceToSqr(goal) > 4 && mob.distanceToSqr(goal) < 625
                    && p.level().hasChunkAt(BlockPos.containing(goal))) mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.1);
        }
    }
    private static void companion(Chronicle b, String species) {
        var p = b.player;
        var pet = FamiliarBinding.nearby(p);
        if (pet == null) return;
        String order = b.data.getString("order_" + species);
        CompanionCare.accompany(b, pet, species, order);
        String collar = "collar_" + species;
        if (pet.getHealth() < pet.getMaxHealth() / 2 && b.data.getInt(collar) > 0) {
            OracleBrew.restore(pet, 8);
            b.data.putInt(collar, b.data.getInt(collar) - 1);
        }
        if (order.equals("Guard") || order.equals("Scout")) {
            var target = foe(b);
            if (target != null) {
                if (order.equals("Scout")) give(target, GLOWING, 4);
                else if (target.getTarget() == p && pet.canAttack(target)) pet.setTarget(target);
            }
        }
        switch (b.data.getString("skill_" + species)) {
            case "Guardian" -> { if (p.getHealth() <= p.getMaxHealth() / 2) give(p, DAMAGE_RESISTANCE, 4); }
            case "Lookout" -> give(p, NIGHT_VISION, 15);
            case "Aeronaut" -> { if (p.getVehicle() instanceof WitchBroom) give(p, SLOW_FALLING, 10); }
            case "Prospector" -> { if (!p.level().canSeeSky(p.blockPosition())) give(p, DIG_SPEED, 4); }
            case "Cleanse" -> p.removeEffect(POISON);
            case "Pack" -> { give(pet, DAMAGE_BOOST, 4); give(p, MOVEMENT_SPEED, 4); }
            case "Bodyguard" -> { if (pet.getTarget() != null) give(p, DAMAGE_RESISTANCE, 4); }
            case "Embers" -> { if (p.isOnFire()) give(p, FIRE_RESISTANCE, 4); }
            default -> { }
        }
    }
}
