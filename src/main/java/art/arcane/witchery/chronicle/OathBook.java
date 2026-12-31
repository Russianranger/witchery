package art.arcane.witchery.chronicle;

import art.arcane.witchery.chronicle.ChronicleRules.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import static art.arcane.witchery.chronicle.Oath.*;

/** One short-lived view. Progress lives in the same character as the ordinary study.
 * A physical oath survives a change of profession. Changing bodies requires a reversal.
 */
class OathBook {
    final ServerPlayer p;
    final ServerLevel world;
    final CompoundTag d;
    final Path study;
    final long now;
    final String dim;
    String message = "";

    OathBook(ServerPlayer player, CompoundTag book) {
        p = player;
        d = book;
        study = RiteBridge.study(d);
        world = p.serverLevel();
        now = world.getGameTime();
        dim = world.dimension().location().toString();
    }

    interface Row { void add(String label, String hint, String key, boolean enabled, Runnable run); }

    int rank(Path path) { return path.rank(RiteBridge.xp(d, path)); }
    static String key(Path path, int tier) { return "vow." + path + "." + tier; }
    Oath chosen(Path path, int tier) {
        Oath a = Oath.read(d.getString(key(path, tier)));
        return a != null && a.path == path && a.rank == tier && (tier == 3 || a.parent == chosen(path, 3)) ? a : null;
    }
    static boolean body(Oath a) { return a != null && a.rank == 3 && (a == LICH || a.path == Path.VAMPIRE || a.path == Path.WOLF); }
    static boolean physical(CompoundTag d, Path path) { return path.name().equals(d.getString("vowBody")); }
    boolean active(Path path) {
        var a = chosen(path,3);
        return (body(a) ? physical(d,path) : path == study) && RiteBridge.eligible(p,d,path);
    }
    boolean has(Oath a) {
        return chosen(a.path,a.rank) == a && rank(a.path) >= a.rank && active(a.path);
    }
    boolean hollow() { return has(LICH) && d.getString("vessel").equals("Hollow"); }
    /** Repair the two colliding keys and the body selection left by Chronicle 11.
     *  Old sanctuary upgrades are ints. A long is exclusively a timed garden ward.
     *  Never turn a tick counter into a free permanent upgrade. */
    static void migrate(CompoundTag data) {
        if (data.getBoolean("separateOathState")) return;
        if (data.contains("sanctuary",net.minecraft.nbt.Tag.TAG_LONG)) {
            data.putLong("oathSanctuary",data.getLong("sanctuary"));
            data.remove("sanctuary");
        }
        if (data.contains("denPos")) {
            data.putLong("oathDenPos",data.getLong("denPos"));
            data.putString("oathDenDim",data.getString("denDim"));
            data.remove("denPos");
            if (!data.contains("den")) data.remove("denDim");
        }
        Path fallback=null;
        for (var path : new Path[]{Path.NECROMANCER,Path.VAMPIRE,Path.WOLF}) {
            var choice=Oath.read(data.getString(key(path,3)));
            if (body(choice) && choice.path==path && (fallback==null || physical(data,path))) fallback=path;
        }
        if (fallback!=null) data.putString("vowBody",fallback.name());
        else data.remove("vowBody");
        data.putBoolean("separateOathState",true);
    }

    // On Credit uses two of the three debt slots until service or default.
    static int debtLimit(CompoundTag data) { return data.contains("credit") ? 1 : 3; }
    static boolean canChangePatron(CompoundTag data,long now) {
        return data.getInt("debt")==0 && !data.contains("credit") && data.getLong("grand")<=now
                && data.getLong("contract")<=now && data.getLong("surety")<=now
                && data.getLong("tempered")<=now && data.getLong("released")<=now
                && !data.getBoolean("boundRelic");
    }

    static String proof(Oath branch) {
        return switch (branch) {
            case DEATHLORD -> "Win a kill with an injured servant or exchange a wounded guard.";
            case LICH -> "Spend a soul to shelter a servant during combat.";
            case GREENWARDEN -> "Feed your planted root, then raise a crop to maturity or graft growth back.";
            case HAG -> "Use Malefice or distil a knot.";
            case WITCHFINDER -> "Capture a quarry or bottle its magic.";
            case BELLWARDEN -> "Protect an attacked villager at the bell or exorcise one.";
            case BLOOD_REGENT -> "Protect your pledged resident until dawn.";
            case NOSFERATU -> "Finish a marked quarry at night.";
            case PACK_ALPHA -> "Win a hunt with a healthy wolf near the den.";
            case GREAT_WOLF -> "Finish a marked quarry without nearby wolves.";
            case PACTBROKER -> "Finish a signed service with no debt.";
            case HELLSMITH -> "Win a fight with your pact bound, tempered or released.";
            case ORACLE -> "Read a danger and see it occur before the prediction fades.";
            case NIGHTMARE_WEAVER -> "Win a waking fight under a nightmare’s influence. Slay it after waking.";
            default -> "";
        };
    }
    boolean capable(Oath a, String form) {
        if (a.rank < 3 || rank(a.path) < a.rank || a.path != study || !RiteBridge.eligible(p,d,a.path)
                || chosen(study,a.rank) != null) return false;
        if (a.rank == 3) {
            if (body(a) && !d.getString("vowBody").isEmpty()) return false;
            if (a.path != Path.NECROMANCER) return form.isEmpty();
            if (!station("soul_forge")) return false;
            return a == LICH ? RiteBridge.mortal(p) && (form.equals("Hollow") || form.equals("Fleshbound"))
                    && !find(Items.ECHO_SHARD).isEmpty() : form.equals("Legion") || form.equals("Death Knights");
        }
        if (a.rank==6 && !d.getBoolean("proof."+a.parent)) return false;
        return form.isEmpty() && chosen(study,3) == a.parent && chosen(study,a.rank-1) != null;
    }
    void teach(Path path) { teachParts(path,0); }
    void teachTips(Path path) { teachParts(path,-1); }
    private void teachParts(Path path, int kind) {
        for (var part:Oath.values()) if (part.path==path && part.rank==kind)
            p.getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    "witchery",part.name().toLowerCase(java.util.Locale.ROOT))).ifPresent(r -> p.awardRecipes(java.util.List.of(r)));
    }
    boolean choose(Oath a, String form) {
        if (!capable(a,form)) return false;
        if (a == LICH && !pay(Items.ECHO_SHARD)) return false;
        d.putString(key(study,a.rank), a.name());
        if (body(a)) d.putString("vowBody", study.name());
        if (a.rank==3) {
            teachTips(study);
            record(study,"oath");
        } else if (a.rank==6) record(study,"master");
        if (!form.isEmpty()) d.putString("vessel",form);
        return say("Sworn to " + a.label + " " + form);
    }

    boolean reverse(Oath a) {
        if (a == null || chosen(a.path,a.rank) != a || live("combat") || live("spirit")
                || live("manifest") || live("released") || live("credit") || live("tree")) return false;
        if (a.rank==3 && (live("contract") || live("grand") || live("surety") || live("alter"))) return false;
        if (a == LICH && (!station("soul_forge") || !pay(Items.GOLDEN_APPLE))) return false;
        if (a != LICH && !pay(Items.AMETHYST_SHARD)) return false;
        if (a.rank==3) {
            if (a==GREENWARDEN) {
                d.remove("rootPos"); d.remove("rootDim"); d.remove("rootFed");
                d.remove("oathSanctuary"); d.remove("shelter");
            }
            if (a==HELLSMITH) { d.remove("boundRelic"); d.remove("pactId"); }
            if (a==BLOOD_REGENT) {
                d.remove("promised"); d.remove("retainer"); d.remove("served"); d.remove("ration");
            }
            if (a==HAG) { d.remove("knots"); d.remove("poppetType"); }
            if (a==NIGHTMARE_WEAVER) d.remove("captive");
            if (a==ORACLE) { d.remove("prediction"); d.remove("oathPrepared"); }
            if (a==DEATHLORD) d.remove("sworn");
            if (a==LICH) { d.remove("conduit"); d.remove("conduitLive"); }
            if (a.path==Path.WOLF) { d.remove("oathDenPos"); d.remove("oathDenDim"); d.remove("pace"); }
        }
        if (a==STEWARD) d.remove("ration");
        if ((a==WITCHFINDER || a==SILVER_SNARE) && d.getString("trapKind").equals("snare")) {
            d.remove("trapTime"); d.remove("snareTarget");
        }
        for (int t=a.rank;t<=6;t++) d.remove(key(a.path,t));
        if (body(a) && physical(d,a.path)) d.remove("vowBody");
        if (a.rank == 3 && a.path == Path.NECROMANCER) {
            d.remove("vessel");
            d.remove("soul");
            d.remove("shells");
            d.remove("anchorPos");
        }
        return say("Oath released. Training retained.");
    }
    private static final java.util.List<String> TASKS = java.util.List.of("core","oath","tip","trial","master");
    static String goal(Path path, String task) { return "mastery_" + path.name() + "_" + task; }
    static int completed(CompoundTag data, Path path) {
        int count = 0;
        for (String task : TASKS) if (data.getBoolean("goal_" + goal(path,task))) count++;
        return count;
    }
    void record(Path path, String task) {
        String key = goal(path,task);
        if (!d.getBoolean("goal_" + key)) RiteBridge.milestone(p,d,path,key);
    }
    void syncMastery() {
        if (d.getBoolean("masterySynced")) return;
        for (var path : Path.values()) {
            if (rank(path) >= 2) teach(path);
            if (chosen(path,3) != null) {
                record(path,"oath");
                teachTips(path);
            }
            if (chosen(path,6) != null) record(path,"master");
        }
        for (var a : Oath.values()) if (a.rank == 3 && d.getBoolean("proof."+a)) record(a.path,"trial");
        d.putBoolean("masterySynced",true);
    }

    void page(Row r) {
        syncMastery();
        r.add(study.title + " • rank " + rank(study) + " • " + d.getString("vessel"),
                "Body " + d.getString("vowBody") + " • Souls " + num("soul") + "/12 • Sap " + num("sap") +
                " • Knots " + num("knots") + " • Rage " + num("oathRage") + " • Vintage " + num("oathVintage") +
                " • Memory " + num("mem") + " • Debt " + d.getInt("debt") + "/3. Choose one per tier. Study selects your profession.", "", false, null);
        if (d.contains("credit") || live("grand") || live("surety") || live("notary")) {
            String job=d.contains("credit")?"credit":live("grand")?"grand":live("surety")?"surety":"notary";
            long left=Math.max(0,(d.getLong(job)-now+19)/20);
            r.add("Service • "+job+" • "+left+"s", "Complete a local order. "+(job.equals("credit")
                    ?"Two debt slots reserved until settlement.":job.equals("notary")
                    ?"Your reward pays one debt.":"Your agreed terms apply first."),"",false,null);
        }
        for (var path : Path.values()) {
            if (path != study && !physical(d,path)) continue;
            var root = chosen(path,3);
            String missing = TASKS.stream().filter(k -> !d.getBoolean("goal_"+goal(path,k)))
                    .collect(java.util.stream.Collectors.joining(", "));
            r.add(path.title+" • "+completed(d,path)+"/5", (missing.isEmpty() ? "Complete. " : "Remaining • "+missing+". ")
                    + RiteBridge.masteryHint(), "", false, null);
            if (root!=null) r.add((d.getBoolean("proof."+root)?"✓ ":"")+root.label+" • rank six trial",proof(root),"",false,null);
            for (Oath a : Oath.values()) {
                if (a.path != path || a.rank < 1 || a.parent != null && a.parent != root) continue;
                String label = a.rank + "  " + a.label;
                Oath saved = chosen(path,a.rank);
                if (saved != null && saved != a) continue;
                if (a.rank < 3 || saved == a) {
                    r.add(label, a.hint, "use_"+a.name(), rank(path)>=a.rank && active(path), () -> perform(a));
                } else if (path == study) {
                    String[] forms = a == LICH ? new String[]{"Fleshbound","Hollow"} :
                            a == DEATHLORD ? new String[]{"Legion","Death Knights"} : new String[]{""};
                    for (String f : forms) r.add("Choose " + label + " " + f, a.hint +
                            (a == LICH ? " Soul Forge, echo shard and mortal body required." : ""),
                            "choose_"+a.name()+f.replace(" ",""),capable(a,f), () -> choose(a,f));
                }
            }
            if (root == null) continue;
            for (int i=6;i>=3;i--) {
                var a = chosen(path,i);
                if (a != null) r.add("Release " + a.label, "Forgets this and higher tiers. Outside combat, costs " +
                                (a == LICH ? "a golden apple at a Soul Forge." : "one amethyst shard."),
                        "release_"+a.name(),!live("combat"),() -> {
                            if (!confirm(a.name())) return;
                            if (!reverse(a)) say("Check the offering, active summons and combat timer.");
                        });
            }
        }
    }
    void perform(Oath a) { }
    boolean confirm(String what) {
        if (live("accept") && what.equals(d.getString("confirm"))) {
            d.remove("accept"); return true;
        }
        d.putString("confirm",what); set("accept",160);
        say("Repeat within eight seconds to confirm "+what.replace('_',' ')+".");
        return false;
    }
    boolean say(String text) { message=text; p.sendSystemMessage(Component.literal("✦ "+text)); return true; }
    boolean fail(String text) { say(text); return false; }
    boolean live(String k) { return d.getLong(k) > now; }
    void set(String k,int ticks) { d.putLong(k,now+ticks); }
    int num(String k) { return Math.max(0,d.getInt(k)); }
    void add(String k,int amount,int cap) { d.putInt(k,Math.max(0,Math.min(cap,num(k)+amount))); }
    ItemStack find(Item item) {
        for (var s : p.getInventory().items) if (s.is(item)) return s;
        return p.getOffhandItem().is(item) ? p.getOffhandItem() : ItemStack.EMPTY;
    }
    boolean pay(Item item) {
        var s=find(item);
        if (s.isEmpty()) return false;
        s.shrink(1);
        return true;
    }
    boolean legal(BlockPos pos) {
        return pos != null && world.hasChunkAt(pos) && world.getWorldBorder().isWithinBounds(pos)
                && !world.isOutsideBuildHeight(pos) && world.mayInteract(p,pos);
    }
    String block(BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(world.getBlockState(pos).getBlock()).toString();
    }
    BlockPos nearby(String id) {
        String key = id.contains(":") ? id : "witchery:"+id;
        for (var q : BlockPos.withinManhattan(p.blockPosition(),4,3,4))
            if (world.hasChunkAt(q) && key.equals(block(q)) && legal(q)) return q.immutable();
        return null;
    }
    boolean station(String id) { return nearby(id) != null; }
    BlockPos aim() {
        var h=p.pick(12,1,false);
        return h instanceof BlockHitResult hit && h.getType()==HitResult.Type.BLOCK && legal(hit.getBlockPos()) ? hit.getBlockPos() : null;
    }
    void pin(String key,BlockPos pos) {
        d.putLong(key+"Pos",pos.asLong());
        d.putString(key+"Dim",dim);
    }
    BlockPos at(String key,int reach) {
        if (!d.contains(key+"Pos") || !dim.equals(d.getString(key+"Dim"))) return null;
        BlockPos pos=BlockPos.of(d.getLong(key+"Pos"));
        return pos.closerThan(p.blockPosition(),reach) && world.hasChunkAt(pos) ? pos : null;
    }
    boolean friend(LivingEntity x) {
        if (x instanceof ServerPlayer ally) return ally != p && ally.isAlive() && !ally.isSpectator()
                && ally.isShiftKeyDown() && (p.getTeam()==null && ally.getTeam()==null || ally.isAlliedTo(p));
        return x instanceof Villager || x instanceof TamableAnimal pet && pet.isOwnedBy(p);
    }
    boolean foe(Mob x) {
        return x instanceof Enemy && x.isAlive() && !x.isInvulnerable() && !(x instanceof TamableAnimal)
                && !x.getPersistentData().hasUUID("oathMaster") && !p.isAlliedTo(x) && !x.isAlliedTo(p) && p.canAttack(x) && RiteBridge.enemy(p,x);
    }
    List<Mob> mobs(int range, Predicate<Mob> test) {
        var list = world.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(range),m ->
                m.isAlive() && p.distanceToSqr(m) <= range*range && test.test(m));
        list.sort(Comparator.comparingDouble(x -> p.distanceToSqr(x)));
        return list;
    }
    Mob target(Predicate<Mob> test) {
        Mob best=null;
        double dot=0.93;
        for (var x:mobs(16,test)) {
            double v=x.getEyePosition().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle());
            if (v > dot && p.hasLineOfSight(x)) { best=x; dot=v; }
        }
        return best;
    }
    LivingEntity ally() {
        for (var x:world.getEntitiesOfClass(ServerPlayer.class,p.getBoundingBox().inflate(6),this::friend))
            if (p.hasLineOfSight(x)) return x;
        return target(this::friend);
    }
    Mob saved(String k) {
        return d.hasUUID(k) && world.getEntity(d.getUUID(k)) instanceof Mob x && x.isAlive() && x.distanceToSqr(p)<64*64 ? x:null;
    }
    boolean clear(BlockPos pos) {
        return legal(pos) && legal(pos.above()) && world.getBlockState(pos.below()).isFaceSturdy(world,pos.below(),net.minecraft.core.Direction.UP)
                && world.getBlockState(pos).isAir() && world.getBlockState(pos.above()).isAir()
                && world.noCollision(p,p.getBoundingBox().move(Vec3.atBottomCenterOf(pos).subtract(p.position())));
    }
    boolean go(BlockPos pos) {
        if (!clear(pos) || p.isPassenger()) return false;
        p.teleportTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        p.fallDistance=0;
        return true;
    }
}
