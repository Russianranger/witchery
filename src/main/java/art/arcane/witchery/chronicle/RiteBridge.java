package art.arcane.witchery.chronicle;

import art.arcane.witchery.chronicle.ChronicleRules.Path;
import art.arcane.witchery.entity.*;
import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.integration.ExileCombat;
import art.arcane.witchery.integration.ExileEffects;
import art.arcane.witchery.item.TaglockItem;
import art.arcane.witchery.item.WitcheryIngredient;
import art.arcane.witchery.lycanthropy.Lycanthropy;
import art.arcane.witchery.registry.*;
import art.arcane.witchery.vampirism.Vampirism;
import art.arcane.witchery.world.DreamTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.effect.*;

class RiteBridge extends OathTools {
    static void restoreHealth(LivingEntity target,float amount) { OracleBrew.restore(target,amount); }
    static float smite(LivingEntity m) {
        return 2.5f*net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(
                net.minecraft.world.item.enchantment.Enchantments.SMITE,m.getMainHandItem());
    }
    static void fire(LivingEntity m,int seconds) { m.setSecondsOnFire(seconds); }
    static OathPlay open(ServerPlayer p) {
        var b=Chronicle.get(p,false);
        return b==null?null:new OathPlay(p,b.data);
    }
    static Path study(CompoundTag d) {
        for (var path:Path.values()) if (path.name().equals(d.getString("path"))) return path;
        return Path.HEDGE;
    }
    static int xp(CompoundTag d,Path path) { return d.getInt("study_"+path); }
    static boolean eligible(ServerPlayer p,CompoundTag d,Path path) {
        var b=Chronicle.get(p,false);
        return b!=null && b.available(path);
    }
    static boolean mortal(ServerPlayer p) { return Vampirism.level(p)==0 && Lycanthropy.rank(p)==0; }
    static boolean shifted(ServerPlayer p) { return Lycanthropy.isShifted(p); }
    static void revert(ServerPlayer p) { Lycanthropy.unchain(p); }
    static boolean enemy(ServerPlayer p,Mob x) { return (PathPerks.hostile(p,x) || boss(x) && !x.hasEffect(WitcheryEffects.ENSLAVED.get())) && !protectedKill(p,x); }
    static boolean boss(Mob m) { return CreatureAlignment.boss(m) || m instanceof NightAdversary; }
    static boolean owned(ServerPlayer p,Mob m) { return GraveHost.bound(p,m); }
    static ServerPlayer keeper(Mob m) { return InfernalInfusion.ownerOf(m); }
    static void order(Mob m,BlockPos q) { InfernalInfusion.orderTo(java.util.List.of(m),q); }
    static Item guide() { return WitcheryItems.FIELD_GRIMOIRE.get(); }
    static Item silver() { return WitcheryIngredient.SILVER_DUST.item(); }
    static boolean job(ServerPlayer p,CompoundTag d) {
        var b=Chronicle.get(p,false); return b!=null && LocalAffairs.active(b);
    }
    static boolean imp(ServerPlayer p) { return !p.serverLevel().getEntitiesOfClass(Imp.class,p.getBoundingBox().inflate(12),i->i.isOwnedBy(p)).isEmpty(); }
    static boolean bark(ServerPlayer p) {
        var b=Chronicle.get(p,false);
        var tag=b==null?null:Lineages.lining(b);
        if (tag==null || tag.getInt("shield")>=Lineages.tier(tag)*4) return false;
        Lineages.charge(tag,5); return true;
    }
    static boolean power(ServerPlayer p,BlockPos q) {
        var altar=art.arcane.witchery.power.AltarPower.nearest(p.serverLevel(),q);
        return altar!=null && altar.consumePower(500);
    }
    static boolean dream(ServerPlayer p) {
        if (p.level().dimension()!=net.minecraft.world.level.Level.OVERWORLD || DreamTravel.isSpiritWalking(p) || DreamTravel.isGhost(p)) return false;
        DreamTravel.requestSleep(p); return true;
    }
    static boolean track(ServerPlayer p,Mob x) {
        var pet=FamiliarBinding.nearby(p);
        return pet!=null && pet.getNavigation().moveTo(x,1.3);
    }
    static boolean sample(ServerPlayer p,Mob x,CompoundTag d) {
        for (var s:p.getInventory().items) if (s.getItem() instanceof TaglockItem && x.getUUID().equals(TaglockItem.boundCreatureId(s))) return true;
        return false;
    }
    static String life(Mob m) {
        var coil=m.getEffect(WitcheryEffects.MORTAL_COIL.get());
        return coil==null || coil.isInfiniteDuration()?"no coil":coil.getDuration()/20+"s left";
    }
    static boolean swap(ServerPlayer p,Mob m) { return m!=null && SoulReliquary.exchange(p,m); }
    static boolean deploy(ServerPlayer p) { return SoulReliquary.exchange(p,null); }
    static void fallen(Mob m) {
        if (!m.getPersistentData().getBoolean("oathVeteran")) return;
        var p=keeper(m);
        var a=p==null?null:open(p);
        if (a!=null && a.has(Oath.UNDYING_HOST)) {
            a.d.putString("lostName",m.getName().getString());
            a.d.putInt("lostKills",m.getPersistentData().getInt("HostKills"));
        }
    }
    static boolean restore(ServerPlayer p,CompoundTag d,Mob m) {
        if (m!=null && owned(p,m) && !m.getPersistentData().getBoolean("oathVeteran") && !(m instanceof SpectralUndead)) {
            m.removeEffectNoUpdate(WitcheryEffects.MORTAL_COIL.get());
            m.getPersistentData().putBoolean("oathVeteran",true); m.setPersistenceRequired(); return true;
        }
        if (!d.contains("lostName")) return false;
        var recruit=EntityType.SKELETON.create(p.serverLevel());
        if (recruit==null) return false;
        recruit.setPos(p.position().add(1.5,0,0));
        if (!p.level().noCollision(recruit) || !p.level().mayInteract(p,recruit.blockPosition())) return false;
        recruit.setCustomName(net.minecraft.network.chat.Component.literal(d.getString("lostName")));
        recruit.getPersistentData().putInt("HostKills",d.getInt("lostKills"));
        recruit.getPersistentData().putBoolean("oathVeteran",true);
        recruit.setPersistenceRequired(); InfernalInfusion.bind(recruit,p);
        if (!p.serverLevel().addFreshEntity(recruit)) return false;
        d.remove("lostName"); return true;
    }
    static String forecast(ServerPlayer p,CompoundTag d) {
        for (var s:p.getInventory().items) if (s.getItem() instanceof MirrorChart c) {
            var result=new java.util.StringJoiner(" • ");
            for (var f:MirrorChart.Affix.values()) if ((c.affixes(s)&f.bit())!=0) result.add(f.title+" "+f.text);
            return result.toString();
        }
        return "Carry a Mirror chart for its affixes. Tonight • "+ChronicleRules.Moon.on(p.server.overworld().getDayTime()/24000).title;
    }
    static void stamp(ItemStack stack,CompoundTag d) { stack.getOrCreateTag().putUUID("oathId",d.getUUID("pactId")); }
    static boolean signed(ItemStack stack,CompoundTag d) {
        return stack.hasTag() && stack.getTag().hasUUID("oathId") && d.hasUUID("pactId") && stack.getTag().getUUID("oathId").equals(d.getUUID("pactId"));
    }
    static boolean bottle(ServerPlayer p,CompoundTag d,boolean harm,boolean take) {
        for (var s:p.getInventory().items) {
            if (!s.is(harm?Items.SPLASH_POTION:Items.POTION)) continue;
            var effects=PotionUtils.getMobEffects(s);
            if (effects.isEmpty() || effects.stream().anyMatch(e->e.getEffect().isBeneficial()==harm)) continue;
            if (take) { d.put(harm?"trapBrew":"nurseBrew",s.copyWithCount(1).save(new CompoundTag())); s.shrink(1); }
            return true;
        }
        return false;
    }
    static void pour(CompoundTag d,LivingEntity m,boolean harm) {
        String k=harm?"trapBrew":"nurseBrew";
        for (var e:PotionUtils.getMobEffects(ItemStack.of(d.getCompound(k)))) {
            if (e.getEffect().isInstantenous()) ExileCombat.dose(e.getEffect(),null,null,m,e.getAmplifier(),1);
            else ExileEffects.add(m, new MobEffectInstance(e));
        }
        d.remove(k);
    }
    static boolean distil(ServerPlayer p,CompoundTag d,boolean harm) {
        var a=open(p);
        if (a==null || !a.pay(Items.GLASS_BOTTLE)) return false;
        var stack=PotionUtils.setPotion(new ItemStack(harm?Items.SPLASH_POTION:Items.POTION),
                harm?switch(d.getInt("curseType")) { case 2 -> Potions.POISON; case 4 -> Potions.SLOWNESS; default -> Potions.WEAKNESS; }:Potions.HEALING);
        if (!p.addItem(stack)) p.drop(stack,false); return true;
    }

    static void tagProfile(ServerPlayer p,CompoundTag state) {
        state.putString("oathProfile",art.arcane.witchery.integration.ExileCharacter.current(p).key());
    }
    static boolean inProfile(ServerPlayer p,CompoundTag state) {
        return !state.contains("oathProfile") || state.getString("oathProfile").equals(
                art.arcane.witchery.integration.ExileCharacter.current(p).key());
    }
    static boolean protectedKill(ServerPlayer p,LivingEntity victim) {
        return victim.hasEffect(WitcheryEffects.ENSLAVED.get()) || Frost.protectedFrom(p,victim)
                || victim instanceof NightAdversary n && !n.belongsTo(Chronicle.get(p,false));
    }

    static void repay(ServerPlayer p,CompoundTag d) {
        var b=Chronicle.get(p,false);
        if (b!=null && b.data==d) Lineages.repay(b);
    }

    static boolean watch(ServerPlayer p,BlockPos at,Mob target) {
        return p.serverLevel().getBlockEntity(at) instanceof Gravewatch ward && ward.bell(p,target);
    }
    static String masteryHint() { return "See Ledger → Mastery journal for goals and rewards."; }
    static void milestone(ServerPlayer p,CompoundTag d,Path path,String key) {
        var b = Chronicle.get(p,false);
        if (b!=null && b.data==d) FieldNotes.mark(b,key);
    }
}
