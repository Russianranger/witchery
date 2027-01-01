package art.arcane.witchery.chronicle;

import art.arcane.witchery.integration.ExileCombat;
import art.arcane.witchery.integration.ExileEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;
import java.util.List;

import static art.arcane.witchery.chronicle.Oath.*;
import static net.minecraft.world.effect.MobEffects.*;

/** Invoke only after a fresh server check. Menu rows carry identifiers, never a client target or cost. */
final class OathPlay extends OathField {
    OathPlay(ServerPlayer player, CompoundTag book) { super(player,book); }
    @Override void perform(Oath a) {
        if (a.rank<1 || !active(a.path) || rank(a.path)<a.rank || a.rank>=3 && !has(a)) return;
        if (live("rite."+a)) { say("Recovering • "+((d.getLong("rite."+a)-now+19)/20)+"s"); return; }
        Mob x=target(this::foe);
        BlockPos q=aim();
        boolean ok=switch(a.path) {
            case NECROMANCER -> grave(a,x,q);
            case HEDGE -> hedge(a,x,q);
            case HUNTER -> hunter(a,x,q);
            case VAMPIRE -> blood(a,x,q);
            case WOLF -> moon(a,x,q);
            case DEMONOLOGIST -> pact(a,x,q);
            case DREAMER -> dream(a,x,q);
        };
        if (ok) {
            set("rite."+a,a==CORPSE_EXPLOSION?10:a.rank==6?1200:a.rank>=4?300:40);
            if (message.isEmpty()) say(a.label+" • ready");
        } else if (message.isEmpty()) say("Check conditions • "+a.hint);
    }
    boolean grave(Oath a,Mob x,BlockPos q) {
        Mob guard=target(this::member);
        var group=troops();
        switch(a) {
            case GRAVECALLER:
                if (group.isEmpty()) return fail("Bind a servant first.");
                for (var m:group) {
                    m.getNavigation().moveTo(p,1.2);
                    say(m.getName().getString()+" • "+Math.round(m.getHealth())+"/"+(int)m.getMaxHealth()+" • "+RiteBridge.life(m));
                }
                return true;
            case DEATH_ATTUNEMENT: return say("Souls "+num("soul")+"/12 • hostile kills charge once per four seconds.");
            case DEATHLORD:
                if (guard==null || shade(guard)) return false;
                d.putUUID("sworn",guard.getUUID());
                if (capacity()==3) { guard.setPersistenceRequired(); ExileEffects.add(guard, new MobEffectInstance(DAMAGE_BOOST,800,1)); }
                return say("Guard appointed • command "+capacity());
            case BONE_AEGIS:
                if (guard==null) return false;
                d.putUUID("sworn",guard.getUUID()); return true;
            case UNHOLY_COMMUNION:
                if (group.isEmpty() || num("soul")==0) return false;
                add("soul",-1,12); RiteBridge.restoreHealth(p,3);
                for (var m:group) RiteBridge.restoreHealth(m,4);
                return true;
            case RAISE_THE_FALLEN: return say("Automatic on a bound kill. Echoes cannot raise another.");
            case CORPSE_EXPLOSION:
                if (guard==null || !shade(guard) || !guard.getPersistentData().getBoolean("thrall")) {
                    if (num("soul")==0 || !summon(EntityType.ZOMBIE,"Disposable thrall",300,x)) return false;
                    add("soul",-1,12); saved("lastShade").getPersistentData().putBoolean("thrall",true);
                    return say("Thrall called. Aim at it and invoke again.");
                }
                for (var m:mobs(20,t->foe(t)&&t.distanceToSqr(guard)<=25 && guard.hasLineOfSight(t))) {
                    ExileCombat.hurt(m,p.damageSources().playerAttack(p),7,"Shadow"); m.addEffect(new MobEffectInstance(WITHER,100));
                }
                guard.discard(); return true;
            case UNDYING_HOST:
                if (!station("soul_forge") || num("soul")<3 || !RiteBridge.restore(p,d,guard)) return false;
                add("soul",-3,12); return true;
            case BLACK_PROCESSION:
                int n=0;
                while (num("soul")>0 && n<capacity() && (RiteBridge.deploy(p) || summon(EntityType.SKELETON,"Procession",500,x))) {
                    add("soul",-1,12); n++;
                }
                return n>0;
            case LICH:
                if (guard!=null && num("soul")>0) {
                    RiteBridge.restoreHealth(guard,6); ExileEffects.add(guard, new MobEffectInstance(DAMAGE_RESISTANCE,300));
                    add("soul",-1,12); if (live("combat")) prove(LICH);
                    return true;
                }
                return say(d.getString("vessel")+" • aim at a servant to spend one soul protecting it.");
            case ANCHORED_SOUL:
                if (!station("soul_forge") || !clear(p.blockPosition()) || !pay(Items.ECHO_SHARD)) return false;
                pin("anchor",p.blockPosition()); pin("forge",nearby("soul_forge")); return true;
            case WANDERING_SOUL:
                if (!live("spirit")) return say("Carry an echo shard and three souls. Find clear ground away from enemies.");
                return escape();
            case SOUL_SIPHON:
                if (x==null || !x.hasEffect(WITHER)) return false;
                x.removeEffect(WITHER); RiteBridge.restoreHealth(p,5); add("soul",2,12); return true;
            case DEATHS_HARVEST:
                if (num("soul")<2) return false;
                if (x!=null) { ExileCombat.hurt(x,p.damageSources().playerAttack(p),10,"Shadow"); x.addEffect(new MobEffectInstance(WITHER,120)); }
                else if (!summon(EntityType.VEX,"Harvest spirit",360,null)) return false;
                add("soul",-2,12); return true;
            case ARCHLICH:
                if (guard==null) return false;
                d.putUUID("conduit",guard.getUUID()); set("conduitLive",600); return true;
            case THE_DEATHLESS:
                if (station("soul_forge") && num("shells")<3 && pay(Items.BONE_BLOCK)) { add("shells",1,3); return say("Shells "+num("shells")); }
                if (num("shells")==0 || !RiteBridge.dream(p)) return false;
                add("shells",-1,3); return true;
            default: return false;
        }
    }

    boolean hedge(Oath a,Mob x,BlockPos q) {
        var root=at("root",has(OLD_ORCHARD)?32:14);
        var ally=ally();
        switch(a) {
            case HERB_LORE:
                if (q==null || !(world.getBlockState(q).getBlock() instanceof CropBlock c)) return false;
                return say(block(q)+" • "+c.getAge(world.getBlockState(q))+"/"+c.getMaxAge()+" • light "+world.getRawBrightness(q,0)+" • "+RiteBridge.herb(block(q)));
            case THE_SECOND_HARVEST: return draw(q,true,true);
            case GREENWARDEN: case WALKING_GARDEN: case OLD_ORCHARD:
                if (live("tree") || q==null || !(world.getBlockState(q).getBlock() instanceof CropBlock)) return false;
                if (root==null || !q.equals(root)) {
                    // A destroyed crop can be replaced without abandoning an entire branch.
                    boolean lost=root!=null && !(world.getBlockState(root).getBlock() instanceof CropBlock);
                    if (!lost && d.contains("rootPos") && (!has(WALKING_GARDEN) || !pay(Items.FLOWER_POT))) return false;
                    d.remove("rootFed"); d.remove("shelter"); d.remove("oathSanctuary");
                    pin("root",q);
                }
                if (num("sap")>0) { d.putBoolean("rootFed",true); add("sap",-1,8); set("shelter",has(OLD_ORCHARD)?2400:900); }
                return say("Root "+q.toShortString()+" • spend sap here for shelter.");
            case BARKWEAVER:
                if (num("sap")==0 || !RiteBridge.bark(ally instanceof ServerPlayer s?s:p)) return false;
                add("sap",-1,8); return true;
            case NURSE_TREE: return root!=null && !d.contains("nurseBrew") && RiteBridge.bottle(p,d,false,true);
            case THE_WALKING_WOOD:
                if (root==null || num("sap")<4 || !summon(EntityType.IRON_GOLEM,"Walking Wood",1000,x)) return false;
                add("sap",-4,8); set("tree",1000); saved("lastShade").getPersistentData().putBoolean("greater",true); return true;
            case SANCTUARY:
                if (root==null || !(world.getBlockState(root).getBlock() instanceof CropBlock)) return false;
                var bed=new java.util.ArrayList<BlockPos>();
                for (var pos:BlockPos.betweenClosed(root.offset(-2,0,-2),root.offset(2,0,2))) {
                    if (legal(pos) && world.getBlockState(pos).getBlock() instanceof CropBlock crop && crop.isMaxAge(world.getBlockState(pos))
                            && RiteBridge.tend(p,pos)) bed.add(pos.immutable());
                }
                if (bed.size()<4 || !confirm("yield_"+bed.size()+"_plants")) return false;
                for (var pos:bed) world.setBlockAndUpdate(pos,((CropBlock)world.getBlockState(pos).getBlock()).getStateForAge(0));
                set("shelter",6000); set("oathSanctuary",6000); return true;
            case HAG:
                LivingEntity victim=ally==null?p:ally;
                if (num("knots")>=3 || !extract(victim)) return false;
                d.putInt("knot"+num("knots"),num("curseType"));
                add("knots",1,3); d.putLong("leakDay",day()+1); return say("Knot held until dawn.");
            case SCAPEGOAT:
                if (num("knots")==0 || num("poppetType")!=0 || !pay(Items.STRING)) return false;
                d.putInt("poppetType",num("curseType")); break;
            case BITTER_HARVEST:
                if (num("knots")==0 || num("blighted")>=3 || !draw(q,false,true)) return false;
                add("blighted",1,3); break;
            case MALEFICE:
                if (x==null || num("knots")==0 || !RiteBridge.sample(p,x,d)) return false;
                afflict(x); prove(HAG); break;
            case BLACK_APOTHECARY:
                if (num("knots")==0 || !RiteBridge.distil(p,d,x!=null)) return false;
                prove(HAG); break;
            case THE_CROOKED_HOUSE:
                if (num("knots")==0 || !trap("house",q)) return false;
                d.putInt("thresholdCurse",num("curseType"));
                break;
            case WITCHES_SABBATH:
                if (num("knots")<3 || !station("covenant_hearth")) return false;
                for (var m:mobs(18,this::friend)) extract(m);
                for (var m:mobs(18,this::lesser)) { afflict(m); m.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN,240,5)); }
                d.remove("knots"); return true;
            default: return false;
        }
        popKnot(); return true;
    }
    private void popKnot() {
        add("knots",-1,3);
        d.remove("knot"+num("knots"));
        d.putInt("curseType",num("knot"+(num("knots")-1)));
    }
    boolean extract(LivingEntity m) {
        int type=m.removeEffect(WITHER)?1:m.removeEffect(POISON)?2:m.removeEffect(WEAKNESS)?3:m.removeEffect(MOVEMENT_SLOWDOWN)?4:0;
        if (type!=0) d.putInt("curseType",type);
        return type!=0;
    }
    void afflict(LivingEntity m) {
        ExileEffects.add(m, new MobEffectInstance(switch(num("curseType")) {
            case 1 -> WITHER; case 2 -> POISON; case 4 -> MOVEMENT_SLOWDOWN; default -> WEAKNESS;
        },num("blighted")>0?300:140));
        add("blighted",-1,3);
    }

    boolean hunter(Oath a,Mob x,BlockPos q) {
        var trail=saved("quarry");
        var home=at("bell",36);
        var resident=target(m->m instanceof Villager);
        switch(a) {
            case READ_THE_SCENE: return readTrace(target(m->foe(m)||friend(m)));
            case PREPARE_THE_HUNT:
                if (trail==null || num("silver")>=3 || !RiteBridge.post(p) || !pay(RiteBridge.silver())) return false;
                d.putString("caseType",trail.getType().toString()); add("silver",1,3); return true;
            case WITCHFINDER:
                if (x==null) return false;
                if (x!=trail) d.remove("tells");
                return mark(x);
            case SILVER_SNARE:
                if (num("silver")==0 || !trap("snare",q)) return false;
                add("silver",-1,3); return true;
            case HEXBREAKER:
                if (x==null || x!=trail || num("silver")>=3 || find(Items.GLASS_BOTTLE).isEmpty() || !counter(x)) return false;
                pay(Items.GLASS_BOTTLE); add("silver",1,3); prove(WITCHFINDER); return true;
            case BLOODHOUND:
                if (trail==null || !RiteBridge.track(p,trail)) return false;
                return say("Trail • "+trail.blockPosition().toShortString());
            case FALSE_TRAIL:
                if (!lesser(trail) || !legal(q) || !q.closerThan(trail.blockPosition(),16) || !pay(Items.ROTTEN_FLESH)) return false;
                lure(trail,q); return true;
            case THE_BLACK_BOOK:
                if (d.getString("archived").isEmpty() || num("silver")>=3) return false;
                add("silver",1,3); d.putString("caseType",d.getString("archived")); return true;
            case LAST_WARRANT:
                if (x==null || x!=trail || num("tells")<3) return false;
                ExileEffects.add(x, new MobEffectInstance(WEAKNESS,300,2)); x.addEffect(new MobEffectInstance(GLOWING,300));
                for (var m:world.getEntitiesOfClass(ServerPlayer.class,p.getBoundingBox().inflate(12),s->s==p||friend(s)))
                    ExileEffects.add(m, new MobEffectInstance(DAMAGE_BOOST,200,1));
                d.remove("tells"); return true;
            case BELLWARDEN:
                BlockPos bell=nearby("minecraft:bell");
                if (bell==null || !pay(Items.COPPER_INGOT)) return false;
                pin("bell",bell); d.putInt("bellCharge",6); d.remove("escort"); return true;
            case ESCORT:
                if (home==null || resident==null) return false;
                d.putUUID("escort",resident.getUUID()); return true;
            case WATCHTOWER:
                if (home==null) return false;
                for (var pos:BlockPos.withinManhattan(p.blockPosition(),4,3,4)) {
                    if (legal(pos) && RiteBridge.watch(p,pos,null)) {
                        pin("tower",pos); set("watchOath",2400);
                        return say("Watchtower linked for 120s. Each shot spends ward power.");
                    }
                }
                return fail("Stand beside your own upgraded Gravewatch. Turn off its redstone signal.");
            case SILVER_THRESHOLD:
                if (home==null || find(RiteBridge.silver()).isEmpty() || !trap("silver",q)) return false;
                return pay(RiteBridge.silver());
            case EXORCIST:
                if (home==null || resident==null || !resident.hasEffect(WEAKNESS) && !resident.hasEffect(POISON)) return false;
                if (!RiteBridge.exorcise(p,resident)) return false;
                resident.removeEffect(WEAKNESS); resident.removeEffect(POISON); prove(BELLWARDEN); return true;
            case DAWN_PATROL:
                if (home==null || q==null || num("bellCharge")==0 || !summon(EntityType.ALLAY,"Dawn patrol",500,null)) return false;
                for (var m:mobs(24,v->v instanceof Villager)) lure(m,q);
                add("bellCharge",-1,6); return true;
            case LAST_TOLL:
                if (home==null || num("bellCharge")==0) return false;
                for (var m:mobs(32,t->lesser(t)&&t.blockPosition().closerThan(home,18))) {
                    m.setTarget(null); m.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN,300,7));
                }
                d.remove("bellCharge"); return true;
            default: return false;
        }
    }

    boolean blood(Oath a,Mob x,BlockPos q) {
        Mob resident=target(m->m instanceof Villager v && !v.isBaby() && v.getLastHurtByMob()==null);
        Mob retainer=saved("retainer");
        var ally=ally();
        switch(a) {
            case BLOOD_MEMORY: return say(live("fedOath")?"Fresh blood • "+BlockPos.of(d.getLong("feedPos")).toShortString():"Feed first.");
            case THE_CELLAR:
                if (!RiteBridge.cellar(p)) return false;
                if (live("fedOath")) return decant();
                if (num("oathVintage")==0) return false;
                RiteBridge.restoreHealth(p,5); p.getFoodData().eat(4,.4f); break;
            case BLOOD_REGENT:
                if (d.contains("promised") || resident==null || !night() || !pay(Items.EMERALD)) return false;
                pledge(resident); return say("Protect this resident through dawn. Stay within 24 blocks.");
            case STEWARD:
                if (retainer==null || num("oathVintage")==0) return false;
                set("ration",12000); return true;
            case ENVOY:
                if (!night() || resident==null || retainer==null || resident==retainer || !d.getBoolean("served")) return false;
                pledge(resident); return say("New household pledged. Protect this resident within 24 blocks until dawn.");
            case BLOOD_TITHE:
                if (retainer==null || !d.getBoolean("served") || num("oathVintage")>=6) return false;
                d.remove("served"); add("oathVintage",1,6); return true;
            case ROYAL_VEIN:
                if (!(ally instanceof ServerPlayer other) || num("oathVintage")<1 || p.getHealth()<8) return false;
                var o=RiteBridge.open(other);
                if (o==null) return false;
                o.d.putUUID("sponsorVein",p.getUUID()); o.set("vein",1200); break;
            case COURT_OF_MIDNIGHT:
                if (!night() || !d.getBoolean("served") || num("oathVintage")==0 || mobs(20,m->m instanceof Villager).size()<3
                        || !summon(EntityType.IRON_GOLEM,"Court guard",1200,null)) return false;
                for (var m:mobs(24,this::foe)) m.addEffect(new MobEffectInstance(GLOWING,600));
                for (var m:mobs(24,this::friend)) ExileEffects.add(m, new MobEffectInstance(REGENERATION,400));
                break;
            case CRIMSON_MASQUERADE:
                if (num("oathVintage")==0 || live("combat")) return false;
                set("glamour",1200); p.addEffect(new MobEffectInstance(INVISIBILITY,1200)); break;
            case NOSFERATU:
                for (var m:mobs(24,t->foe(t)&&t.getHealth()<t.getMaxHealth())) mark(m);
                for (var m:mobs(10,t->t instanceof Villager)) m.getNavigation().moveTo(m.getX()*2-p.getX(),m.getY(),m.getZ()*2-p.getZ(),1.3);
                return true;
            case BAT_SWARM:
                if (world.getMaxLocalRawBrightness(p.blockPosition())>11) return false;
                p.push(p.getLookAngle().x*1.8,.9,p.getLookAngle().z*1.8); p.hurtMarked=true;
                p.addEffect(new MobEffectInstance(SLOW_FALLING,90)); set("swarm",80); return true;
            case CEILING_STALKER:
                if (world.getBlockState(p.blockPosition().above(2)).isAir()) return false;
                set("hanging",180); return true;
            case NIGHT_FEAST:
                if (!live("fedOath") || x==null || x.getHealth()>=x.getMaxHealth()) return false;
                mark(x); p.addEffect(new MobEffectInstance(INVISIBILITY,200)); return true;
            case BLOOD_MIST:
                if (num("oathVintage")<1) return false;
                set("mistOath",140); p.addEffect(new MobEffectInstance(INVISIBILITY,140)); p.addEffect(new MobEffectInstance(MOVEMENT_SPEED,140,2)); break;
            case ECLIPSE:
                if (num("oathVintage")==0) return false;
                set("eclipse",num("oathVintage")*300); pin("eclipse",p.blockPosition()); d.remove("oathVintage"); return true;
            case FIRST_HUNGER:
                if (x==null || x.distanceToSqr(p)>16 || !live("fedOath")) return false;
                x.getPersistentData().putUUID("hungerThief",p.getUUID());
                x.getPersistentData().putLong("stealHeal",now+400); return mark(x);
            default: return false;
        }
        add("oathVintage",-1,6); return true;
    }
    boolean moon(Oath a,Mob x,BlockPos q) {
        var wolves=mobs(24,this::pack);
        var den=at("oathDen",32);
        var scent=at("scent",28);
        if (a==DEN_RITES) {
            if (!RiteBridge.den(p)) return false;
            pin("oathDen",p.blockPosition()); return true;
        }
        if (!RiteBridge.shifted(p)) return fail("Shift before invoking this howl.");
        switch(a) {
            case SCENT:
                if (x==null || x.getHealth()>=x.getMaxHealth() || world.isRaining() && wolves.isEmpty() && (!live("trailWhite") || x!=saved("quarry"))) return false;
                pin("scent",x.blockPosition()); set("scent",900); return mark(x);
            case PACK_ALPHA:
                if (wolves.isEmpty() || scent==null || !live("scent")) return false;
                for (var w:wolves) { lure(w,scent); if (x!=null) w.setTarget(x); }
                d.remove("scent"); return true;
            case VANGUARD: case TRAIL_RUNNERS: case SHEPHERD: case DEN_KEEPERS: case MANY_VOICES:
                if (wolves.size()<2 || (a==DEN_KEEPERS && den==null) || (a==VANGUARD || a==TRAIL_RUNNERS) && x==null) return false;
                int index=0;
                for (var w:wolves) {
                    int dir=(index++%2==0?1:-1);
                    if (a==DEN_KEEPERS) {
                        lure(w,den); RiteBridge.restoreHealth(w,4); set("denGuard",1200);
                    } else if (a==SHEPHERD || a==MANY_VOICES && dir==1) {
                        var threat=mobs(16,t->foe(t) && t.getTarget()!=null && friend(t.getTarget()));
                        if (!threat.isEmpty()) w.setTarget(threat.get(0)); else w.getNavigation().moveTo(p,1.2);
                        ExileEffects.add(w, new MobEffectInstance(DAMAGE_RESISTANCE,300));
                    } else if (x!=null) {
                        w.getNavigation().moveTo(x.getX()+dir*3,x.getY(),x.getZ(),1.5); w.setTarget(x);
                        if (a==TRAIL_RUNNERS) x.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN,120,2));
                        if (a==VANGUARD && lesser(x)) x.setTarget(p);
                    }
                }
                if (a==MANY_VOICES) for (var m:mobs(18,t->friend(t)&&t.getHealth()<t.getMaxHealth())) { RiteBridge.restoreHealth(m,6); if (den!=null) lure(m,den); }
                return true;
            case THE_WILD_HUNT:
                if (wolves.isEmpty() || num("oathRage")<3 || x==null || !summon(EntityType.WOLF,"Moon echo",600,x)) return false;
                for (int i=1;i<Math.min(wolves.size(),4);i++) summon(EntityType.WOLF,"Moon echo",600,x);
                add("oathRage",-3,8); return true;
            case GREAT_WOLF:
                if (!wolves.isEmpty() || scent==null || !live("scent") || !clear(scent)) return false;
                if (!confirm("pounce_"+scent.asLong())) return false;
                if (!jump(scent)) return false;
                d.remove("scent"); return true;
            case DIRE_FORM:
                if (!world.noCollision(p,p.getBoundingBox().inflate(.45,0,.45))) return false;
                set("braced",200); return true;
            case GHOST_WOLF:
                if (world.canSeeSky(p.blockPosition())) return false;
                set("wolfHide",240); p.addEffect(new MobEffectInstance(INVISIBILITY,240)); return true;
            case HAMSTRING: case REND:
                if (x==null || x.distanceToSqr(p)>36 || num("pace")<2) return false;
                boolean front=x.getLookAngle().dot(p.position().subtract(x.position()).normalize())>.25;
                d.remove("pace");
                if ((a==REND)!=front) { ExileEffects.add(p, new MobEffectInstance(WEAKNESS,100)); return true; }
                if (a==HAMSTRING) x.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN,140,4));
                else x.getPersistentData().putLong("rendUntil",now+140);
                return true;
            case MOON_EATER:
                if (!night() || num("oathRage")<4) return false;
                set("moonHold",16000); d.remove("oathRage"); return true;
            case UNCHAINED:
                if (num("pace")<4 || x==null || !jump(x.blockPosition())) return false;
                for (var m:mobs(10,t->foe(t)&&p.hasLineOfSight(t)&&(t==x||t.hasEffect(GLOWING)))) ExileCombat.hurt(m,p.damageSources().playerAttack(p),12,"Physical");
                d.remove("pace"); RiteBridge.revert(p); return true;
            default: return false;
        }
    }
    boolean jump(BlockPos q) {
        Vec3 diff=Vec3.atBottomCenterOf(q).subtract(p.position());
        if (diff.length()>18 || !legal(q)) return false;
        p.push(diff.x*.14,Math.min(1.4,.6+diff.y*.16),diff.z*.14); p.hurtMarked=true;
        p.addEffect(new MobEffectInstance(SLOW_FALLING,50)); return true;
    }

    net.minecraft.world.item.Item fee() {
        return switch(d.getString("patron")) {
            case "EMBERS" -> Items.BLAZE_POWDER; case "SECRETS" -> Items.LAPIS_LAZULI;
            case "SOULS" -> Items.SOUL_SAND; case "DESIRE" -> Items.GOLD_INGOT;
            case "TORMENT" -> Items.GHAST_TEAR; default -> Items.AIR;
        };
    }
    boolean tribute() {
        if (d.getBoolean("witnessFee") && d.getString("witnessName").equals(d.getString("patron"))) {
            d.remove("witnessFee"); return true;
        }
        return pay(fee());
    }
    boolean secondPatron() {
        var token=p.getOffhandItem();
        String other=token.is(Items.BLAZE_POWDER)?"EMBERS":token.is(Items.LAPIS_LAZULI)?"SECRETS":
                token.is(Items.SOUL_SAND)?"SOULS":token.is(Items.GOLD_INGOT)?"DESIRE":token.is(Items.GHAST_TEAR)?"TORMENT":"";
        if (other.isEmpty() || other.equals(d.getString("patron")) || !tribute()) return false;
        token.shrink(1); d.putString("otherPatron",other); return true;
    }
    boolean pact(Oath a,Mob x,BlockPos q) {
        if (fee()==Items.AIR) return fail("Visit a Binding Chamber. Sign with two blaze powder, gold ingots, lapis, ghast tears or soul sand.");
        switch(a) {
            case READ_THE_FINE_PRINT: return say(d.getString("patron")+" • "+fee().getDescription().getString()+
                    " • debt "+num("debt")+"/3. Credit costs two debts on default. Complete a local job.");
            case WITNESS:
                if (d.getBoolean("witnessFee") || !RiteBridge.imp(p) || !pay(fee())) return false;
                d.putBoolean("witnessFee",true); d.putString("witnessName",d.getString("patron")); return true;
            case PACTBROKER: return sign(ally());
            case SURETY:
                if (pendingService() || live("notary") || live("contract") || num("debt")>=3 || !tribute()) return false;
                set("surety",24000); return sign(null);
            case ON_CREDIT:
                if (num("debt")>1 || pendingService() || live("notary") || live("contract")) return false;
                d.putString("signedPatron",d.getString("patron")); deliver(p); set("credit",12000); return true;
            case ADVOCATE:
                if (!RiteBridge.imp(p) || !live("credit") && !live("surety") || live("argued") || !tribute()) return false;
                set("argued",24000); set(live("credit")?"credit":"surety",24000); return true;
            case MIDDLEMAN:
                if (!(ally() instanceof ServerPlayer beneficiary) || !sign(beneficiary)) return false;
                deliver(beneficiary); return true;
            case GRAND_COVENANT:
                if (num("debt")>1 || pendingService() || live("notary") || live("contract") || !secondPatron()) return false;
                add("debt",2,3); d.putString("signedPatron",d.getString("patron")); set("grand",24000);
                return say("Two debts. Finish a commission before the next day passes.");
            case TURN_THE_TABLES:
                if (num("deals")<3 || !summon(EntityType.BLAZE,"Oath creditor",1200,x)) return false;
                d.remove("deals"); return true;
            case HELLSMITH:
                if (live("released") || !station("soul_forge") || find(fee()).isEmpty() || !RiteBridge.relic(p,d,true)) return false;
                pay(fee()); d.putBoolean("boundRelic",true); d.putString("relicName",d.getString("patron")); return true;
            case FURNACE_HEART:
                if (d.getBoolean("armourRelic") && !has(LIVING_ARSENAL) || !relic() || num("heatOath")==0 || x==null) return false;
                RiteBridge.fire(x,6); ExileCombat.hurt(x,p.damageSources().playerAttack(p),6+num("heatOath")*2,"Fire");
                d.remove("heatOath"); return true;
            case IRON_SKIN:
                if (!d.getBoolean("armourRelic") && !has(LIVING_ARSENAL) || !relic() || live("plate") || !tribute()) return false;
                set("plate",1200); return true;
            case RELEASE:
                if (!relic() || !summon(EntityType.BLAZE,"Bound demon",400,x)) return false;
                set("released",400); return true;
            case TEMPER:
                if (!relic() || live("tempered") || !tribute()) return false;
                set("tempered",1200); d.putString("signedPatron",d.getString("patron")); return true;
            case LIVING_ARSENAL:
                return !live("released") && d.getBoolean("boundRelic") && RiteBridge.transfer(p,d);
            case HELLGATE:
                if (!relic() || !RiteBridge.sacrifice(p,d,false) || !confirm("destroy_bound_relic")
                        || !summon(EntityType.BLAZE,"Hellgate",1200,x)) return false;
                if (!RiteBridge.sacrifice(p,d,true)) { saved("lastShade").discard(); return false; }
                saved("lastShade").getPersistentData().putBoolean("greater",true);
                d.remove("boundRelic"); set("released",1200); return true;
            default: return false;
        }
    }
    boolean dream(Oath a,Mob x,BlockPos q) {
        var well=at("well",64);
        switch(a) {
            case LUCID_THREAD:
                if (num("mem")==0) return false;
                if (x!=null) mark(x); else pin("memory",p.blockPosition());
                return say("Memories "+num("mem")+"/4 • "+RiteBridge.forecast(p,d));
            case DREAM_ANCHOR:
                if (station("spirit_well")) { pin("well",p.blockPosition()); return true; }
                if (num("mem")==0 || well==null || live("combat") || !go(well)) return false;
                break;
            case ORACLE:
                if (!RiteBridge.crystal(p)) return false;
                d.putBoolean("predictGate",!d.getBoolean("predictGate")); set("prediction",24000);
                return say((d.getBoolean("predictGate")?"Settlement • ":"Mirror • ")+RiteBridge.forecast(p,d));
            case FAR_SIGHT: return say(RiteBridge.forecast(p,d));
            case SECOND_SIGHT:
                var dangers=mobs(32,m->foe(m) && m.getTarget() instanceof Villager);
                return say(dangers.isEmpty()?"No threatened villagers nearby.":dangers.get(0).getName().getString()+
                        " • protect "+dangers.get(0).getTarget().blockPosition().toShortString());
            case FOREWARNED:
                if (!live("prediction") || num("mem")==0) return false;
                set("oathPrepared",12000); d.remove("prediction"); break;
            case REWRITE: case FORETOLD_FINALE: case THE_HUNGRY_MIRROR:
                if (live("alter") || num("mem")==0 || a==REWRITE && !live("prediction") || a==THE_HUNGRY_MIRROR && num("haunt")>0) return false;
                if (a==FORETOLD_FINALE && !world.getEntitiesOfClass(ServerPlayer.class,p.getBoundingBox().inflate(12),
                        m->m!=p && !m.isSpectator() && !m.isShiftKeyDown()).isEmpty()) return false;
                d.putString("change",a.name()); set("alter",12000); d.remove("prediction");
                say("Reserved for the next successful Mirror entry. "+RiteBridge.forecast(p,d)); break;
            case A_STITCH_IN_TIME:
                if (!(ally() instanceof ServerPlayer other) || num("mem")==0 || !clear(other.blockPosition())) return false;
                var partner=RiteBridge.open(other);
                if (partner==null) return false;
                partner.pin("rescue",other.blockPosition()); partner.set("rescue",1200); break;
            case NIGHTMARE_WEAVER:
                if (!station("spirit_well") || num("mem")==0 || num("haunt")>0 || d.getBoolean("captive")) return false;
                d.putBoolean("captive",true); break;
            default:
                if (!d.getBoolean("captive") || num("haunt")>=3) return false;
                switch(a) {
                    case BORROWED_SHAPE:
                        if (x==null || !jump(x.blockPosition())) ExileEffects.add(p, new MobEffectInstance(WEAKNESS,100));
                        break;
                    case FALSE_AWAKENING:
                        if (!summon(EntityType.ALLAY,"Dream double",240,null)) return false;
                        saved("lastShade").getPersistentData().putBoolean("decoy",true); break;
                    case LUCID_PRISON:
                        if (!lesser(x)) return false;
                        x.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN,200,8)); x.setTarget(null);
                        x.getPersistentData().putLong("dreamPrison",now+200); break;
                    case NIGHT_TERROR: case WAKING_NIGHTMARE:
                        if (x==null || !summon(EntityType.VEX,"Night terror",a==NIGHT_TERROR?300:900,x)) return false;
                        saved("lastShade").getPersistentData().putBoolean(a==NIGHT_TERROR?"backlash":"greater",true);
                        if (a==WAKING_NIGHTMARE) { d.remove("captive"); set("manifest",900); } break;
                    default: return false;
                }
                add("haunt",1,3); return true;
        }
        add("mem",-1,4); return true;
    }

    int mask(int original) {
        if (!live("alter") || original==0) return original;
        Oath change=Oath.read(d.getString("change"));
        if (change==null || !has(change)) return original;
        int bit=Integer.highestOneBit(original);
        if (change==THE_HUNGRY_MIRROR) return original^bit;
        if (change==FORETOLD_FINALE) return original|16;
        int replacement=Integer.lowestOneBit(~original & 31);
        return replacement==0 ? original : (original^bit)|replacement;
    }
    void entered(int old,int mask) {
        if (live("alter")) {
            var reserved=Oath.read(d.getString("change"));
            if (reserved==null || !has(reserved) || old==0 || reserved!=FORETOLD_FINALE && old==mask) {
                omen(false);
                return;
            }
            if (reserved==THE_HUNGRY_MIRROR && old!=mask) {
                d.putInt("eaten",old^mask); add("haunt",2,3);
            }
            if (reserved==FORETOLD_FINALE) { ExileEffects.add(p, new MobEffectInstance(ABSORPTION,600,1)); }
            d.remove("alter"); d.remove("change");
        }
        omen(false);
    }
    void omen(boolean gate) {
        if (d.getBoolean("predictGate")!=gate || !live("oathPrepared") && !live("prediction")) return;
        if (live("oathPrepared")) {
            for (var m:mobs(16,this::friend)) ExileEffects.add(m, new MobEffectInstance(ABSORPTION,600,1));
            ExileEffects.add(p, new MobEffectInstance(DAMAGE_RESISTANCE,400));
        }
        d.remove("oathPrepared"); d.remove("prediction"); prove(ORACLE);
    }

    void tick() {
        if (live("spirit")) {
            p.addEffect(new MobEffectInstance(INVISIBILITY,25));
            p.addEffect(new MobEffectInstance(MOVEMENT_SPEED,25,2));
            escape();
        } else if (d.contains("spirit")) { d.remove("spirit"); p.hurt(p.damageSources().magic(),p.getMaxHealth()*2); }
        if (live("hanging") && !world.getBlockState(p.blockPosition().above(2)).isAir() && !p.isShiftKeyDown())
            p.setDeltaMovement(0,0,0);
        if (live("swarm")) {
            if (world.getMaxLocalRawBrightness(p.blockPosition())>11) d.remove("swarm");
            else p.addEffect(new MobEffectInstance(INVISIBILITY,12));
        }
        if (live("braced") && p.isCrouching()) p.setDeltaMovement(0,p.getDeltaMovement().y,0);
        if (live("trapTime")) checkTrap();
        if (live("echo") && d.hasUUID("echoAlly") && world.getEntity(d.getUUID("echoAlly")) instanceof ServerPlayer a
                && a.distanceToSqr(p)<32*32) {
            pin("echo",a.blockPosition());
            if (num("haunt")>0) for (var m:mobs(16,this::lesser)) lure(m,a.blockPosition());
        }
        if (p.tickCount%20!=0) return;
        if (live("credit") && num("debt")>1) { d.remove("credit"); d.putInt("debt",3); say("Credit limit exceeded. The patron collects."); }
        if (!live("credit") && d.contains("credit")) { d.remove("credit"); add("debt",2,3); say("Service defaulted • two debts."); }
        if (has(GREAT_WOLF)) {
            if (RiteBridge.shifted(p) && p.isSprinting() && mobs(12,this::pack).isEmpty()
                    && !p.getMainHandItem().isDamageableItem()) add("pace",1,5);
            else d.remove("pace");
        }
        if (live("denGuard") && has(DEN_KEEPERS)) {
            var den=at("oathDen",32);
            if (den!=null) for (var m:mobs(32,t->t.blockPosition().closerThan(den,8))) {
                if (foe(m)) m.addEffect(new MobEffectInstance(GLOWING,40));
                else if (m instanceof Wolf w && w.isOwnedBy(p)) RiteBridge.restoreHealth(w,1);
            }
        }
        if (hollow()) {
            p.setAirSupply(p.getMaxAirSupply()); p.removeEffect(POISON);
            if (world.isDay() && world.canSeeSky(p.blockPosition()) && !world.isRaining() && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty())
                RiteBridge.fire(p,2);
            if (p.getFoodData().getFoodLevel()<10 && num("soul")>0) { add("soul",-1,12); p.getFoodData().eat(6,.5f); }
        }
        if (has(DEATHLORD) && capacity()==3) for (var m:troops()) {
            ExileEffects.add(m, new MobEffectInstance(DAMAGE_RESISTANCE,40));
            if (m.getPersistentData().getInt("HostKills")>=3) ExileEffects.add(m, new MobEffectInstance(DAMAGE_BOOST,40,1));
        }
        if (d.contains("promised")) {
            var v=saved("retainer");
            if (v==null || v.distanceToSqr(p)>576 || v.getLastHurtByMob()!=null) {
                d.remove("retainer"); d.remove("ration"); d.remove("promised"); add("oathVintage",-1,6); say("Household lost • one vintage forfeited.");
            } else if (!night()) {
                d.remove("promised"); d.putBoolean("served",true); add("oathVintage",1,6); prove(BLOOD_REGENT);
            }
        }
        if (has(STEWARD) && live("ration") && !night() && p.getHealth()<p.getMaxHealth()/2 && num("oathVintage")>0 && saved("retainer")!=null) {
            RiteBridge.restoreHealth(p,6); add("oathVintage",-1,6); d.remove("ration");
        }
        if (live("eclipse") && at("eclipse",14)!=null && has(ECLIPSE)) {
            p.addEffect(new MobEffectInstance(NIGHT_VISION,230));
            for (var m:mobs(12,this::lesser)) m.addEffect(new MobEffectInstance(BLINDNESS,45));
        }
        if (num("knots")>0 && d.getLong("leakDay")<=day()) {
            afflict(p); popKnot(); d.putLong("leakDay",day()+1);
        }
        if (num("poppetType")!=0 && (switch(num("poppetType")) {
            case 1 -> p.removeEffect(WITHER); case 2 -> p.removeEffect(POISON);
            case 4 -> p.removeEffect(MOVEMENT_SLOWDOWN); default -> p.removeEffect(WEAKNESS);
        })) d.remove("poppetType");
        var root=at("root",has(OLD_ORCHARD)?32:14);
        if (root!=null && d.getBoolean("rootFed") && world.getBlockState(root).getBlock() instanceof net.minecraft.world.level.block.CropBlock plant
                && plant.isMaxAge(world.getBlockState(root))) prove(GREENWARDEN);
        if (root!=null && has(GREENWARDEN) && !live("tree") && world.getBlockState(root).getBlock() instanceof net.minecraft.world.level.block.CropBlock) {
            int radius=has(OLD_ORCHARD)||live("oathSanctuary")?14:6;
            for (var m:world.getEntitiesOfClass(LivingEntity.class,new net.minecraft.world.phys.AABB(root).inflate(radius),
                    x->x==p||friend(x))) {
                if (live("shelter")) ExileEffects.add(m, new MobEffectInstance(DAMAGE_RESISTANCE,50,live("oathSanctuary")?1:0));
                if (m.getHealth()<m.getMaxHealth() && d.contains("nurseBrew")) RiteBridge.pour(d,m,false);
            }
        }
        if (has(BELLWARDEN) && num("bellCharge")>0) {
            BlockPos bell=at("bell",36);
            if (bell!=null && block(bell).equals("minecraft:bell")) {
                var v=saved("escort");
                var center=v==null?bell:v.blockPosition();
                for (var m:mobs(36,t->foe(t)&&t.blockPosition().closerThan(center,9))) {
                    m.addEffect(new MobEffectInstance(GLOWING,60));
                    if (m.getTarget() instanceof Villager resident) {
                        ExileEffects.add(resident, new MobEffectInstance(DAMAGE_RESISTANCE,120,2)); omen(true); prove(BELLWARDEN);
                        add("bellCharge",-1,6);
                        var tower=at("tower",32);
                        if (has(WATCHTOWER) && live("watchOath") && legal(tower))
                            RiteBridge.watch(p,tower,m);
                        break;
                    }
                }
            }
        }
        if ((live("prediction") || live("oathPrepared")) && d.getBoolean("predictGate") && !mobs(18,t->foe(t)&&t.getTarget() instanceof Villager).isEmpty()) omen(true);
        if (has(WITCHFINDER) || live("trailWhite")) {
            Mob quarry=saved("quarry");
            if (quarry!=null && foe(quarry)) {
                if (live("trailWhite") && live("scent")) pin("scent",quarry.blockPosition());
                if (has(WITCHFINDER) && quarry.isAggressive()) quarry.addEffect(new MobEffectInstance(GLOWING,35));
            }
        }
    }
    void checkTrap() {
        var q=at("trap",32);
        if (q==null || !legal(q)) return;
        var kind=d.getString("trapKind");
        world.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,q.getX()+.5,q.getY()+1.2,q.getZ()+.5,3,.3,.2,.3,.05);
        if (kind.equals("escape")) {
            var allies=world.getEntitiesOfClass(LivingEntity.class,new net.minecraft.world.phys.AABB(q).inflate(1.5),m->m==p||friend(m));
            if (allies.isEmpty()) return;
            for (var m:mobs(20,t->lesser(t)&&allies.contains(t.getTarget()))) { m.setTarget(null); m.getNavigation().stop(); }
            allies.forEach(m->m.removeEffect(GLOWING));
            d.remove("trapTime"); return;
        }
        for (var m:mobs(34,t->foe(t)&&q.closerToCenterThan(t.position(),2.3))) {
            switch(kind) {
                case "brew" -> RiteBridge.pour(d,m,true);
                case "fire" -> { RiteBridge.fire(m,6); ExileCombat.hurt(m,p.damageSources().playerAttack(p),7,"Fire"); }
                case "snare" -> {
                    if (m!=saved("snareTarget") || !lesser(m)) continue;
                    m.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN,400,8)); m.setTarget(null); prove(WITCHFINDER);
                }
                case "silver" -> { m.setDeltaMovement(0,0,0); m.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN,80,6)); }
                case "house" -> {
                    int old=num("curseType");
                    d.putInt("curseType",num("thresholdCurse"));
                    for (var x:mobs(35,t->foe(t)&&q.closerToCenterThan(t.position(),6))) afflict(x);
                    d.putInt("curseType",old);
                }
                default -> { }
            }
            d.remove("trapTime"); break;
        }
    }
    boolean escape() {
        if (!clear(p.blockPosition()) || !mobs(7,this::foe).isEmpty()) return false;
        d.remove("spirit"); RiteBridge.restoreHealth(p,4); return true;
    }
    void raised(Mob m) {
        var post=at("post",24);
        if (!live("post") || post==null || !RiteBridge.owned(p,m)) return;
        int n=num("postCount");
        if (n>=capacity()) return;
        if (has(LICH)) { d.putUUID("conduit",m.getUUID()); set("conduitLive",600); }
        if (!has(DEATHLORD)) d.remove("post");
        else if (n==0) set("post",80);
        var to=post.offset((n+1)/2*(n%2==0?1:-1),0,0);
        if (legal(to)) RiteBridge.order(m,to);
        add("postCount",1,8);
    }
    void killed(LivingEntity victim, Mob helper) {
        if (!(victim instanceof net.minecraft.world.entity.monster.Enemy) || victim.getPersistentData().hasUUID("oathMaster")
                || victim.level()!=world || p.isAlliedTo(victim) || victim.isAlliedTo(p) || victim.distanceToSqr(p)>32*32
                || RiteBridge.protectedKill(p,victim) || helper!=null && !RiteBridge.owned(p,helper)) return;
        if (active(ChronicleRules.Path.NECROMANCER) && rank(ChronicleRules.Path.NECROMANCER)>=2 && !live("collectSoul")) {
            add("soul",1,12); set("collectSoul",80);
        }
        if (helper!=null && RiteBridge.owned(p,helper)) {
            if (has(UNHOLY_COMMUNION)) RiteBridge.restoreHealth(p,2);
            if (has(RAISE_THE_FALLEN) && !live("graveRaise") && summon(EntityType.ZOMBIE,"Risen",300,null)) set("graveRaise",120);
            if (helper.getHealth()<helper.getMaxHealth()) prove(DEATHLORD);
        }
        if (d.hasUUID("quarry") && victim.getUUID().equals(d.getUUID("quarry"))) {
            d.putString("archived",victim.getType().toString());
            if (mobs(12,this::pack).isEmpty()) prove(GREAT_WOLF);
            if (night()) prove(NOSFERATU);
            d.remove("quarry"); d.remove("trailWhite"); d.remove("tells");
        }
        if (RiteBridge.shifted(p) && d.contains("oathDenPos")) {
            add("oathRage",1,8);
            var pack=mobs(24,this::pack);
            for (var w:pack) { var t=w.getPersistentData(); t.putInt("packHunts",Math.min(16,1+t.getInt("packHunts"))); if (t.getInt("packHunts")>=3) RiteBridge.restoreHealth(w,2); }
            if (!pack.isEmpty() && at("oathDen",32)!=null) prove(PACK_ALPHA);
        }
        if (has(HELLSMITH) && (live("released") || live("tempered") || relic())) prove(HELLSMITH);
        if (num("haunt")>0 && !victim.getPersistentData().getBoolean("oathNightmare")) d.putBoolean("dreamBattle",true);
        if (victim.getPersistentData().getBoolean("oathNightmare") && d.hasUUID("returningNightmare")
                && d.getUUID("returningNightmare").equals(victim.getUUID())) {
            if (d.getBoolean("dreamBattle")) prove(NIGHTMARE_WEAVER);
            d.remove("haunt"); d.remove("eaten"); d.remove("dreamBattle"); d.remove("returningNightmare");
        }
    }
    void fed() {
        if (live("mistOath")) return;
        set("fedOath",600); pin("feed",p.blockPosition()); reveal();
    }
    void reveal() {
        if (live("glamour")) { d.remove("glamour"); p.removeEffect(INVISIBILITY); }
    }
    void woke() {
        add("mem",1,4);
        if (num("haunt")>0) RiteBridge.nightmare(p,d);
    }

    float wound(net.minecraft.world.damagesource.DamageSource source,float hit) {
        if (hit<=0 || source.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)
                || source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) return hit;
        if (source.is(net.minecraft.world.damagesource.DamageTypes.WITHER)) {
            if (live("wickCatch")) { d.remove("wickCatch"); d.putBoolean("wick",true); return 0; }
            if (has(LICH)) {
                if (!live("witherRecovery")) { RiteBridge.restoreHealth(p,hollow()?2:1); set("witherRecovery",40); }
                return 0;
            }
            if (active(ChronicleRules.Path.NECROMANCER) && rank(ChronicleRules.Path.NECROMANCER)>=2) hit*=.5f;
        }
        if (source.getEntity() instanceof LivingEntity attacker && attacker!=p) {
            if (hollow()) hit+=RiteBridge.smite(attacker);
            set("combat",200);
            if (live("wolfHide")) { d.remove("wolfHide"); p.removeEffect(INVISIBILITY); }
            if (live("contract") && !d.getBoolean("relicTrigger")) {
                if (!d.hasUUID("recipient")) deliver(p);
                else if (world.getEntity(d.getUUID("recipient")) instanceof LivingEntity beneficiary &&
                        beneficiary.isAlive() && p.distanceToSqr(beneficiary)<256) deliver(beneficiary);
            }
            if (live("plate") && relic() && has(IRON_SKIN)) { d.remove("plate"); return 0; }
            Mob sworn=saved("sworn");
            if (has(BONE_AEGIS) && sworn!=null && member(sworn) && sworn.distanceToSqr(p)<=100) {
                float share=Math.min(hit*.4f,Math.max(0,sworn.getHealth()-1));
                if (share>0 && sworn.hurt(p.damageSources().magic(),share)) hit-=share;
            }
        }
        if (live("spirit")) return 0;
        if (hit<p.getHealth()) return hit;
        if (live("rescue") && go(at("rescue",48))) { d.remove("rescue"); return Math.max(0,p.getHealth()-1); }
        if (live("vein") && d.hasUUID("sponsorVein") && world.getEntity(d.getUUID("sponsorVein")) instanceof ServerPlayer donor
                && donor.isAlive() && donor.distanceToSqr(p)<256 && donor.getHealth()>6) {
            donor.setHealth(donor.getHealth()-6); d.remove("vein"); return Math.max(0,p.getHealth()-1);
        }
        if (!has(LICH) || num("soul")<3 || live("safeguard")) return hit;
        boolean saved=false;
        Mob conduit=saved("conduit");
        if (has(ARCHLICH) && conduit!=null && member(conduit) && live("conduitLive") && go(conduit.blockPosition())) {
            d.remove("conduitLive"); saved=true; ExileEffects.add(conduit, new MobEffectInstance(DAMAGE_RESISTANCE,140,3));
            p.addEffect(new MobEffectInstance(INVISIBILITY,140));
        } else if (has(ANCHORED_SOUL)) {
            BlockPos anchor=at("anchor",96),forge=at("forge",100);
            if (forge!=null && block(forge).equals("witchery:soul_forge") && clear(anchor) && !p.isPassenger()
                    && RiteBridge.power(p,forge)) saved=go(anchor);
        } else if (has(WANDERING_SOUL) && pay(Items.ECHO_SHARD)) { set("spirit",160); saved=true; }
        if (!saved) return hit;
        add("soul",-3,12); set("safeguard",2400);
        p.setHealth(Math.min(p.getMaxHealth(),6)); return 0;
    }
    void strike(LivingEntity victim) {
        reveal(); set("combat",200);
        if (live("hanging")) { d.remove("hanging"); victim.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN,100,4)); }
        if (live("contract") && d.getBoolean("relicTrigger") && relic()) deliver(p);
    }
}
