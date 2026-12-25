package org.cyclops.integratedtunnels.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.cyclops.commoncapabilities.api.capability.itemhandler.ItemMatch;
import org.cyclops.cyclopscore.datastructure.DimPos;
import org.cyclops.cyclopscore.gametest.GameTest;
import org.cyclops.integrateddynamics.RegistryEntries;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integrateddynamics.api.network.IPartNetwork;
import org.cyclops.integrateddynamics.api.network.IPositionedAddonsNetworkIngredients;
import org.cyclops.integrateddynamics.api.part.PartPos;
import org.cyclops.integrateddynamics.api.part.PartTarget;
import org.cyclops.integrateddynamics.api.part.aspect.property.IAspectProperties;
import org.cyclops.integrateddynamics.api.part.write.IPartStateWriter;
import org.cyclops.integrateddynamics.core.block.IgnoredBlockStatus;
import org.cyclops.integrateddynamics.core.evaluate.operator.CurriedOperator;
import org.cyclops.integrateddynamics.core.evaluate.operator.Operators;
import org.cyclops.integrateddynamics.core.evaluate.variable.*;
import org.cyclops.integrateddynamics.core.helper.NetworkHelpers;
import org.cyclops.integrateddynamics.core.helper.PartHelpers;
import org.cyclops.integrateddynamics.part.aspect.Aspects;
import org.cyclops.integratedtunnels.Capabilities;
import org.cyclops.integratedtunnels.GeneralConfig;
import org.cyclops.integratedtunnels.Reference;
import org.cyclops.integratedtunnels.api.network.IItemNetwork;
import org.cyclops.integratedtunnels.core.part.IPartTypeInterfacePositionedAddon;
import org.cyclops.integratedtunnels.part.PartTypeInterfaceFilteringItem;
import org.cyclops.integratedtunnels.part.PartTypes;
import org.cyclops.integratedtunnels.part.aspect.TunnelAspectWriteBuilders;
import org.cyclops.integratedtunnels.part.aspect.TunnelAspects;

import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.createVariableForValue;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.createVariableFromReader;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.getAspectPropertyVariableError;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.getEffectiveAspectProperty;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.placeVariableInWriter;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.setAspectPropertyVariable;
import static org.cyclops.integratedtunnels.gametest.GameTestHelpersIntegratedTunnels.applyOffsetEnhancement;
import static org.cyclops.integratedtunnels.gametest.GameTestHelpersIntegratedTunnels.setCraft;
import static org.cyclops.integratedtunnels.gametest.GameTestHelpersIntegratedTunnels.setPassiveInteraction;
import static org.cyclops.integratedtunnels.gametest.GameTestHelpersIntegratedTunnels.setTargetOffset;
import static org.cyclops.integratedtunnels.gametest.GameTestHelpersIntegratedTunnels.setTargetSide;
import static org.cyclops.integratedtunnels.gametest.GameTestHelpersIntegratedTunnels.setTargetSideViaSettings;

public class GameTestsItems {

    public static final String TEMPLATE_EMPTY = Reference.MOD_ID + ":empty10";
    public static final int TIMEOUT = 2000;
    public static final int TICKS_PASSIVE_INTERACTION = 100;
    public static final int TICKS_NETWORK_INIT = 20;
    public static final int TICKS_TRANSFER = 100;
    public static final int SLOT_FURNACE_INPUT = 0;
    public static final int SLOT_FURNACE_FUEL = 1;
    public static final int SLOT_FURNACE_OUTPUT = 2;
    public static final BlockPos POS = BlockPos.ZERO.offset(2, 0, 2);

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToInterfaceBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in importer
        ItemStack variableAspect = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Item.BOOLEAN_IMPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if items are moved
            helper.assertContainerContains(POS.east().east(), Items.WOOL.white());
            helper.assertContainerContains(POS.east().east(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.east().east(), Items.DIAMOND_PICKAXE);
            helper.assertContainerEmpty(POS.west());

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.IMPORTER_ITEM.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)), Direction.WEST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Item.BOOLEAN_IMPORT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Item.BOOLEAN_IMPORT).isEmpty(), Component.literal("Active aspect has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceToExporterBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place item exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in exporter
        ItemStack variableAspect = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.Item.BOOLEAN_EXPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if items are moved
            helper.assertContainerContains(POS.east().east(), Items.WOOL.white());
            helper.assertContainerContains(POS.east().east(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.east().east(), Items.DIAMOND_PICKAXE);
            helper.assertContainerEmpty(POS.west());

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Exporter is deactivated"));
            helper.assertValueEqual(
                    PartTypes.EXPORTER_ITEM.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)), Direction.EAST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Item.BOOLEAN_EXPORT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Item.BOOLEAN_EXPORT).isEmpty(), Component.literal("Active aspect has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceToExporterItemCraftMissing(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place item exporter
        PartPos exporterPos = PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST);
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));

        // Place empty chests, so the exported item is not present in the network
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Export an item with crafting enabled, which makes the exporter check if the target accepts the crafting result
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_ITEMSTACK, ValueObjectTypeItemStack.ValueItemStack.of(new ItemStack(Items.ACACIA_LEAVES)));
        placeVariableInWriter(helper, helper.getLevel(), exporterPos, TunnelAspects.Write.Item.ITEMSTACK_EXPORT, variableAspect);
        setCraft(exporterPos, TunnelAspects.Write.Item.ITEMSTACK_EXPORT, true);

        helper.runAfterDelay(TICKS_NETWORK_INIT + TICKS_TRANSFER, () -> {
            // Check that nothing was moved, and the simulated insertion of the crafting result was not committed
            helper.assertContainerEmpty(POS.west());
            helper.assertContainerEmpty(POS.east().east());

            // Check exporter state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(exporterPos).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Exporter is deactivated"));
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Item.ITEMSTACK_EXPORT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Item.ITEMSTACK_EXPORT).isEmpty(), Component.literal("Active aspect has errors"));
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceToExporterItemCraftMissingRequestsCrafting(GameTestHelper helper) {
        GameTestCraftingHandler craftingHandler = GameTestCraftingHandler.getInstance();
        craftingHandler.getRequestedInstances().clear();

        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place item exporter
        PartPos exporterPos = PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST);
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));

        // Place empty chests, so the exported item is not present in the network
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Export a craftable item with crafting enabled, which makes the exporter request crafting it
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_ITEMSTACK, ValueObjectTypeItemStack.ValueItemStack.of(GameTestCraftingHandler.CRAFTABLE_ITEM.copy()));
        placeVariableInWriter(helper, helper.getLevel(), exporterPos, TunnelAspects.Write.Item.ITEMSTACK_EXPORT, variableAspect);
        setCraft(exporterPos, TunnelAspects.Write.Item.ITEMSTACK_EXPORT, true);

        helper.runAfterDelay(TICKS_NETWORK_INIT + TICKS_TRANSFER, () -> {
            // Check that crafting was requested
            helper.assertFalse(craftingHandler.getRequestedInstances().isEmpty(), Component.literal("Crafting was not requested"));
            helper.assertContainerEmpty(POS.east().east());

            // Check exporter state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(exporterPos).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Exporter is deactivated"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Item.ITEMSTACK_EXPORT).isEmpty(), Component.literal("Active aspect has errors"));
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceToExporterBooleanAfterSleeping(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place item exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));

        // Fill the target chest, so that the exporter can not move anything, and starts sleeping
        ChestBlockEntity chestOut = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
        for (int slot = 0; slot < chestOut.getContainerSize(); slot++) {
            chestOut.setItem(slot, new ItemStack(Items.STONE, 64));
        }

        // Place empty variable in exporter
        ItemStack variableAspect = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.Item.BOOLEAN_EXPORT, variableAspect);

        int sleepTicks = GeneralConfig.inventoryUnchangedTickCount + GeneralConfig.inventoryUnchangedTickTimeout;
        helper.runAfterDelay(sleepTicks, chestOut::clearContent);

        // Sleeping lasts a number of ticks, however fast ticks run
        helper.runAfterDelay(sleepTicks * 3, () -> {
            helper.assertContainerContains(POS.east().east(), Items.WOOL.white());
            helper.assertContainerEmpty(POS.west());
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToInterfaceToExporterBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place item exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.NORTH, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);
        helper.setBlock(POS.east().north(), Blocks.CHEST);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Item.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in exporter
        ItemStack variableAspectExporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.NORTH), TunnelAspects.Write.Item.BOOLEAN_EXPORT, variableAspectExporter);

        helper.succeedWhen(() -> {
            // Check if items are moved
            helper.assertContainerContains(POS.east().north(), Items.WOOL.white());
            helper.assertContainerContains(POS.east().north(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.east().north(), Items.DIAMOND_PICKAXE);
            helper.assertContainerEmpty(POS.west());
            helper.assertContainerEmpty(POS.east().east());
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToInterfaceItem(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in importer
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_ITEMSTACK, ValueObjectTypeItemStack.ValueItemStack.of(new ItemStack(Items.ACACIA_LEAVES)));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Item.ITEMSTACK_IMPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if items are moved
            ChestBlockEntity chestOut = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
            helper.assertFalse(chestIn.getItem(0).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertTrue(chestIn.getItem(1).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(2).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestOut.getItem(0).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(1).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertContainerContains(POS.west(), Items.WOOL.white());
            helper.assertContainerContains(POS.east().east(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.west(), Items.DIAMOND_PICKAXE);
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToInterfaceBooleanReducedRate(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in importer
        ItemStack variableAspect = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        PartPos posImporter = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);
        placeVariableInWriter(helper, helper.getLevel(), posImporter, TunnelAspects.Write.Item.BOOLEAN_IMPORT, variableAspect);

        // Reduce item transfer rate of importer
        PartHelpers.PartStateHolder partStateHolder = PartHelpers.getPart(posImporter);
        IAspectProperties properties = TunnelAspects.Write.Item.BOOLEAN_IMPORT.getProperties(partStateHolder.getPart(), PartTarget.fromCenter(posImporter), partStateHolder.getState());
        properties.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(1));
        partStateHolder.getState().setAspectProperties(TunnelAspects.Write.Item.BOOLEAN_IMPORT, properties);

        helper.succeedWhen(() -> {
            // Check if items are moved
            helper.assertContainerContains(POS.east().east(), Items.WOOL.white());
            helper.assertContainerContains(POS.east().east(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.east().east(), Items.DIAMOND_PICKAXE);
            helper.assertContainerEmpty(POS.west());
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsNoMoveDisconnectedFakeCable(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        // No cable for interface!

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interface as player
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack itemStack = new ItemStack(PartTypes.INTERFACE_ITEM.getItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, itemStack);
        helper.placeAt(player, itemStack, POS.east().east().east(), Direction.WEST);

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Place hopper above input chest
        helper.setBlock(POS.west().above(), Blocks.HOPPER);

        // Insert items in input hopper
        HopperBlockEntity hopperIn = helper.getBlockEntity(POS.west().above(), HopperBlockEntity.class);
        hopperIn.setItem(0, new ItemStack(Items.WOOL.white()));
        hopperIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        hopperIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in importer
        ItemStack variableAspect = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Item.BOOLEAN_IMPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if items are not moved
            helper.assertContainerContains(POS.west(), Items.WOOL.white());
            helper.assertContainerContains(POS.west(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.west(), Items.DIAMOND_PICKAXE);
            helper.assertContainerEmpty(POS.east().east());
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToFilteredInterfaceBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FILTERING_ITEM, new ItemStack(PartTypes.INTERFACE_FILTERING_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Item.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in filtering interface
        ItemStack variableAspectInterface = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.ItemFilter.BOOLEAN_SET_FILTER, variableAspectInterface);

        helper.succeedWhen(() -> {
            // Check if items are moved
            helper.assertContainerContains(POS.east().east(), Items.WOOL.white());
            helper.assertContainerContains(POS.east().east(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.east().east(), Items.DIAMOND_PICKAXE);
            helper.assertContainerEmpty(POS.west());

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.IMPORTER_ITEM.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)), Direction.WEST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status importer is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Item.BOOLEAN_IMPORT, Component.literal("Active aspect importer is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Item.BOOLEAN_IMPORT).isEmpty(), Component.literal("Active aspect importer has errors"));

            // Check filtering interface state
            IPartStateWriter partStateInterface = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)).getState();
            helper.assertFalse(partStateInterface.isDeactivated(), Component.literal("Filtering interface is deactivated"));
            helper.assertValueEqual(
                    PartTypes.INTERFACE_FILTERING_ITEM.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)), Direction.EAST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status filtering interface is incorrect")
            );
            helper.assertValueEqual(partStateInterface.getActiveAspect(), TunnelAspects.Write.ItemFilter.BOOLEAN_SET_FILTER, Component.literal("Active aspect filtering interface is incorrect"));
            helper.assertTrue(partStateInterface.getErrors(TunnelAspects.Write.ItemFilter.BOOLEAN_SET_FILTER).isEmpty(), Component.literal("Active aspect filtering interface has errors"));
        });
    }

    /**
     * Regression test for CyclopsMC/IntegratedDynamics#1711.
     *
     * A filtering interface caches its network and part network,
     * which are unset while the part is detached from its network,
     * such as in-between a chunk unload and the corresponding network element revalidation.
     * Updating the part in that window used to crash the server with an NPE on the unset part network,
     * which in turn marked the whole network as crashed, even after a server restart.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToFilteredInterfaceDetachedFromNetwork(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place filtering item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FILTERING_ITEM, new ItemStack(PartTypes.INTERFACE_FILTERING_ITEM.getItem()));

        // Place redstone reader, as source of the interface's filter variable
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH,
                org.cyclops.integrateddynamics.core.part.PartTypes.REDSTONE_READER,
                new ItemStack(org.cyclops.integrateddynamics.core.part.PartTypes.REDSTONE_READER.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));

        PartPos importerPos = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);
        PartPos interfacePos = PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST);
        PartPos readerPos = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH);

        // Place empty variable in importer
        placeVariableInWriter(helper, helper.getLevel(), importerPos, TunnelAspects.Write.Item.BOOLEAN_IMPORT, new ItemStack(RegistryEntries.ITEM_VARIABLE));

        // Place an aspect variable in the filtering interface.
        // This must be an aspect variable rather than an empty or value variable,
        // as only its facade resolves itself through the part network.
        // The redstone reader is not powered, so this filter always evaluates to true.
        ItemStack variableFilter = createVariableFromReader(helper.getLevel(), readerPos, Aspects.Read.Redstone.BOOLEAN_LOW);
        placeVariableInWriter(helper, helper.getLevel(), interfacePos, TunnelAspects.Write.ItemFilter.BOOLEAN_SET_FILTER, variableFilter);

        helper.runAfterDelay(TICKS_NETWORK_INIT + TICKS_TRANSFER, () -> {
            // The filter has been applied by now, so the first item has been imported through the interface
            helper.assertContainerContains(POS.east().east(), Items.WOOL.white());

            PartHelpers.PartStateHolder partStateHolder = PartHelpers.getPart(interfacePos);
            PartTypeInterfaceFilteringItem.State partStateInterface = (PartTypeInterfaceFilteringItem.State) partStateHolder.getState();
            INetwork network = NetworkHelpers.getNetworkChecked(interfacePos);
            IPartNetwork partNetwork = NetworkHelpers.getPartNetworkChecked(network);
            PartTarget target = PartTypes.INTERFACE_FILTERING_ITEM.getTarget(interfacePos, partStateInterface);

            // Detach the interface from its network, like onNetworkRemoval does on chunk unload,
            // and mark its filter aspect as requiring an update, like onVariableContentsUpdated does.
            PartTypes.INTERFACE_FILTERING_ITEM.removeTargetFromNetwork(network, partStateInterface);
            partStateInterface.requireAspectUpdate();

            // Updating the part while detached must not throw
            PartTypes.INTERFACE_FILTERING_ITEM.update(network, partNetwork, target, partStateInterface);

            // Re-attach the interface, like afterNetworkReAlive does on revalidation
            PartTypes.INTERFACE_FILTERING_ITEM.addTargetToNetwork(network, target,
                    partStateInterface.getPriority(), partStateInterface.getChannelInterface(), partStateInterface);

            // Insert another item, which must be imported through the re-attached interface
            ChestBlockEntity chestInAfter = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
            chestInAfter.setItem(0, new ItemStack(Items.ACACIA_LEAVES));
        });

        helper.succeedWhen(() -> {
            // Check if items are moved
            helper.assertContainerContains(POS.east().east(), Items.WOOL.white());
            helper.assertContainerContains(POS.east().east(), Items.ACACIA_LEAVES);
            helper.assertContainerEmpty(POS.west());

            // Check filtering interface state
            IPartStateWriter partStateInterface = (IPartStateWriter) PartHelpers.getPart(interfacePos).getState();
            helper.assertFalse(partStateInterface.isDeactivated(), "Filtering interface is deactivated");
            helper.assertTrue(partStateInterface.getErrors(TunnelAspects.Write.ItemFilter.BOOLEAN_SET_FILTER).isEmpty(), "Active aspect filtering interface has errors");
        });
    }

    /**
     * Regression test for CyclopsMC/IntegratedTunnels#407.
     *
     * Changing the target offset of a filtering interface detaches it from its network,
     * and then resets its active filter aspect.
     * That reset used to crash the server with an NPE on the unset network.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToFilteredInterfaceOffset(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place filtering item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FILTERING_ITEM, new ItemStack(PartTypes.INTERFACE_FILTERING_ITEM.getItem()));

        PartPos importerPos = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);
        PartPos interfacePos = PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST);
        applyOffsetEnhancement(helper, interfacePos, 1);

        // Place the importer source, the interface target, and the interface target after offsetting by one along Z
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);
        helper.setBlock(POS.east().east().south(), Blocks.BARREL);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));

        // Place empty variable in importer
        placeVariableInWriter(helper, helper.getLevel(), importerPos, TunnelAspects.Write.Item.BOOLEAN_IMPORT, new ItemStack(RegistryEntries.ITEM_VARIABLE));

        // Place empty variable in filtering interface, which lets all items pass
        placeVariableInWriter(helper, helper.getLevel(), interfacePos, TunnelAspects.Write.ItemFilter.BOOLEAN_SET_FILTER, new ItemStack(RegistryEntries.ITEM_VARIABLE));

        helper.runAfterDelay(TICKS_NETWORK_INIT + TICKS_TRANSFER, () -> {
            // The filter has been applied by now, so the first item has been imported into the original target
            helper.assertContainerContains(POS.east().east(), Items.WOOL.white());

            // Change the target offset while the filter is active, like the offset gui does
            helper.assertTrue(setTargetOffset(interfacePos, new Vec3i(0, 0, 1)), "Setting the offset failed");

            // Insert another item, which must be imported into the offset target
            chestIn.setItem(0, new ItemStack(Items.ACACIA_LEAVES));
        });

        helper.succeedWhen(() -> {
            helper.assertContainerContains(POS.east().east().south(), Items.ACACIA_LEAVES);
            helper.assertContainerEmpty(POS.west());

            // Check filtering interface state
            IPartStateWriter partStateInterface = (IPartStateWriter) PartHelpers.getPart(interfacePos).getState();
            helper.assertFalse(partStateInterface.isDeactivated(), "Filtering interface is deactivated");
            helper.assertValueEqual(partStateInterface.getActiveAspect(), TunnelAspects.Write.ItemFilter.BOOLEAN_SET_FILTER, "Active aspect filtering interface is incorrect");
            helper.assertTrue(partStateInterface.getErrors(TunnelAspects.Write.ItemFilter.BOOLEAN_SET_FILTER).isEmpty(), "Active aspect filtering interface has errors");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToFilteredInterfaceItem(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FILTERING_ITEM, new ItemStack(PartTypes.INTERFACE_FILTERING_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Item.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in filtering interface
        ItemStack variableAspectInterface = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_ITEMSTACK, ValueObjectTypeItemStack.ValueItemStack.of(new ItemStack(Items.ACACIA_LEAVES)));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.ItemFilter.ITEMSTACK_SET_FILTER, variableAspectInterface);

        helper.succeedWhen(() -> {
            // Check if items are moved
            ChestBlockEntity chestOut = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
            helper.assertFalse(chestIn.getItem(0).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertTrue(chestIn.getItem(1).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(2).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestOut.getItem(0).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(1).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertContainerContains(POS.west(), Items.WOOL.white());
            helper.assertContainerContains(POS.east().east(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.west(), Items.DIAMOND_PICKAXE);

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.IMPORTER_ITEM.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)), Direction.WEST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status importer is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Item.BOOLEAN_IMPORT, Component.literal("Active aspect importer is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Item.BOOLEAN_IMPORT).isEmpty(), Component.literal("Active aspect importer has errors"));

            // Check filtering interface state
            IPartStateWriter partStateInterface = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)).getState();
            helper.assertFalse(partStateInterface.isDeactivated(), Component.literal("Filtering interface is deactivated"));
            helper.assertValueEqual(
                    PartTypes.INTERFACE_FILTERING_ITEM.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)), Direction.EAST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status filtering interface is incorrect")
            );
            helper.assertValueEqual(partStateInterface.getActiveAspect(), TunnelAspects.Write.ItemFilter.ITEMSTACK_SET_FILTER, Component.literal("Active aspect filtering interface is incorrect"));
            helper.assertTrue(partStateInterface.getErrors(TunnelAspects.Write.ItemFilter.ITEMSTACK_SET_FILTER).isEmpty(), Component.literal("Active aspect filtering interface has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToInterfacesRoundRobin(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east().above(), RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east().above().above(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interfaces
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east().above()), Direction.EAST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east().above().above()), Direction.EAST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);
        helper.setBlock(POS.east().east().above(), Blocks.CHEST);
        helper.setBlock(POS.east().east().above().above(), Blocks.CHEST);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white(), 30));

        // Place empty variable in importer
        ItemStack variableAspect = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        PartPos posImporter = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);
        placeVariableInWriter(helper, helper.getLevel(), posImporter, TunnelAspects.Write.Item.BOOLEAN_IMPORT, variableAspect);

        // Reduce item transfer rate of importer
        PartHelpers.PartStateHolder partStateHolder = PartHelpers.getPart(posImporter);
        IAspectProperties properties = TunnelAspects.Write.Item.BOOLEAN_IMPORT.getProperties(partStateHolder.getPart(), PartTarget.fromCenter(posImporter), partStateHolder.getState());
        properties.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(1));
        properties.setValue(TunnelAspectWriteBuilders.PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(true));
        partStateHolder.getState().setAspectProperties(TunnelAspects.Write.Item.BOOLEAN_IMPORT, properties);

        helper.succeedWhen(() -> {
            // Check if items are moved
            ChestBlockEntity chest1 = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
            ChestBlockEntity chest2 = helper.getBlockEntity(POS.east().east().above(), ChestBlockEntity.class);
            ChestBlockEntity chest3 = helper.getBlockEntity(POS.east().east().above().above(), ChestBlockEntity.class);
            helper.assertTrue(chest1.getItem(0).getItem() == Items.WOOL.white(), Component.literal("chest 1 does not contain white wool"));
            helper.assertTrue(chest1.getItem(0).getCount() == 10, Component.literal("chest 1 does not contain 10 white wool"));
            helper.assertTrue(chest2.getItem(0).getItem() == Items.WOOL.white(), Component.literal("chest 2 does not contain white wool"));
            helper.assertTrue(chest2.getItem(0).getCount() == 10, Component.literal("chest 2 does not contain 10 white wool"));
            helper.assertTrue(chest3.getItem(0).getItem() == Items.WOOL.white(), Component.literal("chest 3 does not contain white wool"));
            helper.assertTrue(chest3.getItem(0).getCount() == 10, Component.literal("chest 3 does not contain 10 white wool"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToInterfaceItemList(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in importer
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.LIST, ValueTypeList.ValueList.ofAll(
                ValueObjectTypeItemStack.ValueItemStack.of(new ItemStack(Items.ACACIA_LEAVES)),
                ValueObjectTypeItemStack.ValueItemStack.of(new ItemStack(Items.DIAMOND_PICKAXE))
        ));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Item.LIST_IMPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if items are moved
            ChestBlockEntity chestOut = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
            helper.assertFalse(chestIn.getItem(0).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertTrue(chestIn.getItem(1).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertTrue(chestIn.getItem(2).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestOut.getItem(0).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertFalse(chestOut.getItem(1).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(2).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertContainerContains(POS.west(), Items.WOOL.white());
            helper.assertContainerContains(POS.east().east(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.east().east(), Items.DIAMOND_PICKAXE);
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsImporterToInterfaceItemListBlacklist(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in importer chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in importer
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.LIST, ValueTypeList.ValueList.ofAll(
                ValueObjectTypeItemStack.ValueItemStack.of(new ItemStack(Items.WOOL.white()))
        ));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Item.LIST_IMPORT, variableAspect);

        // Enable blacklist
        PartPos posImporter = PartPos.of(DimPos.of(helper.getLevel(), helper.absolutePos(POS)), Direction.WEST);
        PartHelpers.PartStateHolder partStateHolder = PartHelpers.getPart(posImporter);
        IAspectProperties properties = TunnelAspects.Write.Item.LIST_IMPORT.getProperties(partStateHolder.getPart(), PartTarget.fromCenter(posImporter), partStateHolder.getState());
        properties.setValue(TunnelAspectWriteBuilders.PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(true));
        partStateHolder.getState().setAspectProperties(TunnelAspects.Write.Fluid.LIST_IMPORT, properties);

        helper.succeedWhen(() -> {
            // Check if items are moved
            ChestBlockEntity chestOut = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
            helper.assertFalse(chestIn.getItem(0).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertTrue(chestIn.getItem(1).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertTrue(chestIn.getItem(2).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestOut.getItem(0).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertFalse(chestOut.getItem(1).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(2).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertContainerContains(POS.west(), Items.WOOL.white());
            helper.assertContainerContains(POS.east().east(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.east().east(), Items.DIAMOND_PICKAXE);
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceToExporterPredicateValidSingle(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place item exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in exporter
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.OPERATOR, ValueTypeOperator.ValueOperator.of(new CurriedOperator(
                Operators.RELATIONAL_EQUALS,
                new Variable<>(ValueObjectTypeItemStack.ValueItemStack.of(new ItemStack(Items.WOOL.white())))
        )));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.Item.PREDICATE_EXPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if items are moved
            ChestBlockEntity chestOut = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
            helper.assertTrue(chestIn.getItem(0).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(1).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(2).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestOut.getItem(0).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(1).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(2).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertContainerContains(POS.east().east(), Items.WOOL.white());
            helper.assertContainerContains(POS.west(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.west(), Items.DIAMOND_PICKAXE);
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceToExporterPredicateInvalidMultiple(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place item exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));
        chestIn.setItem(3, new ItemStack(Items.WOOL.white()));

        // Place empty variable in exporter
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.OPERATOR, ValueTypeOperator.ValueOperator.of(new CurriedOperator(
                Operators.RELATIONAL_EQUALS,
                new Variable<>(ValueObjectTypeItemStack.ValueItemStack.of(new ItemStack(Items.WOOL.white())))
        )));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.Item.PREDICATE_EXPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if items are moved
            ChestBlockEntity chestOut = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
            helper.assertFalse(chestIn.getItem(0).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(1).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(2).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(3).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertTrue(chestOut.getItem(0).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(1).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(2).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(3).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestIn.getItem(0).getItem() == Items.WOOL.white(), Component.literal("Incorrect output item type was moved"));
            helper.assertContainerContains(POS.west(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.west(), Items.DIAMOND_PICKAXE);
            helper.assertTrue(chestIn.getItem(3).getItem() == Items.WOOL.white(), Component.literal("Incorrect output item type was moved"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceToExporterPredicateSlotBasedValid(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place item exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));
        chestIn.setItem(3, new ItemStack(Items.WOOL.white()));

        // Place empty variable in exporter
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.OPERATOR, ValueTypeOperator.ValueOperator.of(new CurriedOperator(
                Operators.RELATIONAL_EQUALS,
                new Variable<>(ValueObjectTypeItemStack.ValueItemStack.of(new ItemStack(Items.WOOL.white())))
        )));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.Item.PREDICATE_EXPORT, variableAspect);

        // Enable slot-based
        PartPos posExporter = PartPos.of(DimPos.of(helper.getLevel(), helper.absolutePos(POS.east())), Direction.EAST);
        PartHelpers.PartStateHolder partStateHolder = PartHelpers.getPart(posExporter);
        IAspectProperties properties = TunnelAspects.Write.Item.PREDICATE_EXPORT.getProperties(partStateHolder.getPart(), PartTarget.fromCenter(posExporter), partStateHolder.getState());
        properties.setValue(TunnelAspectWriteBuilders.Item.PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(true));
        partStateHolder.getState().setAspectProperties(TunnelAspects.Write.Item.PREDICATE_EXPORT, properties);

        helper.succeedWhen(() -> {
            // Check if items are moved
            ChestBlockEntity chestOut = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
            helper.assertTrue(chestIn.getItem(0).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(1).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(2).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertTrue(chestIn.getItem(3).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestOut.getItem(0).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(1).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(2).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(0).getItem() == Items.WOOL.white(), Component.literal("Incorrect output item type was moved"));
            helper.assertTrue(chestOut.getItem(0).getCount() == 2, Component.literal("Incorrect output item size was moved"));
            helper.assertContainerContains(POS.west(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.west(), Items.DIAMOND_PICKAXE);
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceToExporterPredicateSlotBasedInvalid(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place item exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));

        // Place chests
        helper.setBlock(POS.west(), Blocks.CHEST);
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Insert items in interface chest
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white(), 2));
        chestIn.setItem(1, new ItemStack(Items.ACACIA_LEAVES));
        chestIn.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));

        // Place empty variable in exporter
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.OPERATOR, ValueTypeOperator.ValueOperator.of(new CurriedOperator(
                Operators.RELATIONAL_EQUALS,
                new Variable<>(ValueObjectTypeItemStack.ValueItemStack.of(new ItemStack(Items.WOOL.white())))
        )));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.Item.PREDICATE_EXPORT, variableAspect);

        // Enable slot-based
        PartPos posExporter = PartPos.of(DimPos.of(helper.getLevel(), helper.absolutePos(POS.east())), Direction.EAST);
        PartHelpers.PartStateHolder partStateHolder = PartHelpers.getPart(posExporter);
        IAspectProperties properties = TunnelAspects.Write.Item.PREDICATE_EXPORT.getProperties(partStateHolder.getPart(), PartTarget.fromCenter(posExporter), partStateHolder.getState());
        properties.setValue(TunnelAspectWriteBuilders.Item.PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(true));
        partStateHolder.getState().setAspectProperties(TunnelAspects.Write.Item.PREDICATE_EXPORT, properties);

        helper.succeedWhen(() -> {
            // Check if items are moved
            ChestBlockEntity chestOut = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
            helper.assertFalse(chestIn.getItem(0).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(1).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertFalse(chestIn.getItem(2).isEmpty(), Component.literal("Incorrect input item was moved"));
            helper.assertTrue(chestOut.getItem(0).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(1).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestOut.getItem(2).isEmpty(), Component.literal("Incorrect output item was moved"));
            helper.assertTrue(chestIn.getItem(0).getItem() == Items.WOOL.white(), Component.literal("Incorrect output item type was moved"));
            helper.assertTrue(chestIn.getItem(0).getCount() == 2, Component.literal("Incorrect output item size was moved"));
            helper.assertContainerContains(POS.west(), Items.ACACIA_LEAVES);
            helper.assertContainerContains(POS.west(), Items.DIAMOND_PICKAXE);
        });
    }

    /**
     * Setup an importer with a false boolean aspect, so that it never imports actively,
     * next to a hopper that tries to push items into it.
     * @return The position of the importer part.
     */
    protected static PartPos setupPassiveImporter(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));

        // Place item interface with a chest to store the network's items in
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        // Place a hopper that pushes items into the importer
        helper.setBlock(POS.west(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
        HopperBlockEntity hopperIn = helper.getBlockEntity(POS.west(), HopperBlockEntity.class);
        hopperIn.setItem(0, new ItemStack(Items.WOOL.white()));

        // Make the importer never import anything by itself
        PartPos posImporter = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);
        placeVariableInWriter(helper, helper.getLevel(), posImporter, TunnelAspects.Write.Item.BOOLEAN_IMPORT,
                createVariableForValue(helper.getLevel(), ValueTypes.BOOLEAN, ValueTypeBoolean.ValueBoolean.of(false)));

        return posImporter;
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsPassiveImporterIgnoreFilter(GameTestHelper helper) {
        PartPos posImporter = setupPassiveImporter(helper);
        setPassiveInteraction(posImporter, TunnelAspects.Write.Item.BOOLEAN_IMPORT, true, true);

        helper.succeedWhen(() -> {
            // Check if the hopper was able to push its items into the network
            helper.assertContainerEmpty(POS.west());
            helper.assertContainerContains(POS.east().east(), Items.WOOL.white());
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsPassiveImporterRespectFilter(GameTestHelper helper) {
        PartPos posImporter = setupPassiveImporter(helper);
        setPassiveInteraction(posImporter, TunnelAspects.Write.Item.BOOLEAN_IMPORT, true, false);

        helper.runAfterDelay(TICKS_PASSIVE_INTERACTION, () -> {
            // Check if the hopper was not able to push its items into the network
            helper.assertContainerContains(POS.west(), Items.WOOL.white());
            helper.assertContainerEmpty(POS.east().east());
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsPassiveImporterDisabled(GameTestHelper helper) {
        PartPos posImporter = setupPassiveImporter(helper);
        setPassiveInteraction(posImporter, TunnelAspects.Write.Item.BOOLEAN_IMPORT, false, true);

        helper.runAfterDelay(TICKS_PASSIVE_INTERACTION, () -> {
            // Check if the hopper was not able to push its items into the network
            helper.assertContainerContains(POS.west(), Items.WOOL.white());
            helper.assertContainerEmpty(POS.east().east());
            helper.succeed();
        });
    }

    /**
     * Setup an exporter with a false boolean aspect, so that it never exports actively,
     * below which a hopper tries to pull items out of it.
     * @return The position of the exporter part.
     */
    protected static PartPos setupPassiveExporter(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS.above(), RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east().above(), RegistryEntries.BLOCK_CABLE.value());

        // Place item interface with a chest holding the network's items
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.above()), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));
        helper.setBlock(POS.west().above(), Blocks.CHEST);
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west().above(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.WOOL.white()));

        // Place item exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east().above()), Direction.DOWN, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));

        // Place a hopper that pulls items out of the exporter
        helper.setBlock(POS.east(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.NORTH));

        // Make the exporter never export anything by itself
        PartPos posExporter = PartPos.of(helper.getLevel(), helper.absolutePos(POS.east().above()), Direction.DOWN);
        placeVariableInWriter(helper, helper.getLevel(), posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT,
                createVariableForValue(helper.getLevel(), ValueTypes.BOOLEAN, ValueTypeBoolean.ValueBoolean.of(false)));

        return posExporter;
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsPassiveExporterIgnoreFilter(GameTestHelper helper) {
        PartPos posExporter = setupPassiveExporter(helper);
        setPassiveInteraction(posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, true, true);

        helper.succeedWhen(() -> {
            // Check if the hopper was able to pull items out of the network
            helper.assertContainerContains(POS.east(), Items.WOOL.white());
            helper.assertContainerEmpty(POS.west().above());
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsPassiveExporterRespectFilter(GameTestHelper helper) {
        PartPos posExporter = setupPassiveExporter(helper);
        setPassiveInteraction(posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, true, false);

        helper.runAfterDelay(TICKS_PASSIVE_INTERACTION, () -> {
            // Check if the hopper was not able to pull items out of the network
            helper.assertContainerEmpty(POS.east());
            helper.assertContainerContains(POS.west().above(), Items.WOOL.white());
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsPassiveExporterDisabled(GameTestHelper helper) {
        PartPos posExporter = setupPassiveExporter(helper);
        setPassiveInteraction(posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, false, true);

        helper.runAfterDelay(TICKS_PASSIVE_INTERACTION, () -> {
            // Check if the hopper was not able to pull items out of the network
            helper.assertContainerEmpty(POS.east());
            helper.assertContainerContains(POS.west().above(), Items.WOOL.white());
            helper.succeed();
        });
    }

    /**
     * Set up an item interface that targets a furnace from above,
     * with an item in the furnace's input slot (only reachable from above)
     * and an item in the furnace's output slot (only reachable from below).
     *
     * The exporter that empties the network into a chest is not placed yet,
     * so that the target side of the interface can first be changed
     * while the interface is already part of a live network.
     *
     * @return The position of the interface part.
     */
    protected static PartPos setupInterfaceTargetSide(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS.above(), RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east().above(), RegistryEntries.BLOCK_CABLE.value());

        // Place furnace below the cable, and fill its input and output slot
        helper.setBlock(POS, Blocks.FURNACE);
        FurnaceBlockEntity furnace = helper.getBlockEntity(POS, FurnaceBlockEntity.class);
        furnace.setItem(SLOT_FURNACE_INPUT, new ItemStack(Items.WOOL.white()));
        furnace.setItem(SLOT_FURNACE_OUTPUT, new ItemStack(Items.DIAMOND));

        // Place item interface, targeting the furnace from above
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.above()), Direction.DOWN, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));

        // Place output chest for the exporter that is placed later
        helper.setBlock(POS.east().east().above(), Blocks.CHEST);

        return PartPos.of(helper.getLevel(), helper.absolutePos(POS.above()), Direction.DOWN);
    }

    /**
     * Place an item exporter that exports everything inside the network into a chest.
     */
    protected static void placeInterfaceTargetSideExporter(GameTestHelper helper) {
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east().above()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east().above()), Direction.EAST),
                TunnelAspects.Write.Item.BOOLEAN_EXPORT, new ItemStack(RegistryEntries.ITEM_VARIABLE));
    }

    /**
     * Check that only the furnace's output slot was exposed to the network.
     */
    protected static void assertInterfaceTargetSideExported(GameTestHelper helper) {
        FurnaceBlockEntity furnace = helper.getBlockEntity(POS, FurnaceBlockEntity.class);
        helper.assertTrue(furnace.getItem(SLOT_FURNACE_INPUT).is(Items.WOOL.white()), "Furnace input slot was exposed to the network");
        helper.assertTrue(furnace.getItem(SLOT_FURNACE_OUTPUT).isEmpty(), "Furnace output slot was not exposed to the network");
        helper.assertContainerContains(POS.east().east().above(), Items.DIAMOND);
    }

    /**
     * An interface must only expose the side of the target block that it is configured with,
     * even if that side is changed after the interface has been added to the network.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceTargetSideExport(GameTestHelper helper) {
        PartPos posInterface = setupInterfaceTargetSide(helper);

        helper.startSequence()
                // Let the interface add itself to the network with its default target side
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> setTargetSide(posInterface, Direction.DOWN))
                // Let the network index catch up with the new target side
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> placeInterfaceTargetSideExporter(helper))
                .thenIdle(TICKS_TRANSFER)
                .thenExecute(() -> assertInterfaceTargetSideExported(helper))
                .thenSucceed();
    }

    /**
     * Just like {@link #testItemsInterfaceTargetSideExport(GameTestHelper)},
     * but with the target side being changed in the same way as the part settings gui does.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceTargetSideExportViaSettings(GameTestHelper helper) {
        PartPos posInterface = setupInterfaceTargetSide(helper);

        helper.startSequence()
                // Let the interface add itself to the network with its default target side
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> setTargetSideViaSettings(posInterface, Direction.DOWN))
                // Let the network index catch up with the new target side
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> placeInterfaceTargetSideExporter(helper))
                .thenIdle(TICKS_TRANSFER)
                .thenExecute(() -> assertInterfaceTargetSideExported(helper))
                .thenSucceed();
    }

    /**
     * An interface must pick up a container that is only placed after the interface joined the network.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceTargetPlacedLater(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item interface, without a container to expose yet
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));
        PartPos posInterface = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);

        // Place item exporter with an output chest, but don't activate it yet
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        helper.startSequence()
                // Let the interface join the network without a container
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> helper.assertFalse(isInterfaceTargetValid(posInterface), "Interface exposed a container before one was placed"))
                .thenExecute(() -> {
                    // Only now place the container that the interface should expose
                    helper.setBlock(POS.west(), Blocks.CHEST);
                    ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
                    chestIn.setItem(0, new ItemStack(Items.WOOL.white()));
                })
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> helper.assertTrue(isInterfaceTargetValid(posInterface), "Interface did not expose the container that was placed later"))
                // Only start exporting once the container is part of the network
                .thenExecute(() -> placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST),
                        TunnelAspects.Write.Item.BOOLEAN_EXPORT, new ItemStack(RegistryEntries.ITEM_VARIABLE)))
                // The exporter can still run before the network observed the container that just
                // joined it, after which it sleeps. That sleep expires on wall-clock time rather
                // than on ticks, so wait for the transfer instead of asserting after fixed ticks.
                .thenWaitUntil(() -> {
                    helper.assertContainerContains(POS.east().east(), Items.WOOL.white());
                    helper.assertContainerEmpty(POS.west());
                })
                .thenSucceed();
    }

    /**
     * An interface must stop exposing its container once that container is removed from the world.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceTargetRemovedLater(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());

        // Place item interface with a container to expose
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));
        helper.setBlock(POS.west(), Blocks.CHEST);
        PartPos posInterface = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);

        helper.startSequence()
                // Let the interface join the network with its container
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> helper.assertTrue(isInterfaceTargetValid(posInterface), "Interface did not expose its container"))
                .thenExecute(() -> helper.setBlock(POS.west(), Blocks.AIR))
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> helper.assertFalse(isInterfaceTargetValid(posInterface), "Interface still exposes its removed container"))
                .thenSucceed();
    }

    /**
     * A capability can appear or disappear at the target position without its block state changing at all,
     * for example when the configuration of a block entity changes.
     * NeoForge requires such changes to be signalled through {@link net.minecraft.world.level.Level#invalidateCapabilities(BlockPos)},
     * so the interface must subscribe to those invalidations and re-check its target on the next neighbour change.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceTargetCapabilityInvalidated(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());

        // Place item interface with a container to expose
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));
        helper.setBlock(POS.west(), Blocks.CHEST);
        PartPos posInterface = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);

        helper.startSequence()
                // Let the interface join the network with its container
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> {
                    helper.assertTrue(isInterfaceTargetValid(posInterface), "Interface did not expose its container");
                    helper.assertFalse(isInterfaceTargetCapabilityInvalidated(posInterface), "Interface did not validate its target capability");
                })
                .thenExecute(() -> {
                    // Signal that the capabilities at the target changed, without touching its block state
                    BlockState blockStateBefore = helper.getLevel().getBlockState(helper.absolutePos(POS.west()));
                    helper.getLevel().invalidateCapabilities(helper.absolutePos(POS.west()));
                    helper.assertValueEqual(helper.getLevel().getBlockState(helper.absolutePos(POS.west())), blockStateBefore,
                            "Block state at the target changed");

                    helper.assertTrue(isInterfaceTargetCapabilityInvalidated(posInterface), "Interface did not observe the invalidation of its target capability");
                })
                // Trigger a neighbour change that is unrelated to the target
                .thenExecute(() -> helper.setBlock(POS.above(), Blocks.STONE))
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> {
                    helper.assertFalse(isInterfaceTargetCapabilityInvalidated(posInterface), "Interface did not re-check its invalidated target capability");
                    helper.assertTrue(isInterfaceTargetValid(posInterface), "Interface stopped exposing its unchanged container");
                })
                .thenSucceed();
    }

    protected static boolean isInterfaceTargetValid(PartPos posInterface) {
        return ((IPartTypeInterfacePositionedAddon.IState<?, ?, ?, ?>) PartHelpers.getPart(posInterface).getState())
                .isValidTargetCapability();
    }

    protected static boolean isInterfaceTargetCapabilityInvalidated(PartPos posInterface) {
        return ((IPartTypeInterfacePositionedAddon.IState<?, ?, ?, ?>) PartHelpers.getPart(posInterface).getState())
                .isTargetCapabilityInvalidated();
    }

    /**
     * Insertions into an interface must also only apply to the configured target side,
     * so coal must end up in the furnace's fuel slot instead of its input slot.
     */
    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceTargetSideImport(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS.above(), RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east().above(), RegistryEntries.BLOCK_CABLE.value());

        // Place empty furnace below the cable
        helper.setBlock(POS, Blocks.FURNACE);

        // Place item interface, targeting the furnace from above
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.above()), Direction.DOWN, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));
        PartPos posInterface = PartPos.of(helper.getLevel(), helper.absolutePos(POS.above()), Direction.DOWN);

        // Place input chest with coal for the importer that is placed later
        helper.setBlock(POS.east().east().above(), Blocks.CHEST);
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.east().east().above(), ChestBlockEntity.class);
        chestIn.setItem(0, new ItemStack(Items.COAL));

        helper.startSequence()
                // Let the interface add itself to the network with its default target side
                .thenIdle(TICKS_NETWORK_INIT)
                .thenExecute(() -> setTargetSide(posInterface, Direction.DOWN))
                .thenExecute(() -> {
                    // Place item importer that imports everything from the chest into the network
                    PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east().above()), Direction.EAST, PartTypes.IMPORTER_ITEM, new ItemStack(PartTypes.IMPORTER_ITEM.getItem()));
                    placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east().above()), Direction.EAST),
                            TunnelAspects.Write.Item.BOOLEAN_IMPORT, new ItemStack(RegistryEntries.ITEM_VARIABLE));
                })
                .thenIdle(TICKS_TRANSFER)
                .thenExecute(() -> {
                    FurnaceBlockEntity furnace = helper.getBlockEntity(POS, FurnaceBlockEntity.class);
                    helper.assertTrue(furnace.getItem(SLOT_FURNACE_INPUT).isEmpty(), "Furnace input slot was exposed to the network");
                    helper.assertTrue(furnace.getItem(SLOT_FURNACE_FUEL).is(Items.COAL), "Furnace fuel slot was not exposed to the network");
                    helper.assertContainerEmpty(POS.east().east().above());
                })
                .thenSucceed();
    }

    private static PartPos placeInterfaceWithCobblestone(GameTestHelper helper, int stacks) {
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ITEM, new ItemStack(PartTypes.INTERFACE_ITEM.getItem()));
        helper.setBlock(POS.west(), Blocks.CHEST);
        ChestBlockEntity chestIn = helper.getBlockEntity(POS.west(), ChestBlockEntity.class);
        for (int i = 0; i < stacks; i++) {
            chestIn.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        }
        return PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);
    }

    private static int simulateNetworkExtraction(PartPos partPos, int amount) {
        IItemNetwork itemNetwork = NetworkHelpers.getNetworkChecked(partPos).getCapability(Capabilities.ItemNetwork.NETWORK).orElseThrow();
        return itemNetwork.getChannel(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL)
                .extract(new ItemStack(Items.COBBLESTONE, amount), ItemMatch.ITEM, true)
                .getCount();
    }

    private static PartPos placeExporterWithRate(GameTestHelper helper, int rate) {
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());
        PartPos posExporter = PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST);
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));
        helper.setBlock(POS.east().east(), Blocks.CHEST);

        PartHelpers.PartStateHolder partStateHolder = PartHelpers.getPart(posExporter);
        IAspectProperties properties = TunnelAspects.Write.Item.BOOLEAN_EXPORT.getProperties(partStateHolder.getPart(), PartTarget.fromCenter(posExporter), partStateHolder.getState());
        properties.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(rate));
        partStateHolder.getState().setAspectProperties(TunnelAspects.Write.Item.BOOLEAN_EXPORT, properties);
        return posExporter;
    }

    /**
     * Activate the exporter, and succeed if the first observed export moved the expected amount.
     * Exporters move at most once per tick, so the first non-empty observation is a single transfer.
     */
    private static void activateExporterAndSucceedWhenFirstExportEquals(GameTestHelper helper, PartPos posInterface, PartPos posExporter,
                                                                         int expected, Runnable onFirstExport) {
        int[] firstExported = { -1 };
        helper.startSequence()
                // Only activate the exporter once the network has indexed the interface contents.
                // An exporter that runs on a network that has not been observed yet falls asleep,
                // and that sleep expires on wall-clock time rather than on ticks.
                .thenWaitUntil(() -> helper.assertTrue(simulateNetworkExtraction(posInterface, 1) > 0, "Network contents were not observed"))
                .thenExecute(() -> placeVariableInWriter(helper, helper.getLevel(), posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, new ItemStack(RegistryEntries.ITEM_VARIABLE)))
                .thenWaitUntil(() -> {
                    if (firstExported[0] < 0) {
                        ChestBlockEntity chestOut = helper.getBlockEntity(POS.east().east(), ChestBlockEntity.class);
                        int exported = chestOut.countItem(Items.COBBLESTONE);
                        if (exported > 0) {
                            firstExported[0] = exported;
                            onFirstExport.run();
                        }
                    }
                    helper.assertTrue(firstExported[0] >= 0, "Nothing was exported");
                    helper.assertValueEqual(firstExported[0], expected, "Amount exported in a single transfer");
                })
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsNetworkRateLimitDefault(GameTestHelper helper) {
        PartPos posInterface = placeInterfaceWithCobblestone(helper, 4);

        helper.succeedWhen(() -> helper.assertValueEqual(simulateNetworkExtraction(posInterface, 256), 64, "Extracted amount"));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsNetworkRateLimitConfigured(GameTestHelper helper) {
        PartPos posInterface = placeInterfaceWithCobblestone(helper, 4);

        helper.succeedWhen(() -> {
            // Restore the config within the same tick, so concurrent tests are not affected
            int originalRateLimit = GeneralConfig.itemRateLimit;
            GeneralConfig.itemRateLimit = 128;
            int extracted;
            try {
                extracted = simulateNetworkExtraction(posInterface, 256);
            } finally {
                GeneralConfig.itemRateLimit = originalRateLimit;
            }
            helper.assertValueEqual(extracted, 128, "Extracted amount");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsInterfaceToExporterRateLimitDefault(GameTestHelper helper) {
        PartPos posInterface = placeInterfaceWithCobblestone(helper, 4);
        PartPos posExporter = placeExporterWithRate(helper, 256);

        activateExporterAndSucceedWhenFirstExportEquals(helper, posInterface, posExporter, 64, () -> {});
    }

    @GameTest(template = TEMPLATE_EMPTY, environment = Reference.MOD_ID + ":config_itemratelimit_1", timeoutTicks = TIMEOUT)
    public void testItemsInterfaceToExporterRateLimitConfigured(GameTestHelper helper) {
        // Temporarily modify config for this test
        int originalRateLimit = GeneralConfig.itemRateLimit;
        GeneralConfig.itemRateLimit = 256;

        PartPos posInterface = placeInterfaceWithCobblestone(helper, 4);
        PartPos posExporter = placeExporterWithRate(helper, 256);

        // Restore original config once the first transfer happened
        activateExporterAndSucceedWhenFirstExportEquals(helper, posInterface, posExporter, 256, () -> GeneralConfig.itemRateLimit = originalRateLimit);
    }

    private static PartPos placeExporterWithRateVariable(GameTestHelper helper, int rate) {
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        PartPos posExporter = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.EAST);
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.EAST, PartTypes.EXPORTER_ITEM, new ItemStack(PartTypes.EXPORTER_ITEM.getItem()));
        placeVariableInWriter(helper, helper.getLevel(), posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, new ItemStack(RegistryEntries.ITEM_VARIABLE));
        setAspectPropertyVariable(posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, TunnelAspectWriteBuilders.Item.PROP_RATE,
                createVariableForValue(helper.getLevel(), ValueTypes.INTEGER, ValueTypeInteger.ValueInteger.of(rate)));
        return posExporter;
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsExporterRateVariableAboveRateLimit(GameTestHelper helper) {
        PartPos posExporter = placeExporterWithRateVariable(helper, 65);

        helper.succeedWhen(() -> {
            Component error = getAspectPropertyVariableError(posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, TunnelAspectWriteBuilders.Item.PROP_RATE);
            helper.assertTrue(error != null, "Rate variable has no error");
            helper.assertValueEqual(error, Component.translatable("gui.integrateddynamics.aspectsettings.slot.message.invalidvalue"), "Rate variable error");
            // The default rate is used instead
            helper.assertValueEqual(
                    getEffectiveAspectProperty(posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, TunnelAspectWriteBuilders.Item.PROP_RATE).getRawValue(),
                    64,
                    "Effective rate");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testItemsExporterRateVariableWithinRateLimit(GameTestHelper helper) {
        PartPos posExporter = placeExporterWithRateVariable(helper, 32);

        helper.succeedWhen(() -> {
            helper.assertValueEqual(
                    getEffectiveAspectProperty(posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, TunnelAspectWriteBuilders.Item.PROP_RATE).getRawValue(),
                    32,
                    "Effective rate");
            helper.assertTrue(
                    getAspectPropertyVariableError(posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, TunnelAspectWriteBuilders.Item.PROP_RATE) == null,
                    "Rate variable has an error");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, environment = Reference.MOD_ID + ":config_itemratelimit_2", timeoutTicks = TIMEOUT)
    public void testItemsExporterRateVariableConfiguredRateLimit(GameTestHelper helper) {
        // Temporarily modify config for this test
        int originalRateLimit = GeneralConfig.itemRateLimit;
        GeneralConfig.itemRateLimit = 128;

        PartPos posExporter = placeExporterWithRateVariable(helper, 128);

        helper.succeedWhen(() -> {
            helper.assertValueEqual(
                    getEffectiveAspectProperty(posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, TunnelAspectWriteBuilders.Item.PROP_RATE).getRawValue(),
                    128,
                    "Effective rate");
            helper.assertTrue(
                    getAspectPropertyVariableError(posExporter, TunnelAspects.Write.Item.BOOLEAN_EXPORT, TunnelAspectWriteBuilders.Item.PROP_RATE) == null,
                    "Rate variable has an error");

            // Restore original config
            GeneralConfig.itemRateLimit = originalRateLimit;
        });
    }

}
