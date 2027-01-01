package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.entity.Hobgoblin;
import art.arcane.witchery.familiar.FamiliarBinding;
import art.arcane.witchery.integration.ExileEffects;
import art.arcane.witchery.registry.WitcheryItems;
import art.arcane.witchery.registry.WitcheryEffects;
import art.arcane.witchery.vampirism.VampireVillages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingConversionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;

import static art.arcane.witchery.chronicle.Adventures.Court;
import static art.arcane.witchery.chronicle.ChronicleRules.Deed;
import static art.arcane.witchery.chronicle.EstateStation.Kind.*;
import static art.arcane.witchery.item.WitcheryIngredient.*;
import static net.minecraft.world.effect.MobEffects.*;

/** A personal, voluntary job. No terrain replacement, artificial spawns, tickets or remote inventories. */
@Mod.EventBusSubscriber(modid = Witchery.MODID)
public final class LocalAffairs {
    private LocalAffairs() {}
    static final TagKey<Block> BEDS = TagKey.create(Registries.BLOCK, ResourceLocation.parse("witchery:field_beds"));
    static final TagKey<Block> POSTS = TagKey.create(Registries.BLOCK, ResourceLocation.parse("witchery:road_posts"));
    static final TagKey<EntityType<?>> HUNTS = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse("witchery:quarry"));
    static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM, ResourceLocation.parse("witchery:provisions"));

    enum Job {
        VILLAGE("Watch the village", Court.HUNTERS, "Protect the settlement. A successful cure finishes the watch."),
        FIELD("Tend the blighted field", Court.COVENS, "Gather herbs or bring seeds to protect the remaining beds."),
        CLAN("Resupply the camp", Court.CLANS, "Deliver dressed stone or send a foreman’s job from home."),
        ROAD("Keep the road open", Court.PACKS, "Carry supplies to the post or clear nearby hostiles."),
        STORM("Weather the storm", Court.SPIRITS, "Shelter a spirit with circle magic or bring provisions."),
        WILD("Wilderness patrol", Court.HUNTERS, "Guard this clearing or supply a traveling party.");
        final String name, task;
        final Court sponsor;
        Job(String name, Court sponsor, String task) { this.name = name; this.sponsor = sponsor; this.task = task; }
    }
    record Site(Job job, BlockPos pos) {}

    static Site survey(ServerPlayer p) {
        var world = p.serverLevel();
        var origin = p.blockPosition();
        var workers = world.getEntitiesOfClass(Hobgoblin.class, p.getBoundingBox().inflate(10), Entity::isAlive);
        if (!workers.isEmpty()) return new Site(Job.CLAN, workers.get(0).blockPosition());
        BlockPos field = null;
        for (var at : BlockPos.betweenClosed(origin.offset(-4,-2,-4), origin.offset(4,2,4))) {
            if (!world.hasChunkAt(at)) continue;
            var state = world.getBlockState(at);
            if (state.is(POSTS)) return new Site(Job.ROAD, at.immutable());
            if (field == null && (state.is(BEDS) || state.getBlock() instanceof CropBlock)) field = at.immutable();
        }
        if (field != null) return new Site(Job.FIELD, field);
        var residents = world.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(28), Entity::isAlive);
        if (!residents.isEmpty() && VampireVillages.territory(world, origin).isPresent())
            return new Site(Job.VILLAGE, residents.get(0).blockPosition());
        return new Site(world.isRainingAt(origin) ? Job.STORM : Job.WILD, origin);
    }

    static boolean active(Chronicle b) {
        return b.data.contains("errandDay") && b.day() == b.data.getLong("errandDay")
                && !b.player.isCreative() && b.player.level().dimension() == Level.OVERWORLD;
    }
    static BlockPos center(Chronicle b) { return BlockPos.of(b.data.getLong("errandAt")); }
    static boolean onsite(Chronicle b) {
        return active(b) && center(b).closerToCenterThan(b.player.position(), 32)
                && b.player.serverLevel().hasChunkAt(center(b));
    }
    static Job job(Chronicle b) {
        for (var job : Job.values()) if (job.name().equals(b.data.getString("errand"))) return job;
        return Job.WILD;
    }
    static void accept(Chronicle b, Site site) {
        var d = b.data;
        d.putLong("errandDay", b.day()); d.putLong("errandAt", site.pos.asLong()); d.putString("errand", site.job.name());
        d.putInt("aid", 0); d.remove("helper"); d.remove("method"); d.remove("offering"); d.remove("emergency");
        d.remove("roadRun"); d.remove("roadPaid"); d.remove("sample"); d.remove("batch"); d.remove("clanBox"); d.remove("tested");
        d.putString("sponsor", site.job.sponsor.name());
        b.notifyPlayer(site.job.name + " • return to " + site.pos.toShortString() + " before dawn");
    }
    static void help(Chronicle b, int points) {
        if (!active(b)) return;
        int total = FieldRules.assist(b.data.getInt("aid"), points);
        b.data.putInt("aid", total);
        b.notifyPlayer(job(b).name + " • assistance " + total + "/3" + (total == 3 ? " • collect on site in Local affairs" : ""));
    }
    static void deed(Chronicle b, Deed deed) {
        if (!active(b)) return;
        if (deed == Deed.HERB && !b.data.contains("sample")) b.data.putBoolean("sample", true);
        if (!onsite(b)) return;
        if (deed == Deed.RITE) help(b, 2);
        if (deed == Deed.HERB && job(b) == Job.FIELD) help(b, 1);
    }
    static void slain(Chronicle b, LivingEntity victim) {
        if (!onsite(b) || !center(b).closerToCenterThan(victim.position(), 32)
                || !victim.getType().is(HUNTS) || victim instanceof TamableAnimal || victim instanceof NightAdversary) return;
        help(b, 1);
    }
    @SubscribeEvent
    public static void cure(LivingConversionEvent.Post event) {
        if (!art.arcane.witchery.integration.ResidentCompat.zombieResident(event.getEntity().getType()) || !(event.getOutcome() instanceof Villager v)
                || !(v.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        for (var p : level.players()) {
            if (p.distanceToSqr(v) > 32 * 32) continue;
            var b = Chronicle.get(p, false);
            if (b != null && onsite(b) && job(b) == Job.VILLAGE && b.data.hasUUID("patient")
                    && b.data.getUUID("patient").equals(event.getEntity().getUUID())
                    && center(b).closerToCenterThan(v.position(), 32)) {
                b.data.remove("patient");
                help(b, 3);
            }
        }
    }

    static void page(Ledger l) {
        var p = l.p; var b = l.b; var d = b.data;
        l.note("Local affairs • " + b.character.key(), "One assignment per Overworld day. Walk near a crop, hobgoblin, village or bell before accepting. Rain and wilderness have their own work.");
        if (b.character.inPack()) {
            int level = b.character.level();
            String tip = level >= 80 ? "Try a patron service, then spend a route clue at a cleared Mirror room."
                    : level >= 65 ? "Clear a Dungeon Realm map to prepare the third door for level 80."
                    : level >= 50 ? "Bring a dream memory back to yesterday’s commission site."
                    : level >= 40 ? "Repay a signed patron through local service."
                    : level >= 30 ? "Use a bound troop or send a trusted familiar to help."
                    : "Supply the site, then harvest a field or hunt a local threat.";
            l.note("Exile • level " + level, tip);
        }
        if (p.isCreative() || p.level().dimension() != Level.OVERWORLD) {
            l.note("Return to the Overworld", "Use survival mode on your chosen character."); return;
        }
        if (d.contains("lastCommission")) {
            var last = BlockPos.of(d.getLong("lastCommission"));
            l.note("Last commission • " + d.getString("lastCommissionType"), last.toShortString() + " • Overworld");
            if (d.contains("commissionUntil") && d.getLong("commissionUntil") == b.day() && d.getInt("memories") > 0)
                l.row("Recall a spirit trail", "Return within 16 blocks tomorrow. Trade one memory for a Mirror route clue.",
                        "trail" + last.asLong(), !d.getBoolean("routeClue") && last.closerToCenterThan(p.position(), 16), () -> {
                            d.putInt("memories", d.getInt("memories") - 1);
                            d.putBoolean("routeClue", true);
                            d.remove("commissionUntil");
                        });
        }
        if (d.contains("errandWon") && d.getLong("errandWon") >= b.day()) {
            l.note("Settled • " + d.getInt("orders") + " orders", "Return tomorrow. Try a different location or court.");
            return;
        }
        if (!active(b)) {
            Site site = survey(p);
            l.row(site.job.name + " • accept", site.job.task + " • " + site.pos.toShortString(),
                    "open" + b.day() + site.job + site.pos.asLong(), true, () -> accept(b, site));
            if (site.job != Job.WILD)
                l.row("Choose a portable patrol", "Guard this clearing without a structure or settlement.",
                        "wild" + b.day() + p.blockPosition().asLong(), true, () -> accept(b, new Site(Job.WILD, p.blockPosition())));
            return;
        }
        var site = center(b); boolean near = onsite(b); int done = d.getInt("aid");
        var job = job(b);
        String context = b.day() + job.name() + site.asLong() + "_" + done;
        l.note(job.name + " • " + done + "/3 • " + site.toShortString(),
                "Work and turn in within 32 blocks. Each local quarry kill earns 1, a successful rite earns 2. " + job.task);
        if (done < 3) l.note("Courier • travel 64 blocks away and return", "Bring a food parcel back on foot or carry plain provisions in the broom pannier. Otter, Summit or Swallow rigs earn a third point.");
        if (done < 3 && !d.getBoolean("roadPaid")) {
            boolean away = site.distSqr(p.blockPosition()) >= 4096;
            if (!d.contains("roadRun")) {
                var parcel = provision(p);
                l.row("Collect travelling provisions", "At least 64 blocks away • seal 1 " + parcel.getDescription().getString(),
                        "dispatch" + context + parcel.getDescriptionId(), away, () -> {
                            if (l.pay(parcel, 1)) d.putLong("roadRun", b.day());
                        });
            } else {
                var broom = p.getVehicle() instanceof art.arcane.witchery.entity.WitchBroom mount && mount.pilotedBy(p) ? mount : null;
                boolean loaded = broom != null && broom.cargo().is(FOOD);
                int credit = loaded && broom.courierRig() ? 3 : 2;
                l.row("Deliver • " + credit + " assistance", "Parcel consumed at pickup. The extra pannier cargo stays aboard.",
                        "handin" + context + credit, near, () -> { d.putBoolean("roadPaid", true); help(b, credit); });
            }
        }
        var sponsor = sponsor(b);
        l.row("Settle with " + sponsor.title, "Return to the site • 5 standing, 2 trade goods and a choice of services at higher standing",
                "settle" + sponsor + context, near && done == 3, () -> settle(l, sponsor));
        if (done >= 3) return;
        for (var court : Court.values()) {
            if (court != sponsor && Adventures.rep(b, court) >= 50 && done == 0)
                l.row("Commission • " + court.title, "Redirect this job before making progress", "sponsor" + court + context, true,
                        () -> d.putString("sponsor", court.name()));
        }
        if (!near) l.note("Off site", "Bring your finished supply batch back to the coordinates above.");
        if (!d.getBoolean("offering")) {
            Item material = switch (job) {
                case VILLAGE -> Items.IRON_INGOT;
                case FIELD -> Items.WHEAT_SEEDS;
                case CLAN -> Items.STONE_BRICKS;
                case ROAD, STORM, WILD -> provision(p);
            };
            int cost = job == Job.FIELD || job == Job.CLAN ? 6 : 2;
            l.row("Supply • " + cost + " " + material.getDescription().getString(), "Two assistance. Use plain supplies from your main inventory.",
                    "supply" + context + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(material), near, () -> {
                        if (!l.pay(material, cost)) return;
                        d.putBoolean("offering", true); help(b, 2);
                    });
        }
        path(l, near, context);
        companion(l, near, context);
        supplies(l, near, context);
        if (d.getBoolean("legend3")) l.row("Crown • call the coven", "Protect the settlement and finish the order. Shares the Crown’s ten-minute recovery.",
                "relief" + context, near && Homestead.rank(b) == 6 && b.remaining("crownWait") == 0, () -> {
                    d.putLong("crownWait", b.clock() + 12000); ward(b); help(b, 3);
                });
    }

    static Item provision(ServerPlayer p) {
        for (var item : p.getInventory().items) if (item.is(FOOD) && !item.hasTag()) return item.getItem();
        return Items.BREAD;
    }

    static Court sponsor(Chronicle b) {
        for (var c : Court.values()) if (c.name().equals(b.data.getString("sponsor"))) return c;
        return job(b).sponsor;
    }
    static void settle(Ledger l, Court sponsor) {
        var b = l.b; var d = b.data;
        if (!onsite(b) || d.getInt("aid") != 3 || sponsor != sponsor(b)) return;
        d.remove("errandDay"); d.putLong("errandWon", b.day());
        d.putInt("orders", Math.min(1000000, d.getInt("orders") + 1));
        Adventures.earn(b, sponsor, 5);
        String patron = d.getString("patron");
        boolean service = switch (patron) {
            case "EMBERS" -> d.getBoolean("emergency");
            case "SECRETS" -> "ORACLE".equals(d.getString("method")) || "TRACKER".equals(d.getString("method"));
            case "SOULS" -> job(b) == Job.VILLAGE;
            case "DESIRE" -> d.getBoolean("roadPaid");
            case "TORMENT" -> job(b) == Job.STORM;
            default -> false;
        };
        boolean redirected = new OathPlay(b.player,d).service(service);
        if (!redirected) {
            l.give(sponsor.reward, 2);
            if (Adventures.rep(b, sponsor) >= 75) l.give(WitcheryItems.LUCID_THREAD.get(), 1);
        }
        if (job(b) == Job.VILLAGE) ward(b);
        // A paid commission leaves a genuine return destination. Never search for new structures.
        d.putLong("lastCommission", center(b).asLong());
        d.putString("lastCommissionType", job(b).name);
        d.putLong("commissionUntil", b.day() + 1);
        l.mark("localOrder");
    }
    static void ward(Chronicle b) {
        var p = b.player;
        for (var v : p.serverLevel().getEntitiesOfClass(Villager.class, new AABB(center(b)).inflate(18), Entity::isAlive)) {
            ExileEffects.add(v, new MobEffectInstance(DAMAGE_RESISTANCE, 1200, 0));
            ExileEffects.add(v, new MobEffectInstance(REGENERATION, 200, 0));
        }
        PathPerks.give(p, DAMAGE_RESISTANCE, 30);
    }
    static void reveal(Chronicle b) {
        var p = b.player;
        var foes = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24),
                m -> PathPerks.hostile(p, m) && p.hasLineOfSight(m));
        for (int i = 0; i < Math.min(6, foes.size()); i++) foes.get(i).addEffect(new MobEffectInstance(GLOWING, 240, 0));
    }

    static void path(Ledger l, boolean near, String context) {
        var b = l.b; var d = b.data; var p = l.p;
        if (d.contains("method") || !b.available(b.active())) return;
        var branch = Specializations.training(b, b.active()).branch();
        if (branch == null) { l.note("Path solution", "Choose a branch at rank 3, or complete this job with any other approach."); return; }
        String need = switch (branch) {
            case HERBALIST -> "1 mandrake • collect a sample";
            case BRIAR -> "1 vine • shelter residents";
            case TRACKER -> "1 arrow • expose visible threats";
            case SENTINEL -> "1 iron • protect residents";
            case BAT -> "night • scout in darkness";
            case FEAST -> "100 stored blood • distract pursuers";
            case ALPHA -> "shift with an owned wolf • rally wolves";
            case STALKER -> "shift at night • scout unseen";
            case MARROW -> "bound troop nearby • guard the road";
            case WRAITH -> "bound troop nearby • mark enemies";
            case FORGE -> "1 blaze powder • fireproof the patrol";
            case CINDER -> "active pact • incur 1 debt to guard residents";
            case MIST -> "1 memory • safe passage";
            case ORACLE -> "1 memory • expose threats and reveal a Mirror clue";
        };
        l.row(branch.title + " • path solution", need + " • two assistance once per order", "path" + branch + context, near, () -> {
            Item cost = switch (branch) {
                case HERBALIST -> MANDRAKE_ROOT.item();
                case BRIAR -> Items.VINE;
                case TRACKER -> Items.ARROW;
                case SENTINEL -> Items.IRON_INGOT;
                case FORGE -> Items.BLAZE_POWDER;
                default -> null;
            };
            if (cost != null && !l.pay(cost, 1)) return;
            boolean night = p.level().isNight();
            var troops = Retinue.squad(b);
            var wolves = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Wolf.class,
                    p.getBoundingBox().inflate(16), w -> w.isOwnedBy(p) && w.isAlive());
            if (!switch (branch) {
                case BAT -> night;
                case FEAST -> d.getInt("coffinReserve") >= 100;
                case ALPHA, STALKER -> art.arcane.witchery.lycanthropy.Lycanthropy.isShifted(p)
                        && (branch == Specializations.Branch.ALPHA ? !wolves.isEmpty() : night);
                case MARROW, WRAITH -> !troops.isEmpty();
                case CINDER -> !d.getString("patron").isEmpty() && d.getInt("debt") < OathBook.debtLimit(d);
                case MIST, ORACLE -> d.getInt("memories") > 0;
                default -> true;
            }) { l.result = need; return; }
            d.putString("method", branch.name());
            switch (branch) {
                case HERBALIST -> d.putBoolean("sample", true);
                case BRIAR, SENTINEL -> ward(b);
                case TRACKER, WRAITH -> reveal(b);
                case BAT -> PathPerks.give(p, NIGHT_VISION, 90);
                case FEAST -> { d.putInt("coffinReserve", d.getInt("coffinReserve") - 100); PathPerks.give(p, INVISIBILITY, 15); }
                case ALPHA -> wolves.forEach(w -> OracleBrew.restore(w, 6));
                case STALKER -> PathPerks.give(p, INVISIBILITY, 20);
                case MARROW -> troops.forEach(m -> ExileEffects.add(m, new MobEffectInstance(DAMAGE_RESISTANCE, 900, 0)));
                case FORGE -> PathPerks.give(p, FIRE_RESISTANCE, 60);
                case CINDER -> { d.putInt("debt", d.getInt("debt") + 1); ward(b); }
                case MIST -> { d.putInt("memories", d.getInt("memories") - 1); PathPerks.give(p, SLOW_FALLING, 60); }
                case ORACLE -> { d.putInt("memories", d.getInt("memories") - 1); d.putBoolean("routeClue", true); reveal(b); }
            }
            help(b, 2);
        });
    }

    static void companion(Ledger l, boolean near, String context) {
        var b = l.b; var p = l.p; var species = b.species();
        if (b.data.contains("helper") || species.isEmpty()) return;
        String task = switch (species) {
            case "CAT" -> "Watch the gate • expose visible threats";
            case "TOAD" -> "Diagnose the beds • gather a sample";
            case "OWL" -> "Survey the approach • slow falling";
            case "RAVEN" -> "Find your nearest loaded bound troop";
            case "WOLF" -> "Protect the village • shelter residents";
            case "SNAKE" -> "Check for venom • remove poison";
            default -> "Deliver terms • reduce one patron debt";
        };
        l.row("Send " + species + " • " + task, "1 assistance • native species, four trust and familiar nearby. Uses the gift cooldown.",
                "aid" + species + context, near && b.trust(species) >= 4 && FamiliarBinding.nearby(p) != null && b.remaining("petAfter") == 0, () -> {
                    switch (species) {
                        case "CAT" -> reveal(b);
                        case "TOAD" -> b.data.putBoolean("sample", true);
                        case "OWL" -> PathPerks.give(p, SLOW_FALLING, 45);
                        case "RAVEN" -> p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48),
                                m -> art.arcane.witchery.infusion.InfernalInfusion.owns(m, p)
                                        && m.hasEffect(WitcheryEffects.ENSLAVED.get())).stream()
                                .min(Comparator.comparingDouble(p::distanceToSqr)).ifPresent(m -> l.result = m.blockPosition().toShortString());
                        case "WOLF" -> ward(b);
                        case "SNAKE" -> p.removeEffect(POISON);
                        case "IMP" -> Lineages.repay(b);
                    }
                    b.data.putLong("petAfter", b.clock() + 1200);
                    b.data.putString("helper", species);
                    help(b, 1);
                });
    }

    static void supplies(Ledger l, boolean near, String context) {
        var b = l.b; var d = b.data;
        boolean ready = d.getBoolean("batch");
        l.note("Coven order • " + (ready ? "ready" : d.getBoolean("tested") ? "awaiting Alchemist" :
                d.getBoolean("sample") ? "awaiting Herbalist" : "gather a sample"), "Harvest a mature witch crop. Work Herbalist then Alchemist shifts at a Greenhouse. Commission a clan crate through Forestry or Masonry.");
        l.row("Deliver the coven remedy", "Finished batch + a clan crate + 1 Whiff of Magic and 1 string • three assistance.",
                "batch" + context, near && ready && d.getBoolean("clanBox") && l.count(Items.STRING) > 0, () -> {
                    if (!l.pay(WHIFF_OF_MAGIC.item(), 1)) return;
                    l.pay(Items.STRING, 1);
                    d.remove("batch"); d.remove("clanBox"); ward(b); help(b, 3);
                });
        if (b.remaining("serviceAfter") == 0)
            l.row("Burn a spirit offering", "One Spectral Dust near a placed brazier or fetish on site • 1 assistance", "spirit" + context,
                    near && !d.getBoolean("emergency") && hasFetish(l.p), () -> {
                        if (!l.pay(SPECTRAL_DUST.item(), 1)) return;
                        d.putBoolean("emergency", true);
                        d.putLong("serviceAfter", b.clock() + 1200);
                        reveal(b); help(b, 1);
                    });
    }
    static boolean hasFetish(ServerPlayer p) {
        for (var at : BlockPos.betweenClosed(p.blockPosition().offset(-3,-2,-3), p.blockPosition().offset(3,2,3))) {
            if (!p.level().hasChunkAt(at)) continue;
            var block = p.level().getBlockState(at).getBlock();
            if (block instanceof art.arcane.witchery.block.FetishBlock || block instanceof art.arcane.witchery.block.BrazierBlock)
                return p.level().mayInteract(p, at);
        }
        return false;
    }
    static void shift(Chronicle b, Homestead.Duty duty) {
        if (!active(b)) return;
        if (duty == Homestead.Duty.HERBALIST && b.data.getBoolean("sample")) b.data.putBoolean("tested", true);
        if (duty == Homestead.Duty.ALCHEMIST && b.data.getBoolean("tested")) b.data.putBoolean("batch", true);
    }
}
