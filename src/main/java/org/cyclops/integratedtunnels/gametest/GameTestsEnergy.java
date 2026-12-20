package org.cyclops.integratedtunnels.gametest;

import com.google.common.collect.Sets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.cyclops.cyclopscore.gametest.GameTest;
import org.cyclops.integrateddynamics.RegistryEntries;
import org.cyclops.integrateddynamics.api.part.PartPos;
import org.cyclops.integrateddynamics.api.part.write.IPartStateWriter;
import org.cyclops.integrateddynamics.blockentity.BlockEntityEnergyBattery;
import org.cyclops.integrateddynamics.core.block.IgnoredBlockStatus;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypeBoolean;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypeLong;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypes;
import org.cyclops.integrateddynamics.core.helper.NetworkHelpers;
import org.cyclops.integrateddynamics.core.helper.PartHelpers;
import org.cyclops.integratedtunnels.Reference;
import org.cyclops.integratedtunnels.part.PartTypes;
import org.cyclops.integratedtunnels.part.aspect.TunnelAspects;

import java.util.Set;

import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.createVariableForValue;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.placeVariableInWriter;

public class GameTestsEnergy {

    public static final String TEMPLATE_EMPTY = Reference.MOD_ID + ":empty10";
    public static final int TIMEOUT = 2000;
    public static final BlockPos POS = BlockPos.ZERO.offset(2, 0, 2);

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergyImporterToInterfaceBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place energy importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ENERGY, new ItemStack(PartTypes.IMPORTER_ENERGY.getItem()));

        // Place energy interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ENERGY, new ItemStack(PartTypes.INTERFACE_ENERGY.getItem()));

        // Place batteries
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());

        // Insert energy in interface battery
        BlockEntityEnergyBattery batteryIn = helper.getBlockEntity(POS.west(), BlockEntityEnergyBattery.class);
        batteryIn.setEnergyStored(10_000);

        // Place empty variable in importer
        ItemStack variableAspect = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Energy.BOOLEAN_IMPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if energy is moved
            BlockEntityEnergyBattery batteryOut = helper.getBlockEntity(POS.east().east(), BlockEntityEnergyBattery.class);
            helper.assertValueEqual(batteryOut.getEnergyStored(), 10_000, Component.literal("Battery out does not contain energy"));
            helper.assertValueEqual(batteryIn.getEnergyStored(), 0, Component.literal("Battery in was not drained"));

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.IMPORTER_ENERGY.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)), Direction.WEST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Energy.BOOLEAN_IMPORT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Energy.BOOLEAN_IMPORT).isEmpty(), Component.literal("Active aspect has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergyInterfaceToExporterBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place energy interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_ENERGY, new ItemStack(PartTypes.INTERFACE_ENERGY.getItem()));

        // Place energy exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_ENERGY, new ItemStack(PartTypes.EXPORTER_ENERGY.getItem()));

        // Place batteries
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());

        // Insert energy in interface battery
        BlockEntityEnergyBattery batteryIn = helper.getBlockEntity(POS.west(), BlockEntityEnergyBattery.class);
        batteryIn.setEnergyStored(10_000);

        // Place empty variable in exporter
        ItemStack variableAspect = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.Energy.BOOLEAN_EXPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if energy is moved
            BlockEntityEnergyBattery batteryOut = helper.getBlockEntity(POS.east().east(), BlockEntityEnergyBattery.class);
            helper.assertValueEqual(batteryOut.getEnergyStored(), 10_000, Component.literal("Battery out does not contain energy"));
            helper.assertValueEqual(batteryIn.getEnergyStored(), 0, Component.literal("Battery in was not drained"));

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Exporter is deactivated"));
            helper.assertValueEqual(
                    PartTypes.EXPORTER_ENERGY.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)), Direction.EAST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Energy.BOOLEAN_EXPORT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Energy.BOOLEAN_EXPORT).isEmpty(), Component.literal("Active aspect has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergyImporterToInterfaceToExporterBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ENERGY, new ItemStack(PartTypes.IMPORTER_ENERGY.getItem()));

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ENERGY, new ItemStack(PartTypes.INTERFACE_ENERGY.getItem()));

        // Place item exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.NORTH, PartTypes.EXPORTER_ENERGY, new ItemStack(PartTypes.EXPORTER_ENERGY.getItem()));

        // Place batteries
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        helper.setBlock(POS.east().north(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());

        // Insert energy in interface battery
        BlockEntityEnergyBattery batteryIn = helper.getBlockEntity(POS.west(), BlockEntityEnergyBattery.class);
        batteryIn.setEnergyStored(10_000);

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Energy.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in exporter
        ItemStack variableAspectExporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.NORTH), TunnelAspects.Write.Energy.BOOLEAN_EXPORT, variableAspectExporter);

        helper.succeedWhen(() -> {
            // Check if energy is moved
            BlockEntityEnergyBattery batteryInterface = helper.getBlockEntity(POS.east().east(), BlockEntityEnergyBattery.class);
            BlockEntityEnergyBattery batteryOut = helper.getBlockEntity(POS.east().north(), BlockEntityEnergyBattery.class);
            helper.assertValueEqual(batteryInterface.getEnergyStored(), 0, Component.literal("Battery interface was not drained"));
            helper.assertValueEqual(batteryOut.getEnergyStored(), 10_000, Component.literal("Battery out does not contain energy"));
            helper.assertValueEqual(batteryIn.getEnergyStored(), 0, Component.literal("Battery in was not drained"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergyImporterToInterfaceLong(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place item importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ENERGY, new ItemStack(PartTypes.IMPORTER_ENERGY.getItem()));

        // Place item interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_ENERGY, new ItemStack(PartTypes.INTERFACE_ENERGY.getItem()));

        // Place batteries
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());

        // Insert energy in importer battery
        BlockEntityEnergyBattery batteryIn = helper.getBlockEntity(POS.west(), BlockEntityEnergyBattery.class);
        batteryIn.setEnergyStored(10_000);

        // Place empty variable in importer
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.LONG, ValueTypeLong.ValueLong.of(10));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Energy.LONG_IMPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if energy is moved
            BlockEntityEnergyBattery batteryOut = helper.getBlockEntity(POS.east().east(), BlockEntityEnergyBattery.class);
            helper.assertValueEqual(batteryOut.getEnergyStored(), 10_000, Component.literal("Battery out does not contain energy"));
            helper.assertValueEqual(batteryIn.getEnergyStored(), 0, Component.literal("Battery in was not drained"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergysImporterToFilteredInterfaceBooleanTrue(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place energy importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ENERGY, new ItemStack(PartTypes.IMPORTER_ENERGY.getItem()));

        // Place energy interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FILTERING_ENERGY, new ItemStack(PartTypes.INTERFACE_FILTERING_ENERGY.getItem()));

        // Place batteries
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());

        // Insert energy in interface battery
        BlockEntityEnergyBattery batteryIn = helper.getBlockEntity(POS.west(), BlockEntityEnergyBattery.class);
        batteryIn.setEnergyStored(10_000);

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Energy.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in filtering interface
        ItemStack variableAspectInterface = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.EnergyFilter.BOOLEAN_SET_FILTER, variableAspectInterface);

        helper.succeedWhen(() -> {
            // Check if energy is moved
            BlockEntityEnergyBattery batteryOut = helper.getBlockEntity(POS.east().east(), BlockEntityEnergyBattery.class);
            helper.assertValueEqual(batteryOut.getEnergyStored(), 10_000, Component.literal("Battery out does not contain energy"));
            helper.assertValueEqual(batteryIn.getEnergyStored(), 0, Component.literal("Battery in was not drained"));

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.IMPORTER_ENERGY.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)), Direction.WEST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status importer is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Energy.BOOLEAN_IMPORT, Component.literal("Active aspect importer is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Energy.BOOLEAN_IMPORT).isEmpty(), Component.literal("Active aspect importer has errors"));

            // Check filtering interface state
            IPartStateWriter partStateInterface = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)).getState();
            helper.assertFalse(partStateInterface.isDeactivated(), Component.literal("Filtering interface is deactivated"));
            helper.assertValueEqual(
                    PartTypes.INTERFACE_FILTERING_ENERGY.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)), Direction.EAST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status filtering interface is incorrect")
            );
            helper.assertValueEqual(partStateInterface.getActiveAspect(), TunnelAspects.Write.EnergyFilter.BOOLEAN_SET_FILTER, Component.literal("Active aspect filtering interface is incorrect"));
            helper.assertTrue(partStateInterface.getErrors(TunnelAspects.Write.EnergyFilter.BOOLEAN_SET_FILTER).isEmpty(), Component.literal("Active aspect filtering interface has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergysImporterToFilteredInterfaceBooleanFalse(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place energy importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_ENERGY, new ItemStack(PartTypes.IMPORTER_ENERGY.getItem()));

        // Place energy interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FILTERING_ENERGY, new ItemStack(PartTypes.INTERFACE_FILTERING_ENERGY.getItem()));

        // Place batteries
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_ENERGY_BATTERY.get());

        // Insert energy in interface battery
        BlockEntityEnergyBattery batteryIn = helper.getBlockEntity(POS.west(), BlockEntityEnergyBattery.class);
        batteryIn.setEnergyStored(10_000);

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Energy.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in filtering interface
        ItemStack variableAspectInterface = createVariableForValue(helper.getLevel(), ValueTypes.BOOLEAN, ValueTypeBoolean.ValueBoolean.of(false));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.EnergyFilter.BOOLEAN_SET_FILTER, variableAspectInterface);

        helper.succeedWhen(() -> {
            // Check if energy is not moved
            BlockEntityEnergyBattery batteryOut = helper.getBlockEntity(POS.east().east(), BlockEntityEnergyBattery.class);
            helper.assertValueEqual(batteryOut.getEnergyStored(), 0, Component.literal("Battery out contains energy"));
            helper.assertValueEqual(batteryIn.getEnergyStored(), 10_000, Component.literal("Battery in was drained"));

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.IMPORTER_ENERGY.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)), Direction.WEST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status importer is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Energy.BOOLEAN_IMPORT, Component.literal("Active aspect importer is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Energy.BOOLEAN_IMPORT).isEmpty(), Component.literal("Active aspect importer has errors"));

            // Check filtering interface state
            IPartStateWriter partStateInterface = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)).getState();
            helper.assertFalse(partStateInterface.isDeactivated(), Component.literal("Filtering interface is deactivated"));
            helper.assertValueEqual(
                    PartTypes.INTERFACE_FILTERING_ENERGY.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)), Direction.EAST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status filtering interface is incorrect")
            );
            helper.assertValueEqual(partStateInterface.getActiveAspect(), TunnelAspects.Write.EnergyFilter.BOOLEAN_SET_FILTER, Component.literal("Active aspect filtering interface is incorrect"));
            helper.assertTrue(partStateInterface.getErrors(TunnelAspects.Write.EnergyFilter.BOOLEAN_SET_FILTER).isEmpty(), Component.literal("Active aspect filtering interface has errors"));
        });
    }

    // A battery that is connected to a network adds its own position to it,
    // so an interface of that same network must not add the battery a second time.
    private static final BlockPos BATTERY = POS.east();
    private static final BlockPos INTERFACE = BATTERY.south();

    private static void placeCablesAroundBattery(GameTestHelper helper) {
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.south(), RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(INTERFACE, RegistryEntries.BLOCK_CABLE.value());
    }

    private static Set<PartPos> energyPositions(GameTestHelper helper, BlockPos cablePos) {
        return NetworkHelpers.getNetwork(helper.getLevel(), helper.absolutePos(cablePos), null)
                .map(network -> (Set<PartPos>) Sets.newHashSet(NetworkHelpers.getEnergyNetworkChecked(network).getPositions()))
                .orElse(Set.of());
    }

    private static PartPos batteryPos(GameTestHelper helper) {
        return PartPos.of(helper.getLevel(), helper.absolutePos(BATTERY), null);
    }

    private static PartPos interfaceTargetPos(GameTestHelper helper) {
        return PartPos.of(helper.getLevel(), helper.absolutePos(BATTERY), Direction.SOUTH);
    }

    private static void assertOnlyBatteryPositioned(GameTestHelper helper, BlockPos cablePos) {
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(energyPositions(helper, cablePos).contains(batteryPos(helper)), "Battery is not in the network"))
                .thenIdle(20)
                .thenExecute(() -> helper.assertValueEqual(energyPositions(helper, cablePos), Set.of(batteryPos(helper)), "Energy network positions are incorrect"))
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergyInterfaceSkipsBatteryInSameNetwork(GameTestHelper helper) {
        placeCablesAroundBattery(helper);
        helper.setBlock(BATTERY, RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(INTERFACE), Direction.NORTH, PartTypes.INTERFACE_ENERGY, new ItemStack(PartTypes.INTERFACE_ENERGY.getItem()));
        assertOnlyBatteryPositioned(helper, POS);
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergyFilteringInterfaceSkipsBatteryInSameNetwork(GameTestHelper helper) {
        placeCablesAroundBattery(helper);
        helper.setBlock(BATTERY, RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(INTERFACE), Direction.NORTH, PartTypes.INTERFACE_FILTERING_ENERGY, new ItemStack(PartTypes.INTERFACE_FILTERING_ENERGY.getItem()));
        // A filtering interface only adds its target once it has a filter
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(INTERFACE), Direction.NORTH), TunnelAspects.Write.EnergyFilter.BOOLEAN_SET_FILTER, new ItemStack(RegistryEntries.ITEM_VARIABLE));
        assertOnlyBatteryPositioned(helper, POS);
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergyInterfaceSkipsBatteryPlacedLater(GameTestHelper helper) {
        placeCablesAroundBattery(helper);
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(INTERFACE), Direction.NORTH, PartTypes.INTERFACE_ENERGY, new ItemStack(PartTypes.INTERFACE_ENERGY.getItem()));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(NetworkHelpers.getNetwork(helper.getLevel(), helper.absolutePos(POS), null).isPresent(), "No network"))
                .thenExecute(() -> helper.setBlock(BATTERY, RegistryEntries.BLOCK_ENERGY_BATTERY.get()))
                .thenWaitUntil(() -> helper.assertTrue(energyPositions(helper, POS).contains(batteryPos(helper)), "Battery is not in the network"))
                .thenIdle(20)
                .thenExecute(() -> helper.assertValueEqual(energyPositions(helper, POS), Set.of(batteryPos(helper)), "Energy network positions are incorrect"))
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergyInterfaceOnBatteryAfterNetworkSplitAndMerge(GameTestHelper helper) {
        placeCablesAroundBattery(helper);
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(INTERFACE), Direction.NORTH, PartTypes.INTERFACE_ENERGY, new ItemStack(PartTypes.INTERFACE_ENERGY.getItem()));
        // Placed after the interface, so that the interface's cable does not connect to the battery
        helper.setBlock(BATTERY, RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(energyPositions(helper, POS), Set.of(batteryPos(helper)), "Energy network positions are incorrect"))
                .thenExecute(() -> helper.setBlock(POS.south(), Blocks.AIR))
                .thenWaitUntil(() -> {
                    // Once split, the interface is the only way for its network to reach the battery
                    helper.assertValueEqual(energyPositions(helper, POS), Set.of(batteryPos(helper)), "Battery network positions are incorrect");
                    helper.assertValueEqual(energyPositions(helper, INTERFACE), Set.of(interfaceTargetPos(helper)), "Interface network positions are incorrect");
                })
                .thenExecute(() -> helper.setBlock(POS.south(), RegistryEntries.BLOCK_CABLE.value()))
                .thenWaitUntil(() -> helper.assertValueEqual(energyPositions(helper, INTERFACE), Set.of(batteryPos(helper)), "Merged network positions are incorrect"))
                .thenIdle(20)
                .thenExecute(() -> helper.assertValueEqual(energyPositions(helper, INTERFACE), Set.of(batteryPos(helper)), "Merged network positions are incorrect"))
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testEnergyInterfacePlacedOnCableFaceOfBattery(GameTestHelper helper) {
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(BATTERY, RegistryEntries.BLOCK_ENERGY_BATTERY.get());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(energyPositions(helper, POS).contains(batteryPos(helper)), "Battery is not in the network"))
                .thenExecute(() -> {
                    // Clicking the cable keeps it connected to the battery, unlike clicking the battery itself
                    ItemStack itemStack = new ItemStack(PartTypes.INTERFACE_ENERGY.getItem());
                    FakePlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
                    player.setItemInHand(InteractionHand.MAIN_HAND, itemStack);
                    BlockPos cablePos = helper.absolutePos(POS);
                    Vec3 hit = Vec3.atCenterOf(cablePos).relative(Direction.EAST, 0.5);
                    itemStack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, Direction.EAST, cablePos, false)));
                    helper.assertTrue(PartHelpers.getPart(PartPos.of(helper.getLevel(), cablePos, Direction.EAST)) != null, "Interface was not placed");
                })
                .thenIdle(20)
                .thenExecute(() -> helper.assertValueEqual(energyPositions(helper, POS).size(), 1, "Energy network positions are incorrect"))
                .thenSucceed();
    }

}
