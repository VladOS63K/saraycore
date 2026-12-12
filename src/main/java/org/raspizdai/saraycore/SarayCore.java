package org.raspizdai.saraycore;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(SarayCore.MODID)
public class SarayCore {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "saraycore";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    // Create a Deferred Register to hold Blocks which will all be registered under the "saraycore" namespace
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    // Create a Deferred Register to hold Items which will all be registered under the "saraycore" namespace
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    // Create a Deferred Register to hold CreativeModeTabs which will all be registered under the "saraycore" namespace
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // SarayCore's own creative tab. We deliberately do NOT use
    // withTabsBefore/withTabsAfter: anchoring onto a vanilla bottom-row tab
    // (e.g. COMBAT) inserts this tab into that row, which pushes SPAWN_EGGS
    // off the visible row and makes it look like it "replaced" the spawn eggs
    // tab. Leaving the tab unanchored appends it after all vanilla tabs, so
    // every vanilla tab keeps its slot.
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CREATIVE_TAB = CREATIVE_MODE_TABS.register("saraycore", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.saraycore"))
            // Tab icon: the tier 4 internet card. Its texture is 16x32 (two
            // animation frames) and both frames are identical, so the tab
            // shows the plain 16x16 card face — the same image as the mod
            // logo. OpenComputers is optional, so without it the tab has
            // nothing to show and gets an empty icon.
            .icon(() -> ModList.get().isLoaded("opencomputers")
                    ? org.raspizdai.saraycore.oc.init.SarayCoreOCItems.INTERNET_CARD_T4.get().getDefaultInstance()
                    : ItemStack.EMPTY)
            .displayItems((parameters, output) -> {
                // OpenComputers integration items (only when OC is present)
                if (ModList.get().isLoaded("opencomputers")) {
                    output.accept(org.raspizdai.saraycore.oc.init.SarayCoreOCBlocks.MAX_CASE_ITEM.get());
                    output.accept(org.raspizdai.saraycore.oc.init.SarayCoreOCBlocks.RAID_T2_ITEM.get());
                    output.accept(org.raspizdai.saraycore.oc.init.SarayCoreOCItems.INTERNET_CARD_T4.get());
                }
            }).build());

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public SarayCore(IEventBus modEventBus, ModContainer modContainer) {
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register the OpenComputers integration module (blocks/items). No-op
        // when OpenComputers is not installed.
        org.raspizdai.saraycore.oc.SarayCoreOC.register(modEventBus);

        // Register the Femboycraft module (garment armor + its own creative tab).
        org.raspizdai.saraycore.femboy.Femboycraft.register(modEventBus);

        // Register the Deferred Register to the mod event bus so blocks get registered
        BLOCKS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so items get registered
        ITEMS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so tabs get registered
        CREATIVE_MODE_TABS.register(modEventBus);
        // Tape drive quality-of-life sounds (insert/eject/rewind).
        SarayCoreSounds.register(modEventBus);

        // Register ourselves for server and other game events we are interested in.
        // Note that this is necessary if and only if we want *this* class (SarayCore) to respond directly to events.
        // Do not add this line if there are no @SubscribeEvent-annotated functions in this class, like onServerStarting() below.
        NeoForge.EVENT_BUS.register(this);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // Some common setup code
        LOGGER.info("HELLO FROM COMMON SETUP");

        if (Config.LOG_DIRT_BLOCK.getAsBoolean()) {
            LOGGER.info("DIRT BLOCK >> {}", BuiltInRegistries.BLOCK.getKey(Blocks.DIRT));
        }

        LOGGER.info("{}{}", Config.MAGIC_NUMBER_INTRODUCTION.get(), Config.MAGIC_NUMBER.getAsInt());

        Config.ITEM_STRINGS.get().forEach((item) -> LOGGER.info("ITEM >> {}", item));
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Do something when the server starts
        LOGGER.info("HELLO from server starting");
    }
}