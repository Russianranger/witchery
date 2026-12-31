package art.arcane.witchery.chronicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

import static net.minecraft.world.effect.MobEffects.*;

@Mod("witchery")
public final class NativeWitchery {
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "witchery");
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "witchery");
    static final RegistryObject<Item> BOOK = ITEMS.register("field_grimoire", Guide::new);
    static final RegistryObject<Item> ICE = ITEMS.register("rimeglass", Dose::new);
    static final RegistryObject<Item> THREAD = item("lucid_thread"), SHARD = item("prism_shard"),
            GRAFT = item("bark_graft"), HEART = item("glass_heart");
    static final RegistryObject<Block> HEARTH = station("covenant_hearth"), WELL = station("spirit_well"),
            FORGE = station("soul_forge"), MIRROR = station("mirror_nexus"), WATCH = station("gravewatch");
    static final RegistryObject<Item> RELIQUARY = ITEMS.register("soul_reliquary", NativeHost::new);
    static final RegistryObject<Block> BINDING = station("binding_chamber");
    static final String ROOT = "WitcheryField121";

    private static RegistryObject<Item> item(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties()));
    }
    static RegistryObject<Block> station(String name) {
        var block = BLOCKS.register(name, () -> new Block(BlockBehaviour.Properties.of()
                .strength(2.5f, 4).lightLevel(s -> 6).noOcclusion()));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    public NativeWitchery(FMLJavaModLoadingContext context) {
        NativeWorkshop.load();
        var bus = context.getModEventBus();
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(() -> MinecraftForge.EVENT_BUS.register(RELIQUARY.get())));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new NativeJournal());
        MinecraftForge.EVENT_BUS.register(OathHooks.class);
    }

    @SubscribeEvent
    public void clone(PlayerEvent.Clone event) {
        var tag = event.getOriginal().getPersistentData();
        if (tag.contains(ROOT)) event.getEntity().getPersistentData().put(ROOT, tag.getCompound(ROOT).copy());
    }
    static void tell(ServerPlayer p, String text) { p.sendSystemMessage(Component.literal("✦ " + text)); }
    static void give(ServerPlayer p, Item item) {
        var stack = new ItemStack(item);
        if (!p.addItem(stack)) p.drop(stack, false);
    }
    static void buff(LivingEntity e, Holder<MobEffect> effect, int ticks) {
        e.addEffect(new MobEffectInstance(effect, ticks));
    }
    static boolean canWork(ServerPlayer p) { return !p.isSpectator() && !p.isCreative() && p.isAlive(); }

    static final class Guide extends Item {
        Guide() { super(new Properties().stacksTo(1)); }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer p) {
                if (!canWork(p)) tell(p, "Use the Field Grimoire in survival.");
                else NativeJournal.open(p, p.isShiftKeyDown());
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        @Override public InteractionResult useOn(UseOnContext hit) {
            BlockPos pos = hit.getClickedPos();
            var state = hit.getLevel().getBlockState(pos);
            if (!state.is(HEARTH.get()) && !state.is(WELL.get()) && !state.is(FORGE.get())
                    && !state.is(BINDING.get()) && !state.is(MIRROR.get()) && !state.is(WATCH.get())) return InteractionResult.PASS;
            if (hit.getPlayer() instanceof ServerPlayer p && canWork(p) && p.level().mayInteract(p, pos))
                NativeJournal.station(p, pos, state.getBlock(), hit.getHand());
            return InteractionResult.sidedSuccess(hit.getLevel().isClientSide);
        }
        @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!(target instanceof TamableAnimal animal) || !animal.isOwnedBy(player)) return InteractionResult.PASS;
            if (player instanceof ServerPlayer p && canWork(p)) NativeJournal.bind(p, animal);
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }
    }

    static final class Dose extends Item {
        Dose() { super(new Properties().stacksTo(16)); }
        @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!(target instanceof ZombieVillager) && !(target instanceof Skeleton)) return InteractionResult.PASS;
            if (player instanceof ServerPlayer p && canWork(p) && target.isAlive()) {
                var journal = NativeJournal.book(p);
                long now = p.level().getGameTime();
                var state = target.getPersistentData();
                if (state.getLong("WitcheryFrost") > now) {
                    tell(p, "This target is still recovering.");
                    return InteractionResult.FAIL;
                }
                if (target.getType() == EntityType.ZOMBIE_VILLAGER) {
                    boolean use = p.isShiftKeyDown() && journal.getLong("still") > now;
                    int ticks = FieldRules.shelter(use);
                    buff(target, FIRE_RESISTANCE, ticks);
                    if (!target.hasEffect(FIRE_RESISTANCE)) return InteractionResult.FAIL;
                    if (use) journal.remove("still");
                    target.clearFire();
                    state.putLong("WitcheryFrost", now + ticks);
                    tell(p, "Protected for " + ticks / 20 + "s. Apply Weakness and a golden apple.");
                    NativeJournal.aid(p, 1);
                } else if (target.getType() == EntityType.SKELETON && target.isUsingItem() && target.getUseItem().is(Items.BOW)) {
                    target.stopUsingItem();
                    state.putLong("WitcheryFrost", now + 400);
                    tell(p, "Interrupted. The archer can draw again.");
                } else return InteractionResult.FAIL;
                stack.shrink(1);
                give(p, Items.GLASS_BOTTLE);
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }
    }
}
