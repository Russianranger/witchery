package art.arcane.witchery.chronicle;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.block.AltarBlock;
import art.arcane.witchery.block.MirrorBlock;
import art.arcane.witchery.block.entity.AltarBlockEntity;
import art.arcane.witchery.entity.Reflection;
import art.arcane.witchery.entity.SpectralUndead;
import art.arcane.witchery.infusion.InfernalInfusion;
import art.arcane.witchery.integration.ExileCharacter;
import art.arcane.witchery.item.BarkBeltItem;
import art.arcane.witchery.item.SpectralStoneItem;
import art.arcane.witchery.registry.*;
import art.arcane.witchery.ritual.ItemRiteRecipe;
import art.arcane.witchery.world.MirrorTravel;
import art.arcane.witchery.world.WitcheryDimensions;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(Witchery.MODID)
@PrefixGameTestTemplate(false)
public final class ExpeditionTests {
    private static final String ROOM = "qa_coven_arena";

    private static ServerPlayer player(ServerLevel level, BlockPos pos) {
        var owner = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "Expedition"));
        owner.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND) {
            @Override public boolean isConnected() { return true; }
            @Override public void send(Packet<?> packet) {}
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        }, owner);
        owner.setPos(Vec3.atBottomCenterOf(pos));
        PerkTests.reachEndgame(owner);
        return owner;
    }

    @GameTest(template = ROOM)
    public static void pallbearerPreservesBothParties(GameTestHelper t) {
        var b=PerkTests.reader(t);
        var p=b.player;
        PerkTests.specialize(b,ChronicleRules.Path.NECROMANCER,0,6);
        var held=new ItemStack(WitcheryItems.SOUL_RELIQUARY.get());
        p.getInventory().setItem(5,held);
        var reserve=t.spawnWithNoFreeWill(EntityType.SKELETON,new BlockPos(6,2,4));
        var guard=t.spawnWithNoFreeWill(EntityType.ZOMBIE,new BlockPos(6,2,6));
        var post=guard.blockPosition();
        guard.setHealth(5);
        guard.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_AXE));
        InfernalInfusion.bind(guard,p);
        InfernalInfusion.bind(reserve,p);
        t.assertTrue(SoulReliquary.seal(p,held,reserve,b.character),"Seal reserve");
        var identifier=held.copy();
        for (var side:net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var q=post.relative(side);
            t.getLevel().setBlockAndUpdate(q.below(),Blocks.STONE.defaultBlockState());
            t.getLevel().setBlockAndUpdate(q,Blocks.STONE.defaultBlockState());
        }
        t.assertTrue(!RiteBridge.swap(p,guard) && guard.isAlive() && ItemStack.isSameItemSameTags(held,identifier),"No loss on blocked exchange");
        var spot=post.east();
        t.getLevel().removeBlock(spot,false);
        t.getLevel().removeBlock(spot.above(),false);
        // Use the same absolute position as the landing check, including in rotated rooms.
        var bystander=EntityType.PIG.create(t.getLevel());
        bystander.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot));
        bystander.setNoAi(true);
        t.assertTrue(t.getLevel().addFreshEntity(bystander) && bystander.blockPosition().equals(spot),"Occupied landing tile");
        t.assertTrue(!RiteBridge.swap(p,guard) && guard.isAlive() && ItemStack.isSameItemSameTags(held,identifier),
                "A bystander on the only clear tile prevents exchange");
        bystander.discard();
        t.assertTrue(RiteBridge.swap(p,guard) && guard.isRemoved() && held.hasFoil(),"Wounded guard sealed");
        var level=t.getLevel();
        t.assertTrue(level.getEntity(reserve.getUUID()) instanceof net.minecraft.world.entity.Mob,"Reserve restored once");
        t.assertTrue(!SoulReliquary.release(p,identifier,post,b.character),"Stale key rejected");
        var clear=post.west(2);
        level.setBlockAndUpdate(clear.below(),Blocks.STONE.defaultBlockState());
        for (int y=0;y<3;y++) level.removeBlock(clear.above(y),false);
        t.assertTrue(level.getEntity(guard.getUUID())==null,"Field guard left the world");
        t.assertTrue(SoulReliquary.release(p,held,clear,b.character),"Redeploy original on a clear tile");
        t.assertTrue(level.getEntity(guard.getUUID()) instanceof net.minecraft.world.entity.Mob restored && restored.getHealth()==5
                && restored.getMainHandItem().is(Items.IRON_AXE),"Wounds and equipment retained");
        t.succeed();
    }

    @GameTest(template = ROOM)
    public static void vaultPreservesOneBoundUndead(GameTestHelper test) {
        var level = test.getLevel();
        var owner = player(level, test.absolutePos(new BlockPos(4, 2, 5)));
        var stranger = player(level, owner.blockPosition());
        var book = Chronicle.get(owner, true);
        var rite = (ItemRiteRecipe) level.getRecipeManager().byKey(ResourceLocation.parse(
                "witchery:rite_of_the_soul_reliquary")).orElseThrow();
        ItemStack item = rite.getResultItem(level.registryAccess()).copy();
        test.assertTrue(rite.power() == 2000 && item.is(WitcheryItems.SOUL_RELIQUARY.get()), "A working rite");
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 2, 5));
        var id = mob.getUUID();
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        mob.setHealth(9);
        mob.setCustomName(Component.literal("Keeper of Keys"));
        InfernalInfusion.bind(mob, owner);
        SoulReliquary.capture(owner, item, mob);
        test.assertTrue(!mob.isRemoved(), "Only a necromancer can seal");
        book.data.putString("path", "NECROMANCER");
        test.assertTrue(!SoulReliquary.seal(stranger, item, mob, book.character), "Reject wrong owner");
        SoulReliquary.capture(owner, item, mob);
        test.assertTrue(mob.isRemoved() && item.hasFoil(), "Captured by its keeper");
        var duplicate = item.copy();
        var pos = test.absolutePos(new BlockPos(7, 2, 6));
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        test.assertTrue(!SoulReliquary.release(owner, item, pos, book.character) && item.hasFoil(), "Obstruction keeps claim");
        level.removeBlock(pos, false);
        test.assertTrue(!SoulReliquary.release(owner, item, pos, new ExileCharacter("other", 80, true))
                && !SoulReliquary.release(stranger, item, pos, book.character), "No slot or player theft");
        var saved = SoulReliquary.Vault.get(owner).save(new CompoundTag());
        test.assertTrue(SoulReliquary.Vault.load(saved).save(new CompoundTag()).equals(saved), "Vault persists");
        book.data.putString("path", "HEDGE");
        test.assertTrue(SoulReliquary.release(owner, item, pos, book.character), "Release after changing studies");
        Mob restored = (Mob) level.getEntity(id);
        test.assertTrue(restored != null && restored.getHealth() == 9 && restored.getMainHandItem().is(Items.IRON_SWORD)
                && restored.getName().getString().equals("Keeper of Keys") && InfernalInfusion.owns(restored, owner)
                && restored.hasEffect(WitcheryEffects.ENSLAVED.get()) && !item.hasFoil(), "Identity, state and binding");
        restored.discard();
        test.assertTrue(!SoulReliquary.release(owner, duplicate, pos, book.character), "Spent claim cannot respawn it");
        test.succeed();
    }

    @GameTest(template = ROOM)
    public static void sealedCoilStillExpires(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(6, 2, 5));
        var owner = player(level, pos.west());
        var character = ExileCharacter.current(owner);
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 2, 5));
        mob.addEffect(new MobEffectInstance(WitcheryEffects.MORTAL_COIL.get(), 2));
        InfernalInfusion.bind(mob, owner);
        var item = new ItemStack(WitcheryItems.SOUL_RELIQUARY.get());
        test.assertTrue(mob.hasEffect(WitcheryEffects.MORTAL_COIL.get()), "Test mob has a finite coil");
        test.assertTrue(SoulReliquary.seal(owner, item, mob, character), "Seal short-lived undead");
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        long stored = level.getGameTime();
        test.runAfterDelay(5, () -> {
            test.assertTrue(level.getGameTime() - stored >= 2, "Coil needs two real server ticks");
            test.assertTrue(SoulReliquary.release(owner, item, pos, character), "Release on unoccupied ground");
            test.assertTrue(!item.hasFoil(), "Expired claim clears");
            test.assertTrue(level.getEntity(mob.getUUID()) == null, "No lifetime extension");
            test.succeed();
        });
    }

    static AltarBlockEntity altar(ServerLevel level, BlockPos corner) {
        var block = WitcheryBlocks.getRequired("altar").get();
        var core = corner.offset(2, 0, 1);
        for (var part : BlockPos.betweenClosed(corner, core)) {
            level.setBlockAndUpdate(part, block.defaultBlockState().setValue(AltarBlock.FORMED, true));
            var tag = new CompoundTag();
            tag.putInt("CoreX", core.getX());
            tag.putInt("CoreY", core.getY());
            tag.putInt("CoreZ", core.getZ());
            if (part.equals(core)) {
                tag.putFloat("Power", 5000);
                tag.putFloat("MaxPower", 5000);
                tag.putInt("PowerScale", 1);
                tag.putInt("RechargeScale", 1);
            }
            level.getBlockEntity(part).load(tag);
        }
        return (AltarBlockEntity) level.getBlockEntity(core);
    }

    @GameTest(template = ROOM)
    public static void graftRequiresMaterialsAndStillness(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(5, 2, 5));
        var player = player(level, pos);
        var power = altar(level, pos.offset(-2, 0, -3));
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var belt = new ItemStack(WitcheryItems.getRequired("barkbelt").get());
        player.setItemSlot(EquipmentSlot.LEGS, belt);
        var grafts = new ItemStack(WitcheryItems.BARK_GRAFT.get(), 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, grafts);
        grafts.use(level, player, InteractionHand.MAIN_HAND);
        grafts.use(level, player, InteractionHand.MAIN_HAND);
        test.assertTrue(BarkBeltItem.grade(belt) == 1 && grafts.getCount() == 3 && power.power() == 4500, "No shard, no charge");
        player.getInventory().add(new ItemStack(WitcheryItems.PRISM_SHARD.get(), 4));
        for (int i = 0; i < 3; i++) grafts.use(level, player, InteractionHand.MAIN_HAND);
        test.assertTrue(BarkBeltItem.grade(belt) == 3 && grafts.getCount() == 1 && power.power() == 900
                && player.getInventory().countItem(WitcheryItems.PRISM_SHARD.get()) == 0, "Exact graft costs and cap");
        player.setOnGround(true);
        for (int i = 0; i < 70; i++) {
            player.tickCount++;
            player.setPos(player.position().add(0.01, 0, 0));
            BarkBeltItem.recharge(player);
        }
        test.assertTrue(BarkBeltItem.visibleCharges(player) == 0, "Walking resets the timer");
        for (int i = 0; i < 240; i++) {
            player.tickCount++;
            BarkBeltItem.recharge(player);
        }
        test.assertTrue(BarkBeltItem.visibleCharges(player) == 5, "Grade three regrows to five even on stone");
        test.succeed();
    }

    @GameTest(template = ROOM, batch = "witchery_gravewatch")
    public static void watchChargesTargetsAndSurvivesMining(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(4, 2, 5));
        var owner = player(level, pos.north());
        var power = altar(level, pos.offset(-2, 0, -3));
        var state = WitcheryBlocks.GRAVEWATCH.get().defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var watch = (Gravewatch) level.getBlockEntity(pos);
        watch.assign(owner);
        test.assertTrue(!watch.bell(owner,null),"A founding spirit and power are required");
        var stone = new ItemStack(WitcheryItems.getRequired("spectralstone").get(), 2);
        SpectralStoneItem.applyLegacyContents(stone, 3 << 4 | SpectralUndead.Kind.SPECTRE.legacyId());
        watch.inspect(player(level, pos.west()), stone);
        test.assertTrue(stone.getCount() == 2 && watch.installment(100) == 0, "Not the keeper");
        watch.inspect(owner, stone);
        test.assertTrue(stone.getCount() == 1 && SpectralStoneItem.creatureCount(stone) == 3
                && SpectralStoneItem.creatureCount(owner.getInventory().getItem(0)) == 2 && !watch.feed(owner, stone),
                "Split stacks and take exactly one spirit, no advance feeding");
        level.setBlockAndUpdate(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        watch.pulse(level, owner, 60);
        test.assertTrue(power.power() == 5000, "Redstone stops charging");
        level.removeBlock(pos.above(), false);
        watch.pulse(level, owner, 60);
        watch.load(watch.saveWithFullMetadata());
        for (int i = 1; i <= 4; i++) watch.pulse(level, owner, 60L * (i + 1));
        test.assertTrue(power.power() == 4500 && watch.tier() == 1, "First tier survives partial reload");
        var foe = test.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(8, 2, 5));
        var ally = test.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 2, 6));
        InfernalInfusion.bind(ally, owner);
        level.setBlockAndUpdate(pos.east(2).above(), Blocks.STONE.defaultBlockState());
        test.assertTrue(!watch.target(level, owner, ally) && !watch.target(level, owner, foe), "Spare allies and respect walls");
        level.removeBlock(pos.east(2).above(), false);
        test.assertTrue(watch.target(level, owner, foe), "Hostile becomes visible when the wall is removed");
        test.assertTrue(watch.bell(owner,null) && !watch.bell(player(level,pos.west()),foe) && !watch.bell(owner,ally)
                && power.power()==4500, "Only the keeper can call a strike on a hostile");
        level.setBlockAndUpdate(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        test.assertTrue(!watch.bell(owner,foe) && power.power()==4500, "Redstone also silences the bell");
        level.removeBlock(pos.above(),false);
        float hp = foe.getHealth();
        watch.pulse(level, owner, 360);
        test.assertTrue(power.power() == 4494, "One funded shot at the visible hostile");
        // Newly spawned RPG mobs have protection. PackInteropTests waits for it and verifies a real hit.
        if (!ExileCharacter.current(owner).inPack()) test.assertTrue(foe.getHealth() < hp, "Vanilla ward damage");
        var raider=test.spawnWithNoFreeWill(EntityType.ZOMBIE,new BlockPos(8,2,6));
        test.assertTrue(watch.bell(owner,raider) && power.power()==4488,"Bell spends one shot of altar power");
        for (int next = 2; next <= 5; next++) {
            test.assertTrue(Gravewatch.cost(next) == Gravewatch.cost(next - 1) * 4, "Fourfold cost");
            SpectralStoneItem.applyLegacyContents(stone, 17);
            test.assertTrue(watch.feed(owner, stone) && SpectralStoneItem.creatureCount(stone) == 0, "Use the final spirit");
            int spent = 0;
            while (spent < Gravewatch.cost(next)) {
                int amount = watch.installment(9999);
                test.assertTrue(amount > 0 && amount <= 100, "Bounded payment");
                watch.invest(amount);
                spent += amount;
            }
            test.assertTrue(watch.tier() == next && spent == Gravewatch.cost(next), "Exact cost");
        }
        var drops = Block.getDrops(state, level, pos, watch);
        var data = drops.get(0).getTagElement("BlockEntityTag");
        test.assertTrue(data != null && data.getInt("Tier") == 5 && !data.contains("Keeper")
                && state.getAnalogOutputSignal(level, pos) == 15, "Portable tier, no previous ownership");
        test.succeed();
    }

    @GameTest(template = ROOM, batch = "witchery_thread")
    public static void dreamTasksOnlyPayOnceAfterWake(GameTestHelper test) {
        var dream = test.getLevel().getServer().getLevel(WitcheryDimensions.DREAM);
        var owner = player(dream, new BlockPos(0, 76, 0));
        var session = new CompoundTag();
        session.putBoolean("WITCSpiritWalking", true);
        owner.getPersistentData().put(Player.PERSISTED_NBT_TAG, session);
        DreamBounties.begin(owner);
        var thread = WitcheryItems.LUCID_THREAD.get();
        owner.setPos(100, 76, 0);
        owner.setOnGround(true);
        DreamBounties.explore(owner);
        DreamBounties.earn(owner, DreamBounties.Task.COTTON);
        DreamBounties.earn(owner, DreamBounties.Task.COTTON);
        DreamBounties.earn(owner, DreamBounties.Task.WHISPER);
        art.arcane.witchery.world.DreamTravel.markNightmareKilled(owner);
        test.assertTrue(owner.getInventory().countItem(thread) == 0, "No physical items in the dream");
        session.putBoolean("WITCSpiritWalking", false);
        owner.setServerLevel(test.getLevel().getServer().overworld());
        DreamBounties.wake(owner);
        DreamBounties.wake(owner);
        test.assertTrue(owner.getInventory().countItem(thread) == 5, "One payout for four tasks including the Nightmare");
        test.succeed();
    }

    @GameTest(template = ROOM, batch = "witchery_trial", timeoutTicks = 300)
    public static void mirrorTrialsNeedClearedRoomAndRespectBudget(GameTestHelper test) {
        var level = test.getLevel().getServer().getLevel(WitcheryDimensions.MIRROR);
        var room = new BlockPos(36, 72, 40);
        var chunk = new net.minecraft.world.level.ChunkPos(room);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        test.startSequence().thenWaitUntil(() -> test.assertTrue(level.areEntitiesLoaded(chunk.toLong())
                && level.isPositionEntityTicking(room), "Mirror room must track entities"))
                .thenExecute(() -> {
                    try {
                        checkRoom(test, level, room);
                    } finally {
                        if (forced) level.setChunkForced(chunk.x, chunk.z, false);
                    }
                }).thenSucceed();
    }

    private static void checkRoom(GameTestHelper test, ServerLevel level, BlockPos room) {
        var owner = player(level, room.offset(2, -2, 0));
        var book = Chronicle.get(owner, true);
        var frame = (MirrorBlock) WitcheryBlocks.getRequired("mirrorblock2").get();
        var world = (net.minecraft.world.level.storage.PrimaryLevelData) level.getServer().getWorldData();
        var spawning = level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
        boolean wasSpawning = spawning.get();
        var difficulty = level.getDifficulty();
        var bounds = Reflection.roomBounds(room);
        try {
            world.setDifficulty(Difficulty.NORMAL);
            spawning.set(true, level.getServer());
            test.assertTrue(frame.placePair(level, room, Direction.EAST), "Working exit");
            var entry = new CompoundTag();
            entry.putInt("posX", room.getX());
            entry.putInt("posY", room.getY());
            entry.putInt("posZ", room.getZ());
            owner.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).put("MirrorWorldEntryPoint", entry);
            var chart = new ItemStack(WitcheryItems.VEIL_CHART.get());
            owner.setItemInHand(InteractionHand.MAIN_HAND, chart);
            chart.use(level, owner, InteractionHand.MAIN_HAND);
            test.assertTrue(!chart.isEmpty() && MirrorTravel.clearedRoom(owner) == null, "Cannot bypass Reflection");
            MirrorTravel.reflectionSlain(level, room);
            test.assertTrue(room.equals(MirrorTravel.clearedRoom(owner)), "Entrance matches cleared room");
            test.assertTrue(MirrorChart.enabled(owner) && book.character.level() >= 80, "Eligible challenger");
            for (int tier = 1; tier <= 3; tier++) {
                int first = MirrorChart.roll(tier, level.random, 0);
                int second = MirrorChart.roll(tier, level.random, first);
                test.assertTrue(Integer.bitCount(first) == tier && Integer.bitCount(second) == tier && first != second,
                        "Distinct previewed affixes and reroll");
            }
            chart.onCraftedBy(level, owner, 1);
            int mask = ((MirrorChart) chart.getItem()).affixes(chart);
            chart.use(level, owner, InteractionHand.MAIN_HAND);
            var bosses = level.getEntitiesOfClass(NightAdversary.class, bounds);
            test.assertTrue(chart.isEmpty(), "Successful spawn spends chart");
            test.assertTrue(bosses.size() == 1, "Exactly one loaded champion in room");
            var boss = bosses.get(0);
            var save = boss.saveWithoutId(new CompoundTag());
            test.assertTrue(save.getInt("Affixes") == mask && boss.getMaxHealth() >= 360
                    && boss.belongsTo(book) && !MirrorChart.deploy(book, room, 1, 1), "Strong boss, locked room");
            boss.load(save);
            test.assertTrue(boss.belongsTo(book) && boss.boss() && boss.faction() == Faction.VEIL, "Resumable trial");
            boss.dropCustomDeathLoot(owner.damageSources().playerAttack(owner), 0, true);
            var drops = level.getEntitiesOfClass(ItemEntity.class, bounds);
            test.assertTrue(drops.stream().anyMatch(d -> d.getItem().is(WitcheryItems.PRISM_SHARD.get())
                    && d.getItem().getCount() == 8) && drops.stream().anyMatch(d -> d.getItem().is(WitcheryItems.GLASS_HEART.get())),
                    "Tier three payout");
            owner.setPos(owner.position().add(20, 0, 0));
            test.assertTrue(!boss.belongsTo(book), "Leaving ends eligibility");
        } finally {
            level.getEntitiesOfClass(NightAdversary.class, bounds).forEach(Entity::discard);
            level.getEntitiesOfClass(ItemEntity.class, bounds).forEach(Entity::discard);
            level.removeBlock(room, false);
            world.setDifficulty(difficulty);
            spawning.set(wasSpawning, level.getServer());
        }
    }
}
