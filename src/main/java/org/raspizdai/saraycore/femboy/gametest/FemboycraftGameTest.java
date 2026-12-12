package org.raspizdai.saraycore.femboy.gametest;

import org.raspizdai.saraycore.femboy.FemboycraftCreativeTab;
import org.raspizdai.saraycore.femboy.FemboycraftItems;
import org.raspizdai.saraycore.femboy.GarmentColors;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.flag.FeatureFlags;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Headless verification of the Femboycraft garments.
 *
 * <p>Asserts the two properties the garments exist to have: they occupy the
 * correct vanilla armor slot, and they carry the same armor points as iron
 * armor of that slot (5 for leggings, 6 for a chestplate). Also checks the
 * creative tab actually lists both pieces.</p>
 *
 * <p>Armor points are read from the stack's own attribute modifiers rather
 * than from a live entity: {@code LivingEntity} re-derives equipment attribute
 * modifiers during {@code tick()}, so a freshly equipped mock player would
 * still report zero armor.</p>
 */
@GameTestHolder("saraycore")
public class FemboycraftGameTest {

    private static final java.util.UUID ARMOR_ID =
            java.util.UUID.fromString("0f6b1c2e-0000-4000-8000-000000000001");

    /** Sums the ARMOR modifiers the stack contributes to the given slot group. */
    private static int armorPoints(ItemStack stack, EquipmentSlotGroup group) {
        int[] total = {0};
        stack.getAttributeModifiers().forEach(group, (attribute, modifier) -> {
            if (attribute.is(Attributes.ARMOR)) {
                total[0] += (int) Math.round(modifier.amount());
            }
        });
        return total[0];
    }

    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void socksOccupyLegSlotWithIronStats(GameTestHelper helper) {
        ArmorItem socks = FemboycraftItems.PROGRAMMING_SOCKS.get();
        if (socks.getType() != ArmorItem.Type.LEGGINGS) {
            helper.fail("programming socks are " + socks.getType() + ", expected LEGGINGS");
            return;
        }
        if (socks.getEquipmentSlot() != EquipmentSlot.LEGS) {
            helper.fail("programming socks equip to " + socks.getEquipmentSlot() + ", expected LEGS");
            return;
        }
        if (socks.getDefense() != 5) {
            helper.fail("programming socks give " + socks.getDefense() + " armor, expected 5 (iron leggings)");
            return;
        }

        ItemStack stack = new ItemStack(socks);
        if (armorPoints(stack, EquipmentSlotGroup.LEGS) != 5) {
            helper.fail("programming socks contribute " + armorPoints(stack, EquipmentSlotGroup.LEGS)
                    + " armor to the legs slot, expected 5");
            return;
        }
        if (armorPoints(stack, EquipmentSlotGroup.CHEST) != 0) {
            helper.fail("programming socks leak armor into the chest slot");
            return;
        }

        // Durability must match iron leggings (15 * 15) rather than being 0.
        int expectedDurability = ArmorItem.Type.LEGGINGS.getDurability(15);
        if (stack.getMaxDamage() != expectedDurability) {
            helper.fail("programming socks durability is " + stack.getMaxDamage()
                    + ", expected " + expectedDurability);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void mittensOccupyChestSlotWithIronStats(GameTestHelper helper) {
        ArmorItem mittens = FemboycraftItems.MITTENS.get();
        if (mittens.getType() != ArmorItem.Type.CHESTPLATE) {
            helper.fail("mittens are " + mittens.getType() + ", expected CHESTPLATE");
            return;
        }
        if (mittens.getEquipmentSlot() != EquipmentSlot.CHEST) {
            helper.fail("mittens equip to " + mittens.getEquipmentSlot() + ", expected CHEST");
            return;
        }
        if (mittens.getDefense() != 6) {
            helper.fail("mittens give " + mittens.getDefense() + " armor, expected 6 (iron chestplate)");
            return;
        }

        ItemStack stack = new ItemStack(mittens);
        if (armorPoints(stack, EquipmentSlotGroup.CHEST) != 6) {
            helper.fail("mittens contribute " + armorPoints(stack, EquipmentSlotGroup.CHEST)
                    + " armor to the chest slot, expected 6");
            return;
        }
        if (armorPoints(stack, EquipmentSlotGroup.LEGS) != 0) {
            helper.fail("mittens leak armor into the legs slot");
            return;
        }

        int expectedDurability = ArmorItem.Type.CHESTPLATE.getDurability(15);
        if (stack.getMaxDamage() != expectedDurability) {
            helper.fail("mittens durability is " + stack.getMaxDamage()
                    + ", expected " + expectedDurability);
            return;
        }
        helper.succeed();
    }

    /** Worn together the garments must add exactly 5 + 6 armor points. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void wornSetAddsElevenArmorPoints(GameTestHelper helper) {
        int total = armorPoints(new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()),
                EquipmentSlotGroup.LEGS)
                + armorPoints(new ItemStack(FemboycraftItems.MITTENS.get()),
                        EquipmentSlotGroup.CHEST);
        if (total != 11) {
            helper.fail("the full set adds " + total + " armor, expected 11");
            return;
        }
        helper.succeed();
    }

    /** Guards the data-driven half: vanilla must treat the garments as armor. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void garmentsAreTaggedAsArmor(GameTestHelper helper) {
        if (!new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()).is(ItemTags.LEG_ARMOR)) {
            helper.fail("programming socks are not in minecraft:leg_armor");
            return;
        }
        if (!new ItemStack(FemboycraftItems.MITTENS.get()).is(ItemTags.CHEST_ARMOR)) {
            helper.fail("mittens are not in minecraft:chest_armor");
            return;
        }
        if (!new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()).is(ItemTags.TRIMMABLE_ARMOR)) {
            helper.fail("programming socks are not in minecraft:trimmable_armor");
            return;
        }
        helper.succeed();
    }

    /**
     * Both pieces must be enchantable as armor; this is the tag that lets
     * Protection/Unbreaking/Mending apply.
     */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void garmentsAcceptArmorEnchantments(GameTestHelper helper) {
        if (!new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()).is(ItemTags.ARMOR_ENCHANTABLE)) {
            helper.fail("programming socks are not in minecraft:enchantable/armor");
            return;
        }
        if (!new ItemStack(FemboycraftItems.MITTENS.get()).is(ItemTags.ARMOR_ENCHANTABLE)) {
            helper.fail("mittens are not in minecraft:enchantable/armor");
            return;
        }
        helper.succeed();
    }

    /** The dedicated Femboycraft tab must list both garments. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void creativeTabListsBothGarments(GameTestHelper helper) {
        CreativeModeTab tab = FemboycraftCreativeTab.FEMBOYCRAFT.get();
        // Tabs are lazily filled; build the contents the same way the creative
        // screen would, then inspect them.
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(
                FeatureFlags.DEFAULT_FLAGS, true, helper.getLevel().registryAccess()));

        if (tab.getDisplayItems().stream()
                .noneMatch(s -> s.is(FemboycraftItems.PROGRAMMING_SOCKS.get()))) {
            helper.fail("Femboycraft tab does not list programming socks");
            return;
        }
        if (tab.getDisplayItems().stream()
                .noneMatch(s -> s.is(FemboycraftItems.MITTENS.get()))) {
            helper.fail("Femboycraft tab does not list mittens");
            return;
        }
        helper.succeed();
    }

    /** Garments default to black/white when no colours are stored. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void garmentsDefaultToBlackAndWhite(GameTestHelper helper) {
        ItemStack socks = new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get());
        GarmentColors colors = GarmentColors.of(socks);
        if (!colors.equals(GarmentColors.DEFAULT)) {
            helper.fail("uncoloured garment reports " + colors + ", expected the default palette");
            return;
        }
        if (GarmentColors.DEFAULT.primary() != GarmentColors.opaque(net.minecraft.world.item.DyeColor.BLACK)
                || GarmentColors.DEFAULT.secondary() != GarmentColors.opaque(net.minecraft.world.item.DyeColor.WHITE)) {
            helper.fail("default palette is not black/white");
            return;
        }
        helper.succeed();
    }

    /** Stored colours round-trip through the component; default removes it. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void garmentColorsRoundTripThroughTheComponent(GameTestHelper helper) {
        ItemStack socks = new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get());
        int red = GarmentColors.opaque(net.minecraft.world.item.DyeColor.RED);
        int blue = GarmentColors.opaque(net.minecraft.world.item.DyeColor.BLUE);
        GarmentColors.set(socks, new GarmentColors(red, blue));

        GarmentColors read = GarmentColors.of(socks);
        if (read.primary() != red || read.secondary() != blue) {
            helper.fail("colours did not round-trip: got " + read);
            return;
        }
        // Setting the default palette must clear the component again so
        // "reset" produces an identical stack to a freshly crafted one.
        GarmentColors.set(socks, GarmentColors.DEFAULT);
        if (socks.has(GarmentColors.TYPE.get())) {
            helper.fail("default palette left a component behind");
            return;
        }
        helper.succeed();
    }

    /** The loom accepts garments only, and applies the chosen palette. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void dyeingLoomMenuRepaintsOnlyGarments(GameTestHelper helper) {
        var loom = new org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity(
                net.minecraft.core.BlockPos.ZERO,
                org.raspizdai.saraycore.femboy.init.FemboycraftBlocks.DYEING_LOOM.get().defaultBlockState());
        var menu = new org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu(0, helper.makeMockPlayer(
                net.minecraft.world.level.GameType.SURVIVAL).getInventory(), loom);

        int red = GarmentColors.opaque(net.minecraft.world.item.DyeColor.RED);
        int gold = GarmentColors.opaque(net.minecraft.world.item.DyeColor.YELLOW);
        // Button ids 0..15 = primary dye id, 16..31 = secondary dye id.
        menu.clickMenuButton(null, net.minecraft.world.item.DyeColor.RED.getId());
        menu.clickMenuButton(null, 16 + net.minecraft.world.item.DyeColor.YELLOW.getId());
        if (menu.primaryColor() != red || menu.secondaryColor() != gold) {
            helper.fail("menu colour selection did not stick");
            return;
        }

        loom.setItem(0, new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()));
        menu.clickMenuButton(null, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.BUTTON_APPLY);
        GarmentColors applied = GarmentColors.of(loom.getItem(0));
        if (applied.primary() != red || applied.secondary() != gold) {
            helper.fail("apply wrote " + applied + " instead of the selected palette");
            return;
        }
        if (!loom.getItem(0).has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            helper.fail("coloured garment has no custom name");
            return;
        }

        // "Reset" with the default palette must strip the custom name/colours.
        menu.clickMenuButton(null, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.BUTTON_RESET);
        menu.clickMenuButton(null, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.BUTTON_APPLY);
        if (loom.getItem(0).has(GarmentColors.TYPE.get())
                || loom.getItem(0).has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            helper.fail("reset did not restore the plain garment");
            return;
        }

        // A non-garment must be rejected by the menu button handling.
        loom.setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
        menu.clickMenuButton(null, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.BUTTON_APPLY);
        if (loom.getItem(0).has(GarmentColors.TYPE.get())) {
            helper.fail("loom dyed a non-garment");
            return;
        }
        helper.succeed();
    }

    /** A dye in the dye slot overrides the swatch selection and is consumed. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void dyeSlotOverridesSwatchesAndIsConsumed(GameTestHelper helper) {
        var loom = new org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity(
                net.minecraft.core.BlockPos.ZERO,
                org.raspizdai.saraycore.femboy.init.FemboycraftBlocks.DYEING_LOOM.get().defaultBlockState());
        var menu = new org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu(0, helper.makeMockPlayer(
                net.minecraft.world.level.GameType.SURVIVAL).getInventory(), loom);

        // Swatches say red/blue; the dye says green and must win for primary.
        menu.clickMenuButton(null, net.minecraft.world.item.DyeColor.RED.getId());
        menu.clickMenuButton(null, 16 + net.minecraft.world.item.DyeColor.BLUE.getId());

        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT,
                new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()));
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.PRIMARY_DYE_SLOT,
                new ItemStack(net.minecraft.world.item.Items.GREEN_DYE, 2));

        menu.clickMenuButton(null, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.BUTTON_APPLY);

        GarmentColors applied = GarmentColors.of(loom.getItem(
                org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT));
        if (applied.primary() != GarmentColors.opaque(net.minecraft.world.item.DyeColor.GREEN)) {
            helper.fail("dye did not override the primary colour: " + Integer.toHexString(applied.primary()));
            return;
        }
        if (applied.secondary() != GarmentColors.opaque(net.minecraft.world.item.DyeColor.BLUE)) {
            helper.fail("secondary colour should still come from the swatches");
            return;
        }
        ItemStack dyeLeft = loom.getItem(
                org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.PRIMARY_DYE_SLOT);
        if (dyeLeft.getCount() != 1) {
            helper.fail("dye should be consumed once, stack has " + dyeLeft.getCount());
            return;
        }
        helper.succeed();
    }

    /** With no dye the swatch selection is used unchanged. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void emptyDyeSlotUsesSwatches(GameTestHelper helper) {
        var loom = new org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity(
                net.minecraft.core.BlockPos.ZERO,
                org.raspizdai.saraycore.femboy.init.FemboycraftBlocks.DYEING_LOOM.get().defaultBlockState());
        var menu = new org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu(0, helper.makeMockPlayer(
                net.minecraft.world.level.GameType.SURVIVAL).getInventory(), loom);

        menu.clickMenuButton(null, net.minecraft.world.item.DyeColor.PURPLE.getId());
        menu.clickMenuButton(null, 16 + net.minecraft.world.item.DyeColor.ORANGE.getId());
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT,
                new ItemStack(FemboycraftItems.MITTENS.get()));

        menu.clickMenuButton(null, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.BUTTON_APPLY);
        GarmentColors applied = GarmentColors.of(loom.getItem(
                org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT));
        if (applied.primary() != GarmentColors.opaque(net.minecraft.world.item.DyeColor.PURPLE)
                || applied.secondary() != GarmentColors.opaque(net.minecraft.world.item.DyeColor.ORANGE)) {
            helper.fail("swatch colours were not applied when the dye slot is empty");
            return;
        }
        helper.succeed();
    }
}
