package org.raspizdai.saraycore.femboy.client;

import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.femboy.FemboycraftItems;
import org.raspizdai.saraycore.femboy.GarmentColors;
import org.raspizdai.saraycore.femboy.GarmentLength;
import org.raspizdai.saraycore.femboy.init.FemboycraftMenus;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client registrations for Femboycraft: the dyeing-loom screen and the
 * per-stack tint of the garment icons.
 *
 * <p>The item models carry {@code layer0}/{@code layer1}; Minecraft assigns
 * tint index 0 to layer0 and 1 to layer1, which is exactly the split the
 * primary/secondary masks and {@link GarmentColors} use.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT,
        bus = EventBusSubscriber.Bus.MOD)
public final class FemboycraftClient {

    private FemboycraftClient() {
    }

    @SubscribeEvent
    public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(FemboycraftMenus.DYEING_LOOM.get(), DyeingLoomScreen::new);
    }

    /** Lets the item models pick one of five length variants. */
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ResourceLocation property = ResourceLocation.fromNamespaceAndPath(SarayCore.MODID, "garment_length");
        event.enqueueWork(() -> {
            ItemProperties.register(FemboycraftItems.PROGRAMMING_SOCKS.get(), property,
                    FemboycraftClient::garmentLength);
            ItemProperties.register(FemboycraftItems.MITTENS.get(), property,
                    FemboycraftClient::garmentLength);
            // Debug copies use the same override predicate so their icon (and
            // thus the armor-stand model lookup) picks the right length variant.
            ItemProperties.register(FemboycraftItems.DEBUG_SOCKS.get(), property,
                    FemboycraftClient::garmentLength);
            ItemProperties.register(FemboycraftItems.DEBUG_MITTENS.get(), property,
                    FemboycraftClient::garmentLength);
            // Register the Curios renderer (renders the garment on the player
            // when worn in a Curios slot) only when Curios is loaded. The
            // receiver class imports Curios client API, so it must be class-
            // loaded only when Curios is present.
            if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
                FemboycraftCuriosClient.register();
            }
        });
    }

    private static float garmentLength(ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
        return GarmentLength.iconFraction(stack);
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(FemboycraftClient::garmentTint, FemboycraftItems.PROGRAMMING_SOCKS.get());
        event.register(FemboycraftClient::garmentTint, FemboycraftItems.MITTENS.get());
        event.register(FemboycraftClient::garmentTint, FemboycraftItems.DEBUG_SOCKS.get());
        event.register(FemboycraftClient::garmentTint, FemboycraftItems.DEBUG_MITTENS.get());
    }

    /** Layer 0 = primary colour, layer 1 = secondary; -1 leaves a layer plain. */
    private static int garmentTint(ItemStack stack, int tintIndex) {
        GarmentColors colors = GarmentColors.of(stack);
        return switch (tintIndex) {
            case 0 -> colors.primary();
            case 1 -> colors.secondary();
            default -> -1;
        };
    }
}