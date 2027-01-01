package art.arcane.witchery.chronicle;

import art.arcane.witchery.integration.ExileEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;

class OathTools {
    static boolean tend(ServerPlayer p,BlockPos q) {
        var world=p.serverLevel();
        return world.mayInteract(p,q) && !MinecraftForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(
                net.minecraftforge.common.util.BlockSnapshot.create(world.dimension(),world,q),world.getBlockState(q.below()),p));
    }
    static String herb(String name) {
        if (name.contains("belladonna")) return "Belladonna • poison";
        if (name.contains("mandrake")) return "Mandrake • Heartwood";
        if (name.contains("wolfsbane")) return "Wolfsbane • Moonfang";
        if (name.contains("garlic")) return "Garlic • Inquest";
        return "Ripen in light. Save mature growth for sap.";
    }
    static boolean cellar(ServerPlayer p) {
        var a=RiteBridge.open(p);
        if (a==null) return false;
        if (a.station("coffinblock")) return true;
        for (var q:BlockPos.withinManhattan(p.blockPosition(),3,2,3))
            if (a.legal(q) && a.world.getBlockState(q).is(net.minecraft.tags.BlockTags.BEDS)) return true;
        return false;
    }
    static boolean den(ServerPlayer p) {
        var a=RiteBridge.open(p);
        return a!=null && (a.station("wolfaltar") || a.station("covenant_hearth"));
    }
    static boolean crystal(ServerPlayer p) {
        var a=RiteBridge.open(p);
        return a!=null && (a.station("crystalball") || a.station("spirit_well"));
    }
    static boolean post(ServerPlayer p) {
        var a=RiteBridge.open(p);
        return a!=null && (a.station("witching_post") || a.station("covenant_hearth"));
    }
    static boolean exorcise(ServerPlayer p, Mob resident) {
        var a=RiteBridge.open(p);
        if (a==null || !a.summon(EntityType.VEX,"Exiled spirit",400,null)) return false;
        a.saved("lastShade").getPersistentData().putBoolean("backlash",true);
        return true;
    }
    static void nightmare(ServerPlayer p,CompoundTag d) {
        var level=p.serverLevel();
        if (d.hasUUID("returningNightmare") && level.getEntity(d.getUUID("returningNightmare")) instanceof Mob old
                && old.isAlive() && old.getPersistentData().getBoolean("oathNightmare")) return;
        for (var facing:net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var q=p.blockPosition().relative(facing,3);
            if (!level.hasChunkAt(q) || !level.mayInteract(p,q) || !level.getWorldBorder().isWithinBounds(q)
                    || level.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL) continue;
            var enemy=EntityType.HUSK.create(level);
            if (enemy==null) return;
            enemy.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(q));
            if (!level.noCollision(enemy)) continue;
            enemy.setTarget(p);
            enemy.setCanPickUpLoot(false);
            enemy.setCustomName(net.minecraft.network.chat.Component.literal("Unfinished nightmare"));
            enemy.getPersistentData().putBoolean("oathNightmare",true);
            int affix=d.getInt("eaten");
            ExileEffects.add(enemy, new net.minecraft.world.effect.MobEffectInstance(switch (affix) {
                case 1 -> net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED;
                case 2 -> net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE;
                case 4 -> net.minecraft.world.effect.MobEffects.REGENERATION;
                case 8 -> net.minecraft.world.effect.MobEffects.ABSORPTION;
                default -> net.minecraft.world.effect.MobEffects.DAMAGE_BOOST;
            },600,Math.max(0,d.getInt("haunt")-1)));
            if (level.addFreshEntity(enemy)) {
                d.putUUID("returningNightmare",enemy.getUUID());
                return;
            }
        }
    }
    static ItemStack slot(ServerPlayer p,boolean armour) {
        if (armour) return p.getItemBySlot(EquipmentSlot.CHEST);
        return p.getMainHandItem().isDamageableItem()?p.getMainHandItem():p.getOffhandItem();
    }
    static boolean relic(ServerPlayer p,CompoundTag d,boolean bind) {
        boolean armour=bind ? p.isShiftKeyDown() || !slot(p,false).isDamageableItem():d.getBoolean("armourRelic");
        var stack=slot(p,armour);
        if (stack.getCount()!=1 || !stack.isDamageableItem()) return false;
        if (bind) {
            d.putBoolean("armourRelic",armour);
            d.putUUID("pactId",java.util.UUID.randomUUID());
            RiteBridge.stamp(stack,d);
            return true;
        }
        return d.getString("patron").equals(d.getString("relicName")) && RiteBridge.signed(stack,d);
    }
    static boolean transfer(ServerPlayer p,CompoundTag d) {
        if (!relic(p,d,false)) return false;
        boolean next=!d.getBoolean("armourRelic");
        var stack=slot(p,next);
        if (stack.getCount()!=1 || !stack.isDamageableItem()) return false;
        d.putBoolean("armourRelic",next);
        d.putUUID("pactId",java.util.UUID.randomUUID());
        RiteBridge.stamp(stack,d);
        return true;
    }
    static boolean sacrifice(ServerPlayer p,CompoundTag d,boolean consume) {
        if (!relic(p,d,false)) return false;
        if (consume) slot(p,d.getBoolean("armourRelic")).shrink(1);
        return true;
    }
}
