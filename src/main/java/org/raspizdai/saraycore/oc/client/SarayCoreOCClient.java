package org.raspizdai.saraycore.oc.client;

import li.cil.oc.api.Driver;
import li.cil.oc.api.driver.DeviceInfo;
import li.cil.oc.api.driver.DriverItem;
import li.cil.oc.api.network.ManagedEnvironment;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.raspizdai.saraycore.SarayCore;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Adds the OpenComputers {@code product} device-info string to the tooltip of
 * OC component items.
 *
 * <p>Because the vanilla creative search tree ({@code SearchRegistry.CREATIVE_NAMES})
 * indexes tooltip lines, the same line also makes the {@code product} name
 * searchable in the creative inventory search tab — e.g. typing
 * "FlexiArch" finds the CPUs.</p>
 *
 * <p>The product is resolved by asking OC's driver registry for the
 * {@link DriverItem} handling the stack and reading {@link DeviceInfo} off the
 * environment it creates. Most OC drivers create their environment without
 * touching the host (e.g. {@code new CPU(tier(stack))}), so passing
 * {@code null} works; drivers that do need a host are caught and skipped.
 * Results are cached per item id, since OC encodes tier as separate items.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT)
public final class SarayCoreOCClient {
    private static final Map<ResourceLocation, String> PRODUCT_CACHE = new ConcurrentHashMap<>();

    private SarayCoreOCClient() {
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        Item item = stack.getItem();
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        if (key == null || key.getNamespace().equals(SarayCore.MODID)) {
            // Skip our own items; they don't carry OC device info.
            return;
        }
        String product = PRODUCT_CACHE.computeIfAbsent(key, k -> resolveProduct(stack));
        if (product != null && !product.isEmpty()) {
            event.getToolTip().add(Component.literal(product).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static String resolveProduct(ItemStack stack) {
        try {
            DriverItem driver = Driver.driverFor(stack);
            if (driver == null) {
                return null;
            }
            ManagedEnvironment environment = driver.createEnvironment(stack, null);
            if (environment instanceof DeviceInfo info) {
                Map<String, String> deviceInfo = info.getDeviceInfo();
                if (deviceInfo != null) {
                    return deviceInfo.get("product");
                }
            }
        } catch (Throwable ignored) {
            // Driver needs a host or otherwise can't be sampled headless; skip.
            return null;
        }
        return null;
    }
}
