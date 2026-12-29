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

    /** The loom shows a live preview and consumes inputs when the result is taken. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void dyeingLoomPreviewAndConsumption(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var loom = new org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity(
                net.minecraft.core.BlockPos.ZERO,
                org.raspizdai.saraycore.femboy.init.FemboycraftBlocks.DYEING_LOOM.get().defaultBlockState());
        var menu = new org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu(0, player.getInventory(), loom);

        int red = GarmentColors.opaque(net.minecraft.world.item.DyeColor.RED);
        int gold = GarmentColors.opaque(net.minecraft.world.item.DyeColor.YELLOW);

        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT,
                new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()));
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.PRIMARY_DYE_SLOT,
                new ItemStack(net.minecraft.world.item.Items.RED_DYE));
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.SECONDARY_DYE_SLOT,
                new ItemStack(net.minecraft.world.item.Items.YELLOW_DYE));

        menu.broadcastChanges();
        ItemStack preview = menu.getSlot(org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT).getItem();
        if (preview.isEmpty()) {
            helper.fail("result slot is empty with a garment + dyes present");
            return;
        }
        GarmentColors applied = GarmentColors.of(preview);
        if (applied.primary() != red || applied.secondary() != gold) {
            helper.fail("preview shows " + applied + " instead of the dye-slot colours");
            return;
        }
        if (!preview.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            helper.fail("preview has no custom name");
            return;
        }

        // Take the result (shift-click into the player inventory).
        ItemStack taken = menu.quickMoveStack(player, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT);
        if (taken.isEmpty()) {
            helper.fail("could not take the result");
            return;
        }
        if (!loom.getItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT).isEmpty()) {
            helper.fail("garment was not consumed");
            return;
        }
        if (!loom.getItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.PRIMARY_DYE_SLOT).isEmpty()
                || !loom.getItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.SECONDARY_DYE_SLOT).isEmpty()) {
            helper.fail("dyes were not consumed");
            return;
        }

        // A non-garment in the garment slot must produce no preview.
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT,
                new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
        menu.broadcastChanges();
        if (!menu.getSlot(org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT).getItem().isEmpty()) {
            helper.fail("loom produced a preview for a non-garment");
            return;
        }
        helper.succeed();
    }

    /** Removing the garment clears the preview — no stale result to dupe. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void removingGarmentClearsPreview(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var loom = new org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity(
                net.minecraft.core.BlockPos.ZERO,
                org.raspizdai.saraycore.femboy.init.FemboycraftBlocks.DYEING_LOOM.get().defaultBlockState());
        var menu = new org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu(0, player.getInventory(), loom);

        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT,
                new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()));
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.PRIMARY_DYE_SLOT,
                new ItemStack(net.minecraft.world.item.Items.RED_DYE));
        menu.broadcastChanges();
        if (menu.getSlot(org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT).getItem().isEmpty()) {
            helper.fail("preview did not appear");
            return;
        }

        // Pull the garment back out.
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT, ItemStack.EMPTY);
        menu.broadcastChanges();
        if (!menu.getSlot(org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT).getItem().isEmpty()) {
            helper.fail("preview was not cleared when the garment was removed");
            return;
        }

        // Taking the (now empty) result must not consume the dye that is left.
        ItemStack taken = menu.quickMoveStack(player, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT);
        if (!taken.isEmpty()) {
            helper.fail("took a result with no garment present");
            return;
        }
        if (loom.getItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.PRIMARY_DYE_SLOT).isEmpty()) {
            helper.fail("the leftover dye was consumed by an empty result");
            return;
        }
        helper.succeed();
    }

    /** An empty dye slot leaves that half of the existing colours untouched. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void emptyDyeSlotKeepsExistingColour(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var loom = new org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity(
                net.minecraft.core.BlockPos.ZERO,
                org.raspizdai.saraycore.femboy.init.FemboycraftBlocks.DYEING_LOOM.get().defaultBlockState());
        var menu = new org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu(0, player.getInventory(), loom);

        ItemStack garment = new ItemStack(FemboycraftItems.MITTENS.get());
        int blue = GarmentColors.opaque(net.minecraft.world.item.DyeColor.BLUE);
        GarmentColors.set(garment, new GarmentColors(blue, GarmentColors.DEFAULT.secondary()));
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT, garment);

        int red = GarmentColors.opaque(net.minecraft.world.item.DyeColor.RED);
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.PRIMARY_DYE_SLOT,
                new ItemStack(net.minecraft.world.item.Items.RED_DYE));

        menu.broadcastChanges();
        GarmentColors applied = GarmentColors.of(menu.getSlot(
                org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT).getItem());
        if (applied.primary() != red) {
            helper.fail("primary dye was not applied");
            return;
        }
        if (applied.secondary() != GarmentColors.DEFAULT.secondary()) {
            helper.fail("empty secondary dye slot should have kept the existing colour");
            return;
        }
        helper.succeed();
    }

    /** The two length bars drive the preview and are written on take. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void dyeingLoomLengthWrittenOnTake(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var loom = new org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity(
                net.minecraft.core.BlockPos.ZERO,
                org.raspizdai.saraycore.femboy.init.FemboycraftBlocks.DYEING_LOOM.get().defaultBlockState());
        var menu = new org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu(0, player.getInventory(), loom);

        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT,
                new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()));
        // Let the menu adopt the garment's stored lengths first.
        menu.broadcastChanges();

        int wantLeft = 90;
        int wantRight = 20;
        menu.clickMenuButton(player, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.LENGTH_BUTTON_BASE_LEFT + wantLeft);
        menu.clickMenuButton(player, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.LENGTH_BUTTON_BASE_RIGHT + wantRight);
        if (menu.leftLength() != wantLeft || menu.rightLength() != wantRight) {
            helper.fail("bars did not update: " + menu.leftLength() + "/" + menu.rightLength());
            return;
        }
        menu.broadcastChanges();
        ItemStack preview = menu.getSlot(org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT).getItem();
        if (org.raspizdai.saraycore.femboy.GarmentLength.left(preview) != wantLeft
                || org.raspizdai.saraycore.femboy.GarmentLength.right(preview) != wantRight) {
            helper.fail("preview does not carry the selected lengths");
            return;
        }

        ItemStack taken = menu.quickMoveStack(player, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT);
        if (org.raspizdai.saraycore.femboy.GarmentLength.left(taken) != wantLeft
                || org.raspizdai.saraycore.femboy.GarmentLength.right(taken) != wantRight) {
            helper.fail("taken result has wrong lengths");
            return;
        }
        if (org.raspizdai.saraycore.femboy.GarmentLength.variant(wantLeft) != 4) {
            helper.fail("left length 90 should select the longest visual variant");
            return;
        }
        helper.succeed();
    }

    /** The length component round-trips; the default value is not stored. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void garmentLengthRoundTripThroughTheComponent(GameTestHelper helper) {
        ItemStack socks = new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get());
        if (!org.raspizdai.saraycore.femboy.GarmentLength.of(socks)
                .equals(org.raspizdai.saraycore.femboy.GarmentLength.Lengths.DEFAULTS)) {
            helper.fail("fresh garment does not report the default lengths");
            return;
        }
        org.raspizdai.saraycore.femboy.GarmentLength.set(socks, 80, 30);
        if (org.raspizdai.saraycore.femboy.GarmentLength.left(socks) != 80
                || org.raspizdai.saraycore.femboy.GarmentLength.right(socks) != 30) {
            helper.fail("lengths did not round-trip");
            return;
        }
        org.raspizdai.saraycore.femboy.GarmentLength.set(socks,
                org.raspizdai.saraycore.femboy.GarmentLength.DEFAULT,
                org.raspizdai.saraycore.femboy.GarmentLength.DEFAULT);
        if (socks.has(org.raspizdai.saraycore.femboy.GarmentLength.TYPE.get())) {
            helper.fail("default lengths left a component behind");
            return;
        }
        if (org.raspizdai.saraycore.femboy.GarmentLength.snap(83) != 85
                || org.raspizdai.saraycore.femboy.GarmentLength.snap(2) != 0) {
            helper.fail("snap to 5% is wrong");
            return;
        }
        helper.succeed();
    }

    /**
     * The material slot is the grow/shrink exchange: growing the garment
     * consumes wool/string from it, shrinking deposits white wool back.
     */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void dyeingLoomMaterialGrowAndShrink(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var loom = new org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity(
                net.minecraft.core.BlockPos.ZERO,
                org.raspizdai.saraycore.femboy.init.FemboycraftBlocks.DYEING_LOOM.get().defaultBlockState());
        var menu = new org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu(0, player.getInventory(), loom);

        // Phase 1: grow left side 50 -> 70 = 4 steps, needs 4 wool.
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT,
                new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()));
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.MATERIAL_SLOT,
                new ItemStack(net.minecraft.world.item.Items.WHITE_WOOL, 4));
        menu.broadcastChanges();
        menu.clickMenuButton(player, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.LENGTH_BUTTON_BASE_LEFT + 70);
        menu.broadcastChanges();
        ItemStack grown = menu.quickMoveStack(player,
                org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT);
        if (grown.isEmpty()) {
            helper.fail("could not take the grown result (material shortfall blocked it?)");
            return;
        }
        if (org.raspizdai.saraycore.femboy.GarmentLength.left(grown) != 70) {
            helper.fail("grown result does not carry the new length");
            return;
        }
        if (!loom.getItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.MATERIAL_SLOT).isEmpty()) {
            helper.fail("growing did not consume the material");
            return;
        }

        // Phase 2: shrink back 70 -> 50 = 4 steps, should return 4 white wool.
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT, grown.copy());
        menu.broadcastChanges();
        menu.clickMenuButton(player, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.LENGTH_BUTTON_BASE_LEFT + 50);
        menu.broadcastChanges();
        ItemStack shrunk = menu.quickMoveStack(player,
                org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT);
        if (org.raspizdai.saraycore.femboy.GarmentLength.left(shrunk) != 50) {
            helper.fail("shrunk result does not carry the new length");
            return;
        }
        ItemStack returned = loom.getItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.MATERIAL_SLOT);
        if (returned.getCount() != 4 || !returned.is(net.minecraft.world.item.Items.WHITE_WOOL)) {
            helper.fail("shrinking did not return the cut-off as white wool: " + returned);
            return;
        }

        // Phase 3: growth with insufficient material is refused by mayPickup.
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.GARMENT_SLOT,
                new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()));
        loom.setItem(org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.MATERIAL_SLOT,
                new ItemStack(net.minecraft.world.item.Items.WHITE_WOOL, 1));
        menu.broadcastChanges();
        menu.clickMenuButton(player, org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.LENGTH_BUTTON_BASE_LEFT + 90);
        menu.broadcastChanges();
        if (menu.getSlot(org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu.RESULT_SLOT).mayPickup(player)) {
            helper.fail("mayPickup allowed a grow with insufficient material");
            return;
        }
        helper.succeed();
    }

    /**
     * Without Curios loaded (the GameTest server never runs Curios) the garments
     * must still resolve to their vanilla armor slot, so right-click equips them
     * as ordinary armor.
     */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void garmentsAreVanillaArmorWithoutCurios(GameTestHelper helper) {
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
            // Not the path under test here; skip rather than fail.
            helper.succeed();
            return;
        }
        if (((ArmorItem) FemboycraftItems.PROGRAMMING_SOCKS.get()).getType() != ArmorItem.Type.LEGGINGS) {
            helper.fail("socks should be leggings-slot armor without Curios");
            return;
        }
        if (((ArmorItem) FemboycraftItems.MITTENS.get()).getType() != ArmorItem.Type.CHESTPLATE) {
            helper.fail("mittens should be chestplate-slot armor without Curios");
            return;
        }
        helper.succeed();
    }

    /**
     * The hidden debug items exist, are vanilla armor of the matching slot, and
     * are rejected by the loom's garment slot — they are preview-only props.
     */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 60, batch = "femboy")
    public static void debugItemsAreHiddenArmorProps(GameTestHelper helper) {
        if (!(FemboycraftItems.DEBUG_SOCKS.get() instanceof ArmorItem debugSocks)
                || debugSocks.getType() != ArmorItem.Type.LEGGINGS) {
            helper.fail("debug_socks must be a leggings-slot ArmorItem for the armor-stand preview");
            return;
        }
        if (!(FemboycraftItems.DEBUG_MITTENS.get() instanceof ArmorItem debugMittens)
                || debugMittens.getType() != ArmorItem.Type.CHESTPLATE) {
            helper.fail("debug_mittens must be a chestplate-slot ArmorItem for the armor-stand preview");
            return;
        }
        ItemStack debugSocksStack = new ItemStack(FemboycraftItems.DEBUG_SOCKS.get());
        ItemStack debugMittensStack = new ItemStack(FemboycraftItems.DEBUG_MITTENS.get());
        if (org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.isGarment(debugSocksStack)
                || org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity.isGarment(debugMittensStack)) {
            helper.fail("debug items must not be accepted by the loom's garment slot");
            return;
        }
        // A debug stack carrying a result's colours/lengths round-trips those
        // components, so the armor-stand preview model matches the garment.
        GarmentColors colors = new GarmentColors(0x112233, 0x445566);
        GarmentColors.set(debugSocksStack, colors);
        org.raspizdai.saraycore.femboy.GarmentLength.set(debugSocksStack, 70, 30);
        if (!GarmentColors.of(debugSocksStack).equals(colors)) {
            helper.fail("debug item did not carry garment colours");
            return;
        }
        if (org.raspizdai.saraycore.femboy.GarmentLength.left(debugSocksStack) != 70
                || org.raspizdai.saraycore.femboy.GarmentLength.right(debugSocksStack) != 30) {
            helper.fail("debug item did not carry garment lengths");
            return;
        }
        helper.succeed();
    }
}
