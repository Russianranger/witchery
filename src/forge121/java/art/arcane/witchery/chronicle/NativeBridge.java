package art.arcane.witchery.chronicle;

import art.arcane.witchery.chronicle.ChronicleRules.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.effect.*;
import static art.arcane.witchery.chronicle.NativeWitchery.*;
import static art.arcane.witchery.chronicle.NativeJournal.book;

/** Edition adapter. No dependencies on the 1.20 registries or save layout. */
class RiteBridge extends OathTools {
    static void restoreHealth(LivingEntity target,float amount) { target.heal(amount); }
    static OathPlay open(ServerPlayer p) {
        return canWork(p) && p.getPersistentData().contains(ROOT) ? new OathPlay(p,book(p)):null;
    }
    static Path study(CompoundTag d) { return NativeJournal.path(d); }
    static int xp(CompoundTag d,Path path) { return d.getInt(path.name()); }
    static boolean eligible(ServerPlayer p,CompoundTag d,Path path) { return canWork(p); }
    static boolean mortal(ServerPlayer p) { return book(p).getString("vowBody").isEmpty(); }
    static boolean shifted(ServerPlayer p) {
        var a=open(p);
        return a!=null && (a.study==Path.WOLF || OathBook.physical(a.d,Path.WOLF)) && !a.live("spentForm");
    }
    static void revert(ServerPlayer p) { book(p).putLong("spentForm",p.level().getGameTime()+600); }
    static boolean enemy(ServerPlayer p,Mob x) { return NativeHost.foe(x); }
    static boolean boss(Mob m) { return m.getPersistentData().contains("witcheryTrialExpiry") || m.getMaxHealth()>=100; }
    static boolean owned(ServerPlayer p,Mob m) { return NativeHost.ours(p,m) && m.distanceToSqr(p)<=256; }
    static ServerPlayer keeper(Mob m) {
        if (!NativeHost.bound(m)) return null;
        return m.getServer().getPlayerList().getPlayer(m.getPersistentData().getUUID(NativeHost.OWNER));
    }
    static void order(Mob m,BlockPos q) {
        m.getPersistentData().putLong("postUntil",m.level().getGameTime()+600);
        m.getPersistentData().putLong("post",q.asLong());
        m.getNavigation().moveTo(q.getX()+.5,q.getY(),q.getZ()+.5,1.25);
    }
    static Item guide() { return BOOK.get(); }
    static Item silver() { return Items.IRON_INGOT; }
    static boolean job(ServerPlayer p,CompoundTag d) { return NativeJournal.active(p); }
    static boolean imp(ServerPlayer p) { return NativeJournal.companion(p)!=null; }
    static boolean bark(ServerPlayer p) {
        var d=book(p);
        int cap=d.getInt("bark")*4;
        if (d.getInt("shield")>=cap) return false;
        d.putInt("shield",Math.min(cap,d.getInt("shield")+5)); return true;
    }
    static boolean power(ServerPlayer p,BlockPos q) { return open(p).pay(THREAD.get()); }
    static boolean dream(ServerPlayer p) {
        var a=open(p);
        if (a==null || !a.station("spirit_well") || a.live("combat")) return false;
        a.woke(); a.set("spirit",160); return true;
    }
    static boolean track(ServerPlayer p,Mob x) {
        var pet=NativeJournal.companion(p);
        return pet!=null && pet.getNavigation().moveTo(x,1.3);
    }
    static boolean sample(ServerPlayer p,Mob x,CompoundTag d) {
        if (d.hasUUID("sample") && x.getUUID().equals(d.getUUID("sample"))) { d.remove("sample"); return true; }
        if (open(p).pay(Items.STRING)) { d.putUUID("sample",x.getUUID()); tell(p,"Sample collected. Invoke on this target again."); }
        return false;
    }
    static String life(Mob m) { return m.getPersistentData().contains("oathEnd")?"temporary":"sentry"; }
    static boolean swap(ServerPlayer p,Mob wounded) {
        var d=book(p);
        if (wounded==null || !NativeHost.ours(p,wounded) || wounded.distanceToSqr(p)>36 || wounded.isLeashed()
                || wounded.isPassenger() || wounded.isVehicle() || !d.contains("keptGuard")) return false;
        var original=wounded.saveWithoutId(new CompoundTag());
        var old=d.getUUID("fieldGuard");
        d.remove("fieldGuard");
        for (var s:p.getInventory().items) {
            if (!s.is(RELIQUARY.get()) || !NativeHost.key(s).hasUUID(NativeHost.KEY)) continue;
            for (var side:net.minecraft.core.Direction.Plane.HORIZONTAL)
                if (NativeHost.deploy(p,s,wounded.blockPosition().relative(side))) {
                    d.put("keptGuard",original); NativeHost.seal(p,s); wounded.discard(); open(p).prove(Oath.DEATHLORD); return true;
                }
        }
        d.putUUID("fieldGuard",old); return false;
    }
    static boolean deploy(ServerPlayer p) {
        for (var s:p.getInventory().items) if (s.is(RELIQUARY.get()))
            for (var side:net.minecraft.core.Direction.Plane.HORIZONTAL)
                if (NativeHost.deploy(p,s,p.blockPosition().relative(side,2))) return true;
        return false;
    }
    static void fallen(Mob m) {
        var p=keeper(m);
        if (p!=null && m.getPersistentData().getBoolean("oathVeteran")) book(p).putBoolean("lost",true);
    }
    static boolean restore(ServerPlayer p,CompoundTag d,Mob m) {
        if (m!=null && owned(p,m) && !m.getPersistentData().getBoolean("oathVeteran")) {
            m.getPersistentData().putBoolean("oathVeteran",true); m.setPersistenceRequired(); return true;
        }
        if (!d.getBoolean("lost") || d.contains("fieldGuard")) return false;
        var guard=EntityType.WITHER_SKELETON.create(p.serverLevel());
        if (guard==null) return false;
        guard.setPos(p.position().add(1.5,0,0));
        if (!p.level().noCollision(guard) || !p.level().mayInteract(p,guard.blockPosition())) return false;
        guard.getPersistentData().putUUID(NativeHost.OWNER,p.getUUID());
        guard.getPersistentData().putBoolean("oathVeteran",true);
        guard.setPersistenceRequired(); guard.setCanPickUpLoot(false);
        if (!p.serverLevel().addFreshEntity(guard)) return false;
        d.putUUID("fieldGuard",guard.getUUID()); d.remove("lost"); return true;
    }
    static String forecast(ServerPlayer p,CompoundTag d) {
        int step=d.getInt("stage")+1, seed=Math.floorMod(d.getInt("seed")+3*step,5);
        return "Thread • "+NativeTrials.ROOMS[seed]+" / diamond • "+NativeTrials.ROOMS[(seed+1)%5]+" / "+ChronicleRules.Moon.on(NativeJournal.day(p)).title;
    }
    static void stamp(ItemStack stack,CompoundTag d) {
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putUUID("oathId",d.getUUID("pactId")));
    }
    static boolean signed(ItemStack stack,CompoundTag d) {
        var tag=NativeHost.key(stack);
        return tag.hasUUID("oathId") && d.hasUUID("pactId") && tag.getUUID("oathId").equals(d.getUUID("pactId"));
    }
    static boolean bottle(ServerPlayer p,CompoundTag d,boolean harm,boolean take) {
        for (var s:p.getInventory().items) {
            if (!s.is(harm?Items.SPLASH_POTION:Items.POTION)) continue;
            var contents=s.get(DataComponents.POTION_CONTENTS);
            if (contents==null || !contents.hasEffects()) continue;
            boolean valid=true;
            for (var effect:contents.getAllEffects()) if (effect.getEffect().value().isBeneficial()==harm) valid=false;
            if (!valid) continue;
            if (take) { d.put(harm?"trapBrew":"nurseBrew",s.copyWithCount(1).save(p.registryAccess())); s.shrink(1); }
            return true;
        }
        return false;
    }
    static void pour(CompoundTag d,LivingEntity m,boolean harm) {
        String k=harm?"trapBrew":"nurseBrew";
        var contents=ItemStack.parseOptional(m.registryAccess(),d.getCompound(k)).get(DataComponents.POTION_CONTENTS);
        if (contents!=null) for (var e:contents.getAllEffects()) {
            if (e.getEffect().value().isInstantenous()) e.getEffect().value().applyInstantenousEffect(null,null,m,e.getAmplifier(),1);
            else m.addEffect(new MobEffectInstance(e));
        }
        d.remove(k);
    }
    static boolean distil(ServerPlayer p,CompoundTag d,boolean harm) {
        if (!open(p).pay(Items.GLASS_BOTTLE)) return false;
        var stack=PotionContents.createItemStack(harm?Items.SPLASH_POTION:Items.POTION,
                harm?switch(d.getInt("curseType")) { case 2 -> Potions.POISON; case 4 -> Potions.SLOWNESS; default -> Potions.WEAKNESS; }:Potions.HEALING);
        if (!p.addItem(stack)) p.drop(stack,false); return true;
    }
    static float smite(LivingEntity m) {
        var smite=m.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SMITE);
        return 2.5f*net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(smite,m.getMainHandItem());
    }
    static void fire(LivingEntity m,int seconds) { m.igniteForSeconds(seconds); }

    static void tagProfile(ServerPlayer p,CompoundTag state) { /* Native has a single local profile. */ }
    static boolean inProfile(ServerPlayer p,CompoundTag state) { return true; }
    static boolean protectedKill(ServerPlayer p,LivingEntity victim) {
        return NativeHost.bound(victim) || victim instanceof net.minecraft.world.entity.monster.ZombieVillager;
    }

    static void repay(ServerPlayer p,CompoundTag d) {
        if (d.getInt("debt")<=0) return;
        d.putInt("debt",d.getInt("debt")-1);
        NativeWitchery.tell(p,"Service repaid one patron debt.");
    }

    static boolean watch(ServerPlayer p,BlockPos pos,Mob raider) {
        var level=p.serverLevel();
        if (level.dimension()!=net.minecraft.world.level.Level.OVERWORLD || !level.getBlockState(pos).is(WATCH.get())
                || level.hasNeighborSignal(pos)) return false;
        var d=book(p);
        int tier=d.getInt("watch");
        if (tier<1 || !d.contains("anchor") || d.getLong("anchor")!=pos.asLong()) return false;
        if (raider==null) return true;
        if (d.getInt("bank")<5 || !NativeHost.foe(raider) || !pos.closerToCenterThan(raider.position(),4+tier)
                || level.clip(new net.minecraft.world.level.ClipContext(pos.above().getCenter(),raider.getEyePosition(),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p))
                .getType()!=net.minecraft.world.phys.HitResult.Type.MISS || !raider.hurt(p.damageSources().magic(),tier+1)) return false;
        d.putInt("bank",d.getInt("bank")-5);
        return true;
    }
    static String masteryHint() { return "Cast core and tip, swear an oath, pass a trial and choose rank six. Automatic reward."; }
    static void milestone(ServerPlayer p,CompoundTag d,Path path,String key) {
        d.putBoolean("goal_"+key,true);
        String seal="prize_"+OathBook.goal(path,"core");
        if (OathBook.completed(d,path)==5 && !d.getBoolean(seal)) {
            d.putBoolean(seal,true);
            NativeWitchery.give(p,THREAD.get());
            for (int i=0;i<3;i++) NativeWitchery.give(p,Items.EXPERIENCE_BOTTLE);
            NativeWitchery.tell(p,path.title+" mastery complete. You earned a Lucid Thread and three bottles of enchanting.");
        }
    }
}
