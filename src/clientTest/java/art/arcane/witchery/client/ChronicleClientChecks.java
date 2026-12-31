package art.arcane.witchery.client;

import art.arcane.witchery.Witchery;
import art.arcane.witchery.chronicle.Chronicle;
import art.arcane.witchery.chronicle.ChronicleRules;
import art.arcane.witchery.item.GuideBookItem;
import art.arcane.witchery.item.GuideBookPages;
import art.arcane.witchery.registry.WitcheryItems;
import net.minecraft.world.InteractionHand;
import art.arcane.witchery.client.screen.WitcheryConfigScreen;
import art.arcane.witchery.client.screen.WorkshopScreen;
import art.arcane.witchery.workshop.Fitting;
import art.arcane.witchery.workshop.WorkshopMenu;
import art.arcane.witchery.config.WitcheryClientConfig;
import art.arcane.witchery.item.DeathClothingItem;
import art.arcane.witchery.item.EarmuffsItem;
import art.arcane.witchery.item.WitchClothingItem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Map;

/** Only loaded in the opt-in client test run. The test world is disposable. */
@Mod.EventBusSubscriber(modid = Witchery.MODID, value = Dist.CLIENT)
public final class ChronicleClientChecks {
    private static int stage;
    private static int wait;
    private static boolean original;
    private static int bookTicks;
    private static final List<String> PICKS = List.of("Herbalist", "Solitary Flame", "Gatherer’s Step", "Living Art");
    private static final List<String> OTHERS = List.of("Briar Ward", "Keeper’s Pact", "Sun Dew", "Twin Art");

    private static void require(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    private static Button button(Minecraft game, String name) {
        return game.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.getMessage().getString().equals(name)).findFirst().orElseThrow();
    }

    private static void open(Minecraft game) {
        var info = ModList.get().getModContainerById(Witchery.MODID).orElseThrow().getModInfo();
        game.setScreen(ConfigScreenHandler.getScreenFactoryFor(info).orElseThrow().apply(game, game.screen));
        require(game.screen instanceof WitcheryConfigScreen, "Missing Forge config screen");
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || wait-- > 0) return;
        Minecraft game = Minecraft.getInstance();
        if (game.getOverlay() != null) return;
        if (stage == 0 && game.screen instanceof TitleScreen) {
            stage++;
            open(game);
            require(!button(game, "World").active, "World settings available outside a world");
            wait = 12;
        } else if (stage == 1) {
            stage++;
            game.screen.onClose();
            var settings = new LevelSettings("Witchery checks", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    true, new GameRules(), WorldDataConfiguration.DEFAULT);
            game.createWorldOpenFlows().createFreshLevel("checks-" + System.currentTimeMillis(), settings,
                    new WorldOptions(72L, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
        } else if (stage == 2 && game.player != null && game.screen == null && game.player.tickCount > 10) {
            stage++;
            checkRenderers(game);
            checkArmor(game);
            open(game);
            require(button(game, "World").active, "World settings unavailable in private game");
            button(game, "World").onPress();
            filter(game, "chronicle.enabled");
            wait = 12;
        } else if (stage == 3) {
            stage++;
            require(game.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .anyMatch(b -> b.getMessage().getString().startsWith("Chronicle")), "Search lost a nested option");
            button(game, "Client").onPress();
            original = WitcheryClientConfig.GUI_ON_LEFT.get();
            toggleHud(game);
            button(game, "Cancel").onPress();
            require(WitcheryClientConfig.GUI_ON_LEFT.get() == original, "Cancel leaked a change");
            open(game);
            toggleHud(game);
            button(game, "Save changes").onPress();
            // Let the asynchronous config watcher finish before building a second editor from the saved values.
            stage = -1;
            wait = 20;
        } else if (stage == -1) {
            require(WitcheryClientConfig.GUI_ON_LEFT.get() != original, "Save did not update the client");
            stage = 4;
            open(game);
            toggleHud(game);
            button(game, "Save changes").onPress();
            require(WitcheryClientConfig.GUI_ON_LEFT.get() == original, "Failed to restore the setting");
            if (game.screen != null) game.screen.onClose();
            openBook(game, true);
            wait = 5;
        } else if (stage >= 4) {
            checkBooks(game);
        }
    }

    private static void openBook(Minecraft game, boolean guide) {
        var server = game.getSingleplayerServer();
        var uuid = game.player.getUUID();
        server.execute(() -> {
            var reader = server.getPlayerList().getPlayer(uuid);
            var stack = new ItemStack((guide ? WitcheryItems.SEVEN_PATHS : WitcheryItems.FIELD_GRIMOIRE).get());
            reader.setItemInHand(InteractionHand.MAIN_HAND, stack);
            reader.inventoryMenu.broadcastChanges();
            stack.use(reader.level(), reader, InteractionHand.MAIN_HAND);
            if (!guide) {
                for (int i = 0; i < 75; i++) Chronicle.record(reader, ChronicleRules.Deed.HERB);
            }
        });
    }

    private static boolean showing(Minecraft game, String label, boolean enabled) {
        return game.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .anyMatch(button -> button.visible && button.active == enabled && button.getMessage().getString().equals(label));
    }

    private static void checkBooks(Minecraft game) {
        require(++bookTicks < 600, "Timed out at book step " + stage);
        if (stage == 4 && game.screen instanceof GuideBookScreen) {
            require(GuideBookPages.entries(GuideBookItem.Volume.PATHS, game.level, 0).size() == 86, "Guide pages");
            require(game.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT, 0, 0), "Guide page turn");
            stage++;
            wait = 5;
        } else if (stage == 5) {
            game.screen.onClose();
            stage++;
        } else if (stage == 6 && GuideBookItem.bookmark(game.player.getMainHandItem()) == 1) {
            Witchery.LOGGER.info("Seven Paths guide opened, page turned and bookmark synchronized");
            openBook(game, false);
            stage++;
            wait = 5;
        } else if (stage == 7 && game.screen instanceof GrimoireScreen) {
            button(game, "Talents").onPress();
            stage++;
            wait = 5;
        } else if (stage == 16 && game.screen instanceof GrimoireScreen && showing(game, "Craft", false)) {
            require(showing(game, "Reset", true), "Craft must not open the retraining page");
            button(game, "Ledger").onPress();
            stage = 40;
            wait = 6;
        } else if (stage == 40 && game.screen instanceof LedgerScreen) {
            filterLedger(game, "Field notes");
            button(game, "Field notes").onPress();
            stage++;
            wait = 8;
        } else if (stage == 41 && game.screen instanceof LedgerScreen && !showing(game, "Field notes", true)) {
            filterLedger(game, "Garden");
            require(game.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .anyMatch(btn -> btn.visible && btn.getMessage().getString().startsWith("◇")), "Unsealed field notes missing");
            button(game, "Index").onPress();
            stage++;
            wait = 8;
        } else if (stage == 42 && game.screen instanceof LedgerScreen && showing(game, "Homestead", true)) {
            filterLedger(game, "Flight and glyphs");
            button(game, "Flight and glyphs").onPress();
            stage++;
            wait = 8;
        } else if (stage == 43 && game.screen instanceof LedgerScreen && showing(game, "Wheel", true)) {
            button(game, "Wheel").onPress();
            require(showing(game, "List", true), "Wheel did not open");
            require(game.screen.keyPressed(51, 0, 0), "Cannot choose third slot");
            stage++;
            wait = 8;
        } else if (stage == 44 && game.screen instanceof LedgerScreen
                && showing(game, "◆ 3  Empty", true)) {
            button(game, "Book").onPress();
            Witchery.LOGGER.info("Ledger index, notes search, wheel and server slot response passed");
            stage++;
            wait = 4;
        } else if (stage == 45 && game.screen instanceof GrimoireScreen) {
            game.screen.onClose();
            stage = 17;
            openWorkshop(game, Fitting.Tool.BROOM);
        } else if (stage >= 17 && game.screen instanceof WorkshopScreen screen) {
            var menu = screen.getMenu();
            boolean broom = stage <= 18;
            var tool = broom ? Fitting.Tool.BROOM : Fitting.Tool.WAND;
            var part = broom ? Fitting.GALE_SHAFT : Fitting.STEADY_GRIP;
            if (stage % 2 == 1) {
                if (!showing(game, "Fit", true)) return;
                require(menu.tool == tool, "Wrong worktable opened");
                button(game, "Fit").onPress();
                stage++;
                wait = 8;
            } else if (menu.input().isEmpty() && tool.socket(0).on(menu.equipment()) == part) {
                Witchery.LOGGER.info("Client fitted {} at {}", part.id, tool);
                game.screen.onClose();
                stage++;
                if (broom) openWorkshop(game, Fitting.Tool.WAND);
                else {
                    Witchery.LOGGER.info("Chronicle client checks passed with the Craft reference page and both workshop screens");
                    game.stop();
                }
            }
        } else if (stage >= 8 && stage <= 15 && game.screen instanceof GrimoireScreen) {
            int step = (stage - 8) / 2;
            String pick = PICKS.get(step), other = OTHERS.get(step);
            boolean choose = stage % 2 == 0;
            if (!showing(game, pick, choose) || !showing(game, other, choose)) return;
            if (choose) {
                button(game, pick).onPress();
            } else {
                Witchery.LOGGER.info("R{} accepted {} and locked {}", step + 3, pick, other);
                if (step == 3) {
                    button(game, "Craft").onPress();
                    stage++;
                    wait = 5;
                    return;
                }
                button(game, "R" + (step + 4)).onPress();
            }
            stage++;
            wait = 5;
        }
    }

    private static void filterLedger(Minecraft game, String query) {
        game.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .findFirst().orElseThrow().setValue(query);
    }

    private static void openWorkshop(Minecraft game, Fitting.Tool tool) {
        var server = game.getSingleplayerServer();
        var uuid = game.player.getUUID();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(uuid);
            var pos = player.blockPosition().east(2);
            var state = tool.station().defaultBlockState();
            player.level().setBlockAndUpdate(pos, state);
            state.use(player.level(), player, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                    net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
            var menu = (WorkshopMenu) player.containerMenu;
            boolean broom = tool == Fitting.Tool.BROOM;
            menu.getSlot(0).set(new ItemStack(WitcheryItems.getRequired(broom ? "enchanted_broom" : "mysticbranch").get()));
            menu.getSlot(1).set(new ItemStack((broom ? Fitting.GALE_SHAFT : Fitting.STEADY_GRIP).item()));
            menu.broadcastChanges();
        });
    }

    private static void filter(Minecraft game, String text) {
        game.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .findFirst().orElseThrow().setValue(text);
    }

    private static void toggleHud(Minecraft game) {
        filter(game, "guiOnLeft");
        button(game, WitcheryClientConfig.GUI_ON_LEFT.get() ? "ON" : "OFF").onPress();
    }

    private static void checkRenderers(Minecraft game) {
        Map<?, ?> entities = ObfuscationReflectionHelper.getPrivateValue(EntityRenderDispatcher.class,
                game.getEntityRenderDispatcher(), "f_114362_");
        Map<?, ?> blocks = ObfuscationReflectionHelper.getPrivateValue(BlockEntityRenderDispatcher.class,
                game.getBlockEntityRenderDispatcher(), "f_112251_");
        int entityCount = 0;
        for (var key : ForgeRegistries.ENTITY_TYPES.getKeys()) {
            if (!key.getNamespace().equals(Witchery.MODID)) continue;
            require(entities.get(ForgeRegistries.ENTITY_TYPES.getValue(key)) != null, "Missing renderer for " + key);
            entityCount++;
        }
        long blockCount = ForgeRegistries.BLOCK_ENTITY_TYPES.getKeys().stream()
                .filter(key -> key.getNamespace().equals(Witchery.MODID))
                .filter(key -> blocks.containsKey(ForgeRegistries.BLOCK_ENTITY_TYPES.getValue(key))).count();
        require(entityCount >= 51 && blockCount >= 30, "Incomplete renderer registration");
        var missing = game.getModelManager().getMissingModel();
        var held = new java.util.ArrayList<>(List.of("witchhand", "deathshand", "brewbag", "huntsmanspear",
                "mysticbranch", "handbow", "canesword", "book_seven_paths", "field_grimoire",
                "soul_reliquary", "gravewatch", "lucid_thread", "prism_shard", "bark_graft", "glass_heart",
                "blood_chart", "ash_chart", "veil_chart"));
        held.addAll(WitcheryItems.WORKSHOP.keySet());
        held.addAll(WitcheryItems.ESTATE.keySet());
        for (String path : held) {
            var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath(Witchery.MODID, path));
            require(item != null, "Missing held item " + path);
            var model = game.getItemRenderer().getModel(new ItemStack(item), game.level, game.player, 0);
            require(model != missing, "Missing held item model " + path);
            var faces = model.getQuads(null, null, net.minecraft.util.RandomSource.create(0));
            if (WitcheryItems.ESTATE.containsKey(path) || WitcheryItems.WORKSHOP.containsKey(path) || List.of("soul_reliquary", "lucid_thread", "prism_shard",
                    "bark_graft", "glass_heart", "blood_chart", "ash_chart", "veil_chart").contains(path))
                require(!faces.isEmpty(), "Invisible item " + path);
            for (var quad : faces) {
                require(!quad.getSprite().contents().name().equals(net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation()),
                        "Missing held item texture " + path);
            }
        }
        int states = 0;
        var stationBlocks = new java.util.ArrayList<>(WitcheryItems.ESTATE.keySet());
        stationBlocks.addAll(List.of("stockade", "icestockade", "brewgas", "brewliquid", "vine", "pitgrass", "gravewatch", "broom_bench", "wand_table"));
        for (String path : stationBlocks) {
            var block = ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath(Witchery.MODID, path));
            require(block != null, "Missing block " + path);
            for (var state : block.getStateDefinition().getPossibleStates()) {
                var baked = game.getBlockRenderer().getBlockModel(state);
                require(baked != missing, "Missing model " + state);
                if (WitcheryItems.ESTATE.containsKey(path) || List.of("gravewatch", "broom_bench", "wand_table").contains(path)) {
                    var faces = baked.getQuads(state, null, net.minecraft.util.RandomSource.create(0));
                    require(!faces.isEmpty(), "Empty geometry " + state);
                    for (var face : faces) require(!face.getSprite().contents().name().equals(
                            net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation()), "Missing texture " + state);
                }
                states++;
            }
        }
        Witchery.LOGGER.info("Checked {} entity renderers, {} block entity renderers, {} held items and {} states",
                entityCount, blockCount, held.size(), states);
    }

    private static void checkArmor(Minecraft game) {
        var wearer = game.player;
        var original = new HumanoidModel<LivingEntity>(game.getEntityModels().bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        int items = 0;
        for (var item : ForgeRegistries.ITEMS) {
            if (!(item instanceof WitchClothingItem || item instanceof DeathClothingItem || item instanceof EarmuffsItem)) continue;
            var armor = (ArmorItem) item;
            var stack = new ItemStack(item);
            var slot = armor.getEquipmentSlot();
            var texture = ResourceLocation.parse(armor.getArmorTexture(stack, wearer, slot, null));
            require(game.getResourceManager().getResource(texture).isPresent(), "Missing " + texture);
            var extension = IClientItemExtensions.of(item);
            for (int pose = 0; pose < 6; pose++) {
                original.crouching = pose == 1;
                original.riding = pose == 2;
                original.young = pose == 5;
                original.rightArmPose = switch (pose) {
                    case 3 -> HumanoidModel.ArmPose.BOW_AND_ARROW;
                    case 4 -> HumanoidModel.ArmPose.BLOCK;
                    default -> HumanoidModel.ArmPose.EMPTY;
                };
                original.setupAnim(wearer, 1.5F, 0.8F, 4, 25, 15);
                original.setAllVisible(false);
                original.head.visible = original.hat.visible = slot == EquipmentSlot.HEAD;
                original.body.visible = slot == EquipmentSlot.CHEST || slot == EquipmentSlot.LEGS;
                original.leftArm.visible = original.rightArm.visible = slot == EquipmentSlot.CHEST;
                original.leftLeg.visible = original.rightLeg.visible = slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
                var model = (HumanoidModel<?>) extension.getGenericArmorModel(wearer, stack, slot, original);
                require(model != original && model.head.xRot == original.head.xRot
                        && model.rightLeg.xRot == original.rightLeg.xRot && model.rightArm.xRot == original.rightArm.xRot
                        && model.body.y == original.body.y && model.young == original.young
                        && vertices(model) > 0, "Missing worn pose " + pose + " for " + item);
            }
            if (!(item instanceof EarmuffsItem)) {
                try {
                    wearer.setInvisible(true);
                    var hidden = (HumanoidModel<?>) extension.getGenericArmorModel(wearer, stack, slot, original);
                    require(vertices(hidden) == 0, "Invisible wearer exposed " + item);
                } finally {
                    wearer.setInvisible(false);
                }
                require(vertices((HumanoidModel<?>) extension.getGenericArmorModel(wearer, stack, slot, original)) > 0,
                        "Cached model stayed invisible for " + item);
            }
            items++;
        }
        require(items >= 13, "Missing registered garments");
        Witchery.LOGGER.info("Checked {} garments across six poses", items);
    }

    private static int vertices(HumanoidModel<?> model) {
        BufferBuilder buffer = new BufferBuilder(8192);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        model.renderToBuffer(new PoseStack(), buffer, 0xf000f0, 0, 1, 1, 1, 1);
        var rendered = buffer.end();
        int count = rendered.drawState().vertexCount();
        rendered.release();
        return count;
    }
}
