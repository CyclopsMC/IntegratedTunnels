package org.cyclops.integratedtunnels.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.cyclops.cyclopscore.datastructure.DimPos;
import org.cyclops.cyclopscore.gametest.GameTest;
import org.cyclops.integrateddynamics.RegistryEntries;
import org.cyclops.integrateddynamics.api.part.PartPos;
import org.cyclops.integrateddynamics.api.part.PartTarget;
import org.cyclops.integrateddynamics.api.part.aspect.property.IAspectProperties;
import org.cyclops.integrateddynamics.api.part.write.IPartStateWriter;
import org.cyclops.integrateddynamics.blockentity.BlockEntityDryingBasin;
import org.cyclops.integrateddynamics.core.block.IgnoredBlockStatus;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueObjectTypeFluidStack;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypeBoolean;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypeList;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypes;
import org.cyclops.integrateddynamics.core.helper.PartHelpers;
import org.cyclops.integratedtunnels.Reference;
import org.cyclops.integratedtunnels.part.PartTypes;
import org.cyclops.integratedtunnels.part.aspect.TunnelAspectWriteBuilders;
import org.cyclops.integratedtunnels.part.aspect.TunnelAspects;

import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.createVariableForValue;
import static org.cyclops.integrateddynamics.gametest.GameTestHelpersIntegratedDynamics.placeVariableInWriter;
import static org.cyclops.integratedtunnels.gametest.GameTestHelpersIntegratedTunnels.setPassiveInteraction;

public class GameTestsFluids {

    public static final String TEMPLATE_EMPTY = Reference.MOD_ID + ":empty10";
    public static final int TIMEOUT = 2000;
    public static final int TICKS_PASSIVE_INTERACTION = 100;
    public static final BlockPos POS = BlockPos.ZERO.offset(2, 0, 2);

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidImporterToInterfaceBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluid in importer basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspect = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, Component.literal("Basin out does not contain fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, Component.literal("Basin in was not drained"));

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.IMPORTER_FLUID.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)), Direction.WEST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Fluid.BOOLEAN_IMPORT).isEmpty(), Component.literal("Active aspect has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidInterfaceToExporterBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place fluid exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_FLUID, new ItemStack(PartTypes.EXPORTER_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert items in interface chest
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in exporter
        ItemStack variableAspect = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.Fluid.BOOLEAN_EXPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, Component.literal("Basin out does not contain fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, Component.literal("Basin in was not drained"));

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Exporter is deactivated"));
            helper.assertValueEqual(
                    PartTypes.EXPORTER_FLUID.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)), Direction.EAST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Fluid.BOOLEAN_EXPORT, Component.literal("Active aspect is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Fluid.BOOLEAN_EXPORT).isEmpty(), Component.literal("Active aspect has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidImporterToInterfaceToExporterBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place fluid exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.NORTH, PartTypes.EXPORTER_FLUID, new ItemStack(PartTypes.EXPORTER_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().north(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in interface basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in exporter
        ItemStack variableAspectExporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.NORTH), TunnelAspects.Write.Fluid.BOOLEAN_EXPORT, variableAspectExporter);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinInterface = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().north(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinInterface.getTank().getFluidAmount(), 0, Component.literal("Basin interface was not drained"));
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, Component.literal("Basin out does not contain fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, Component.literal("Basin in was not drained"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidImporterToInterfaceToExporterBooleanCauldron(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place fluid exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.NORTH, PartTypes.EXPORTER_FLUID, new ItemStack(PartTypes.EXPORTER_FLUID.getItem()));

        // Place cauldrons
        helper.setBlock(POS.west(), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL));
        helper.setBlock(POS.east().east(), Blocks.CAULDRON);
        helper.setBlock(POS.east().north(), Blocks.CAULDRON);

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in exporter
        ItemStack variableAspectExporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.NORTH), TunnelAspects.Write.Fluid.BOOLEAN_EXPORT, variableAspectExporter);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            helper.assertBlockPresent(Blocks.CAULDRON, POS.west());
            helper.assertBlockPresent(Blocks.CAULDRON, POS.east().east());
            helper.assertBlockPresent(Blocks.WATER_CAULDRON, POS.east().north());
            helper.assertBlockProperty(POS.east().north(), LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL);
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsImporterToInterfaceFluidCorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in importer basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_FLUIDSTACK, ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.WATER, 100)));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.FLUIDSTACK_IMPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, Component.literal("Basin out does not contain fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, Component.literal("Basin in was not drained"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsImporterToInterfaceFluidIncorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in importer basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_FLUIDSTACK, ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.LAVA, 100)));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.FLUIDSTACK_IMPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if fluid is not moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 0, Component.literal("Basin out was filled"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 1_000, Component.literal("Basin in was drained"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsImporterToFilteredInterfaceBoolean(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FILTERING_FLUID, new ItemStack(PartTypes.INTERFACE_FILTERING_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in importer basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in filtering interface
        ItemStack variableAspectInterface = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.FluidFilter.BOOLEAN_SET_FILTER, variableAspectInterface);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, Component.literal("Basin out does not contain fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, Component.literal("Basin in was not drained"));

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.IMPORTER_FLUID.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)), Direction.WEST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status importer is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT, Component.literal("Active aspect importer is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Fluid.BOOLEAN_IMPORT).isEmpty(), Component.literal("Active aspect importer has errors"));

            // Check filtering interface state
            IPartStateWriter partStateInterface = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)).getState();
            helper.assertFalse(partStateInterface.isDeactivated(), Component.literal("Filtering interface is deactivated"));
            helper.assertValueEqual(
                    PartTypes.INTERFACE_FILTERING_FLUID.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)), Direction.EAST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status filtering interface is incorrect")
            );
            helper.assertValueEqual(partStateInterface.getActiveAspect(), TunnelAspects.Write.FluidFilter.BOOLEAN_SET_FILTER, Component.literal("Active aspect filtering interface is incorrect"));
            helper.assertTrue(partStateInterface.getErrors(TunnelAspects.Write.FluidFilter.BOOLEAN_SET_FILTER).isEmpty(), Component.literal("Active aspect filtering interface has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsImporterToFilteredInterfaceFluidCorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FILTERING_FLUID, new ItemStack(PartTypes.INTERFACE_FILTERING_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in importer basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in filtering interface
        ItemStack variableAspectInterface = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_FLUIDSTACK, ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.WATER, 100)));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.FluidFilter.FLUIDSTACK_SET_FILTER, variableAspectInterface);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, Component.literal("Basin out does not contain fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, Component.literal("Basin in was not drained"));

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.IMPORTER_FLUID.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)), Direction.WEST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status importer is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT, Component.literal("Active aspect importer is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Fluid.BOOLEAN_IMPORT).isEmpty(), Component.literal("Active aspect importer has errors"));

            // Check filtering interface state
            IPartStateWriter partStateInterface = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)).getState();
            helper.assertFalse(partStateInterface.isDeactivated(), Component.literal("Filtering interface is deactivated"));
            helper.assertValueEqual(
                    PartTypes.INTERFACE_FILTERING_FLUID.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)), Direction.EAST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status filtering interface is incorrect")
            );
            helper.assertValueEqual(partStateInterface.getActiveAspect(), TunnelAspects.Write.FluidFilter.FLUIDSTACK_SET_FILTER, Component.literal("Active aspect filtering interface is incorrect"));
            helper.assertTrue(partStateInterface.getErrors(TunnelAspects.Write.FluidFilter.FLUIDSTACK_SET_FILTER).isEmpty(), Component.literal("Active aspect filtering interface has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsImporterToFilteredInterfaceFluidIncorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FILTERING_FLUID, new ItemStack(PartTypes.INTERFACE_FILTERING_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in importer basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspectImporter = new ItemStack(RegistryEntries.ITEM_VARIABLE);
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT, variableAspectImporter);

        // Place empty variable in filtering interface
        ItemStack variableAspectInterface = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_FLUIDSTACK, ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.LAVA, 100)));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.FluidFilter.FLUIDSTACK_SET_FILTER, variableAspectInterface);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 0, Component.literal("Basin out contains fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 1_000, Component.literal("Basin in was drained"));

            // Check importer state
            IPartStateWriter partStateWriter = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)).getState();
            helper.assertFalse(partStateWriter.isDeactivated(), Component.literal("Importer is deactivated"));
            helper.assertValueEqual(
                    PartTypes.IMPORTER_FLUID.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST)), Direction.WEST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status importer is incorrect")
            );
            helper.assertValueEqual(partStateWriter.getActiveAspect(), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT, Component.literal("Active aspect importer is incorrect"));
            helper.assertTrue(partStateWriter.getErrors(TunnelAspects.Write.Fluid.BOOLEAN_IMPORT).isEmpty(), Component.literal("Active aspect importer has errors"));

            // Check filtering interface state
            IPartStateWriter partStateInterface = (IPartStateWriter) PartHelpers.getPart(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)).getState();
            helper.assertFalse(partStateInterface.isDeactivated(), Component.literal("Filtering interface is deactivated"));
            helper.assertValueEqual(
                    PartTypes.INTERFACE_FILTERING_FLUID.getBlockState(PartHelpers.getPartContainerChecked(PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST)), Direction.EAST).getValue(IgnoredBlockStatus.STATUS),
                    IgnoredBlockStatus.Status.ACTIVE,
                    Component.literal("Block status filtering interface is incorrect")
            );
            helper.assertValueEqual(partStateInterface.getActiveAspect(), TunnelAspects.Write.FluidFilter.FLUIDSTACK_SET_FILTER, Component.literal("Active aspect filtering interface is incorrect"));
            helper.assertTrue(partStateInterface.getErrors(TunnelAspects.Write.FluidFilter.FLUIDSTACK_SET_FILTER).isEmpty(), Component.literal("Active aspect filtering interface has errors"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsImporterToInterfaceFluidListCorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in importer basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.LIST, ValueTypeList.ValueList.ofAll(
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.LAVA, 100)),
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.WATER, 100))
        ));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.LIST_IMPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, Component.literal("Basin out does not contain fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, Component.literal("Basin in was not drained"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsImporterToInterfaceFluidListIncorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in importer basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspectImporter = createVariableForValue(helper.getLevel(), ValueTypes.LIST, ValueTypeList.ValueList.ofAll(
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.LAVA, 100)),
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(RegistryEntries.FLUID_MENRIL_RESIN.get(), 100))
        ));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.LIST_IMPORT, variableAspectImporter);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 0, Component.literal("Basin out contains fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 1_000, Component.literal("Basin in was drained"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsImporterToInterfaceFluidListBlacklistCorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in importer basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.LIST, ValueTypeList.ValueList.ofAll(
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.LAVA, 100)),
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(RegistryEntries.FLUID_MENRIL_RESIN.get(), 100))
        ));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.LIST_IMPORT, variableAspect);

        // Enable blacklist
        PartPos posImporter = PartPos.of(DimPos.of(helper.getLevel(), helper.absolutePos(POS)), Direction.WEST);
        PartHelpers.PartStateHolder partStateHolder = PartHelpers.getPart(posImporter);
        IAspectProperties properties = TunnelAspects.Write.Fluid.LIST_IMPORT.getProperties(partStateHolder.getPart(), PartTarget.fromCenter(posImporter), partStateHolder.getState());
        properties.setValue(TunnelAspectWriteBuilders.PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(true));
        partStateHolder.getState().setAspectProperties(TunnelAspects.Write.Fluid.LIST_IMPORT, properties);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, Component.literal("Basin out does not contain fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, Component.literal("Basin in was not drained"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsImporterToInterfaceFluidListBlacklistIncorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in importer basin
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place empty variable in importer
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.LIST, ValueTypeList.ValueList.ofAll(
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.WATER, 100)),
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.LAVA, 100))
        ));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST), TunnelAspects.Write.Fluid.LIST_IMPORT, variableAspect);

        // Enable blacklist
        PartPos posImporter = PartPos.of(DimPos.of(helper.getLevel(), helper.absolutePos(POS)), Direction.WEST);
        PartHelpers.PartStateHolder partStateHolder = PartHelpers.getPart(posImporter);
        IAspectProperties properties = TunnelAspects.Write.Fluid.LIST_IMPORT.getProperties(partStateHolder.getPart(), PartTarget.fromCenter(posImporter), partStateHolder.getState());
        properties.setValue(TunnelAspectWriteBuilders.PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(true));
        partStateHolder.getState().setAspectProperties(TunnelAspects.Write.Fluid.LIST_IMPORT, properties);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 0, Component.literal("Basin out contains fluids"));
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 1_000, Component.literal("Basin in was drained"));
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidInterfaceToWorldExporterListCorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place fluid world exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_WORLD_FLUID, new ItemStack(PartTypes.EXPORTER_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluid in tank
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place variable in exporter
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.LIST, ValueTypeList.ValueList.ofAll(
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.LAVA, 1000)),
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.WATER, 1000))
        ));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.World.FLUID_LIST_EXPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, Component.literal("Basin in was not drained"));
            helper.assertBlockPresent(Blocks.WATER, POS.east().east());
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidInterfaceToWorldExporterListIncorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place fluid world exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_WORLD_FLUID, new ItemStack(PartTypes.EXPORTER_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluid in tank
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place variable in exporter
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.LIST, ValueTypeList.ValueList.ofAll(
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.LAVA, 1000)),
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(RegistryEntries.FLUID_MENRIL_RESIN.get(), 1000))
        ));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.World.FLUID_LIST_EXPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if fluid is not moved
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 1_000, Component.literal("Basin in was drained"));
            helper.assertBlockNotPresent(Blocks.WATER, POS.east().east());
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidInterfacesToWorldExporterListCorrect(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid interfaces
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.SOUTH, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place fluid world exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_WORLD_FLUID, new ItemStack(PartTypes.EXPORTER_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.north(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.south(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluid in tank
        BlockEntityDryingBasin basinIn1 = helper.getBlockEntity(POS.west(), BlockEntityDryingBasin.class);
        BlockEntityDryingBasin basinIn2 = helper.getBlockEntity(POS.north(), BlockEntityDryingBasin.class);
        BlockEntityDryingBasin basinIn3 = helper.getBlockEntity(POS.south(), BlockEntityDryingBasin.class);
        basinIn1.getTank().setFluid(new FluidStack(RegistryEntries.FLUID_MENRIL_RESIN, 1_000));
        basinIn2.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));
        basinIn3.getTank().setFluid(new FluidStack(Fluids.LAVA, 1_000));

        // Place variable in exporter
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.LIST, ValueTypeList.ValueList.ofAll(
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.WATER, 1000)),
                ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(Fluids.LAVA, 1000))
        ));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.World.FLUID_LIST_EXPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            helper.assertValueEqual(basinIn1.getTank().getFluidAmount(), 1000, Component.literal("Basin in 1 was drained"));
            helper.assertValueEqual(basinIn2.getTank().getFluidAmount(), 0, Component.literal("Basin in 2 was not drained"));
            helper.assertValueEqual(basinIn3.getTank().getFluidAmount(), 1000, Component.literal("Basin in 3 was drained"));
            helper.assertBlockPresent(Blocks.WATER, POS.east().east());
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidInterfaceToExporterFluidFromSubnet(GameTestHelper helper) {
        // Place cable
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid interface
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place fluid exporter
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.EXPORTER_FLUID, new ItemStack(PartTypes.EXPORTER_FLUID.getItem()));

        // Place cable for subnet
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid interfaces in subnet
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.west()), Direction.WEST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.west()), Direction.NORTH, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.west()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));

        // Place drying basins
        helper.setBlock(POS.west().west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.west().north(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Insert fluids in subnet basins
        BlockEntityDryingBasin basinIn1 = helper.getBlockEntity(POS.west().west(), BlockEntityDryingBasin.class);
        basinIn1.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));
        BlockEntityDryingBasin basinIn2 = helper.getBlockEntity(POS.west().north(), BlockEntityDryingBasin.class);
        basinIn2.getTank().setFluid(new FluidStack(RegistryEntries.FLUID_MENRIL_RESIN, 1_000));

        // Place empty variable in exporter
        ItemStack variableAspect = createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_FLUIDSTACK, ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(RegistryEntries.FLUID_MENRIL_RESIN, 100)));
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST), TunnelAspects.Write.Fluid.FLUIDSTACK_EXPORT, variableAspect);

        helper.succeedWhen(() -> {
            // Check if fluid is moved
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, Component.literal("Basin out does not contain fluids"));
            helper.assertValueEqual(basinOut.getTank().getFluidType(), RegistryEntries.FLUID_MENRIL_RESIN.get(), Component.literal("Basin out does not contain the correct fluid type"));
            helper.assertValueEqual(basinIn1.getTank().getFluidAmount(), 1_000, Component.literal("Basin in 1 was incorrectly drained"));
            helper.assertValueEqual(basinIn2.getTank().getFluidAmount(), 0, Component.literal("Basin in 2 was not drained"));
        });
    }

    /**
     * Setup a fluid importer filtered on a fluid that is not available, so that it never imports actively,
     * next to a separate subnetwork that actively exports fluids into it.
     * The two networks are not connected, as both cables hold a part on their touching face.
     * @return The position of the importer part.
     */
    protected static PartPos setupPassiveImporter(GameTestHelper helper) {
        // Place cables of the network under test
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid importer under test
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));

        // Place fluid interface with a basin to store the network's fluids in
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Place a subnetwork that exports fluids into the importer under test
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_CABLE.value());
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.west()), Direction.EAST, PartTypes.EXPORTER_FLUID, new ItemStack(PartTypes.EXPORTER_FLUID.getItem()));
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.west()), Direction.WEST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));
        helper.setBlock(POS.west().west(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west().west(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Let the subnetwork export everything it holds
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.west()), Direction.EAST), TunnelAspects.Write.Fluid.BOOLEAN_EXPORT,
                createVariableForValue(helper.getLevel(), ValueTypes.BOOLEAN, ValueTypeBoolean.ValueBoolean.of(true)));

        // Filter the importer under test on a fluid that the subnetwork does not hold,
        // so that it never imports anything by itself.
        PartPos posImporter = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);
        placeVariableInWriter(helper, helper.getLevel(), posImporter, TunnelAspects.Write.Fluid.FLUIDSTACK_IMPORT,
                createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_FLUIDSTACK, ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(RegistryEntries.FLUID_MENRIL_RESIN, 1_000))));

        return posImporter;
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsPassiveImporterIgnoreFilter(GameTestHelper helper) {
        PartPos posImporter = setupPassiveImporter(helper);
        setPassiveInteraction(posImporter, TunnelAspects.Write.Fluid.FLUIDSTACK_IMPORT, true, true);

        helper.succeedWhen(() -> {
            // Check if the subnetwork was able to push its fluids into the network under test
            BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west().west(), BlockEntityDryingBasin.class);
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, "Basin in was not drained");
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, "Basin out does not contain fluids");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsPassiveImporterRespectFilter(GameTestHelper helper) {
        PartPos posImporter = setupPassiveImporter(helper);
        setPassiveInteraction(posImporter, TunnelAspects.Write.Fluid.FLUIDSTACK_IMPORT, true, false);

        helper.runAfterDelay(TICKS_PASSIVE_INTERACTION, () -> {
            // Check if the subnetwork was not able to push its fluids into the network under test
            BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west().west(), BlockEntityDryingBasin.class);
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 1_000, "Basin in was incorrectly drained");
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 0, "Basin out incorrectly contains fluids");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsPassiveImporterDisabled(GameTestHelper helper) {
        PartPos posImporter = setupPassiveImporter(helper);
        setPassiveInteraction(posImporter, TunnelAspects.Write.Fluid.FLUIDSTACK_IMPORT, false, true);

        helper.runAfterDelay(TICKS_PASSIVE_INTERACTION, () -> {
            // Check if the subnetwork was not able to push its fluids into the network under test
            BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.west().west(), BlockEntityDryingBasin.class);
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 1_000, "Basin in was incorrectly drained");
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 0, "Basin out incorrectly contains fluids");
            helper.succeed();
        });
    }

    /**
     * Setup a fluid exporter filtered on a fluid that is not available, so that it never exports actively,
     * next to a separate subnetwork that actively imports fluids out of it.
     * The two networks are not connected, as both cables hold a part on their touching face.
     * @return The position of the exporter part.
     */
    protected static PartPos setupPassiveExporter(GameTestHelper helper) {
        // Place cables of the network under test
        helper.setBlock(POS, RegistryEntries.BLOCK_CABLE.value());
        helper.setBlock(POS.east(), RegistryEntries.BLOCK_CABLE.value());

        // Place fluid exporter under test
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS), Direction.WEST, PartTypes.EXPORTER_FLUID, new ItemStack(PartTypes.EXPORTER_FLUID.getItem()));

        // Place fluid interface with a basin holding the network's fluids
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.east()), Direction.EAST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));
        helper.setBlock(POS.east().east(), RegistryEntries.BLOCK_DRYING_BASIN.get());
        BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
        basinIn.getTank().setFluid(new FluidStack(Fluids.WATER, 1_000));

        // Place a subnetwork that imports fluids out of the exporter under test
        helper.setBlock(POS.west(), RegistryEntries.BLOCK_CABLE.value());
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.west()), Direction.EAST, PartTypes.IMPORTER_FLUID, new ItemStack(PartTypes.IMPORTER_FLUID.getItem()));
        PartHelpers.addPart(helper.getLevel(), helper.absolutePos(POS.west()), Direction.WEST, PartTypes.INTERFACE_FLUID, new ItemStack(PartTypes.INTERFACE_FLUID.getItem()));
        helper.setBlock(POS.west().west(), RegistryEntries.BLOCK_DRYING_BASIN.get());

        // Let the subnetwork import everything it can
        placeVariableInWriter(helper, helper.getLevel(), PartPos.of(helper.getLevel(), helper.absolutePos(POS.west()), Direction.EAST), TunnelAspects.Write.Fluid.BOOLEAN_IMPORT,
                createVariableForValue(helper.getLevel(), ValueTypes.BOOLEAN, ValueTypeBoolean.ValueBoolean.of(true)));

        // Filter the exporter under test on a fluid that the network does not hold,
        // so that it never exports anything by itself.
        PartPos posExporter = PartPos.of(helper.getLevel(), helper.absolutePos(POS), Direction.WEST);
        placeVariableInWriter(helper, helper.getLevel(), posExporter, TunnelAspects.Write.Fluid.FLUIDSTACK_EXPORT,
                createVariableForValue(helper.getLevel(), ValueTypes.OBJECT_FLUIDSTACK, ValueObjectTypeFluidStack.ValueFluidStack.of(new FluidStack(RegistryEntries.FLUID_MENRIL_RESIN, 1_000))));

        return posExporter;
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsPassiveExporterIgnoreFilter(GameTestHelper helper) {
        PartPos posExporter = setupPassiveExporter(helper);
        setPassiveInteraction(posExporter, TunnelAspects.Write.Fluid.FLUIDSTACK_EXPORT, true, true);

        helper.succeedWhen(() -> {
            // Check if the subnetwork was able to pull fluids out of the network under test
            BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.west().west(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 0, "Basin in was not drained");
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 1_000, "Basin out does not contain fluids");
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsPassiveExporterRespectFilter(GameTestHelper helper) {
        PartPos posExporter = setupPassiveExporter(helper);
        setPassiveInteraction(posExporter, TunnelAspects.Write.Fluid.FLUIDSTACK_EXPORT, true, false);

        helper.runAfterDelay(TICKS_PASSIVE_INTERACTION, () -> {
            // Check if the subnetwork was not able to pull fluids out of the network under test
            BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.west().west(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 1_000, "Basin in was incorrectly drained");
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 0, "Basin out incorrectly contains fluids");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT)
    public void testFluidsPassiveExporterDisabled(GameTestHelper helper) {
        PartPos posExporter = setupPassiveExporter(helper);
        setPassiveInteraction(posExporter, TunnelAspects.Write.Fluid.FLUIDSTACK_EXPORT, false, true);

        helper.runAfterDelay(TICKS_PASSIVE_INTERACTION, () -> {
            // Check if the subnetwork was not able to pull fluids out of the network under test
            BlockEntityDryingBasin basinIn = helper.getBlockEntity(POS.east().east(), BlockEntityDryingBasin.class);
            BlockEntityDryingBasin basinOut = helper.getBlockEntity(POS.west().west(), BlockEntityDryingBasin.class);
            helper.assertValueEqual(basinIn.getTank().getFluidAmount(), 1_000, "Basin in was incorrectly drained");
            helper.assertValueEqual(basinOut.getTank().getFluidAmount(), 0, "Basin out incorrectly contains fluids");
            helper.succeed();
        });
    }

}
