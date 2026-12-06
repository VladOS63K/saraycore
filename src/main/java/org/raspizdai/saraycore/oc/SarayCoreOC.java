package org.raspizdai.saraycore.oc;

import li.cil.oc.api.Driver;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.minecraft.resources.ResourceLocation;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.driver.DriverInternetCardTier4;
import org.raspizdai.saraycore.oc.driver.ExampleComponentDriver;
import org.raspizdai.saraycore.oc.init.SarayCoreOCBlocks;
import org.raspizdai.saraycore.oc.init.SarayCoreOCItems;
import org.raspizdai.saraycore.oc.init.SarayCoreOCMenuTypes;

/**
 * OpenComputers integration entrypoint.
 *
 * <p>{@link #register(IEventBus)} is called from the SarayCore mod
 * constructor so that OC-specific blocks/items are registered with the mod
 * event bus in time for {@code RegisterEvent}. It is a no-op when
 * OpenComputers is not installed.</p>
 *
 * <p>The {@code @EventBusSubscriber} methods handle later lifecycle phases:
 * driver registration in {@code FMLCommonSetupEvent} and creative tab
 * population. They are guarded so the mod still loads fine without OC.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID)
public final class SarayCoreOC {
    private SarayCoreOC() {
    }

    /**
     * Called from the core mod constructor. Registers OC-dependent
     * blocks/items only when OpenComputers is present.
     */
    public static void register(IEventBus modBus) {
        SarayCoreOCBlocks.register(modBus);
        SarayCoreOCItems.register(modBus);
        SarayCoreOCMenuTypes.register(modBus);
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        event.enqueueWork(() -> {
            // Register our custom item driver -> makes SarayCore's example item
            // act as an OC upgrade component exposing the "example" component.
            Driver.add(new ExampleComponentDriver());

            // Tier 4 Internet Card driver -> 3× read speed.
            Driver.add(new DriverInternetCardTier4());

            // Loot floppy disk with the SarayCore-fixed tape.lua. The URL
            // write path downloads to a temp file first (with yielding between
            // reads) then writes to the tape, avoiding the "too long without
            // yielding" crash on OC 1.21+'s async internet reads.
            try {
                var lootPath = ResourceLocation.fromNamespaceAndPath(
                        SarayCore.MODID, "loot/tape");
                li.cil.oc.api.API.items.registerFloppy(
                        "tape",
                        "sc_tape",
                        lootPath,
                        net.minecraft.world.item.DyeColor.WHITE,
                        () -> li.cil.oc.api.FileSystem.fromResource(lootPath),
                        false
                );
                SarayCore.LOGGER.info("Registered SarayCore tape loot floppy");
            } catch (Throwable t) {
                SarayCore.LOGGER.warn("Failed to register tape loot floppy", t);
            }

            // Add more drivers / converters / environment providers here.
            // Driver.add(new YourBlockDriver());
            // Driver.add((Converter) YourConverter::convert);
        });
    }

    @SubscribeEvent
    public static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        // Place the Max Case in OpenComputers' own creative tab (the "main"
        // tab, id "opencomputers:main"). OC's CreativeModeTabMixin reroutes
        // event-added stacks into the "Misc" section of that tab.
        var tabId = event.getTabKey().location();
        if ("opencomputers".equals(tabId.getNamespace()) && "main".equals(tabId.getPath())) {
            event.accept(SarayCoreOCBlocks.MAX_CASE_ITEM.get().getDefaultInstance());
            event.accept(SarayCoreOCBlocks.RAID_T2_ITEM.get().getDefaultInstance());
            event.accept(SarayCoreOCItems.INTERNET_CARD_T4.get().getDefaultInstance());
        }
    }

    /**
     * Strips the audio card recipe so the hidden item cannot be crafted either.
     * This runs after the server's recipe manager has loaded; replacing the
     * list with the filtered view rebuilds OC's internal name/type indexes.
     */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        try {
            var recipeManager = event.getServer().getRecipeManager();
            var audioCard = ResourceLocation.fromNamespaceAndPath("opencomputers", "audiocard1");
            var recipes = recipeManager.getRecipes();
            if (recipes.stream().noneMatch(holder -> holder.id().equals(audioCard))) {
                return;
            }
            var filtered = recipes.stream()
                    .filter(holder -> !holder.id().equals(audioCard))
                    .toList();
            recipeManager.replaceRecipes(filtered);
            SarayCore.LOGGER.info("Removed outdated OpenComputers audio card recipe");
        } catch (Throwable t) {
            SarayCore.LOGGER.warn("Could not remove OpenComputers audio card recipe", t);
        }
    }
}
