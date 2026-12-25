package org.cyclops.integratedtunnels.part;

import com.google.common.collect.Lists;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import org.cyclops.cyclopscore.datastructure.DimPos;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integrateddynamics.api.network.IPartNetwork;
import org.cyclops.integrateddynamics.api.part.PartTarget;
import org.cyclops.integrateddynamics.api.part.aspect.IAspect;
import org.cyclops.integrateddynamics.api.part.aspect.IAspectWrite;
import org.cyclops.integrateddynamics.core.part.aspect.AspectRegistry;
import org.cyclops.integrateddynamics.part.aspect.Aspects;
import org.cyclops.integratedtunnels.GeneralConfig;
import org.cyclops.integratedtunnels.core.ItemStorageBlockWrapper;
import org.cyclops.integratedtunnels.core.TunnelItemHelpers;
import org.cyclops.integratedtunnels.core.part.PartTypeTunnelAspectsWorld;
import org.cyclops.integratedtunnels.part.aspect.TunnelAspects;

/**
 * A part that can import blocks from world.
 * @author rubensworks
 */
public class PartTypeImporterWorldBlock extends PartTypeTunnelAspectsWorld<PartTypeImporterWorldBlock, PartStateWorld<PartTypeImporterWorldBlock>> {
    public PartTypeImporterWorldBlock(String name) {
        super(name);
        AspectRegistry.getInstance().register(this, Lists.<IAspect>newArrayList(
                TunnelAspects.Write.World.BLOCK_BOOLEAN_IMPORT,
                TunnelAspects.Write.World.BLOCK_ITEMSTACK_IMPORT,
                TunnelAspects.Write.World.BLOCK_LISTITEMSTACK_IMPORT,
                TunnelAspects.Write.World.BLOCK_PREDICATEITEMSTACK_IMPORT,
                TunnelAspects.Write.World.BLOCK_NBTITEMSTACK_IMPORT,
                TunnelAspects.Write.World.BLOCK_BLOCK_IMPORT,
                TunnelAspects.Write.World.BLOCK_LISTBLOCK_IMPORT,
                TunnelAspects.Write.World.BLOCK_PREDICATEBLOCK_IMPORT
        ));
    }

    @Override
    protected PartStateWorld<PartTypeImporterWorldBlock> constructDefaultState() {
        return new PartStateWorld<PartTypeImporterWorldBlock>(Aspects.REGISTRY.getWriteAspects(this).size());
    }

    @Override
    public void update(INetwork network, IPartNetwork partNetwork, PartTarget target, PartStateWorld<PartTypeImporterWorldBlock> state) {
        // Clear a denied block break error once the other mod allows it, as aspects don't run while they have errors.
        IAspectWrite activeAspect = state.getActiveAspect();
        DimPos targetPos = target.getTarget().getPos();
        if (activeAspect != null && targetPos.isLoaded()
                && TunnelItemHelpers.isBlockBreakDeniedError(state.getErrors(activeAspect))) {
            ServerLevel level = (ServerLevel) targetPos.getLevel(true);
            BlockPos blockPos = targetPos.getBlockPos();
            if (level.isEmptyBlock(blockPos)
                    || !ItemStorageBlockWrapper.isBreakDenied(level, blockPos, target.getTarget().getSide(), InteractionHand.MAIN_HAND)) {
                state.onVariableContentsUpdated(this, target);
            }
        }
        super.update(network, partNetwork, target, state);
    }

    @Override
    public int getConsumptionRate(PartStateWorld<PartTypeImporterWorldBlock> state) {
        return state.hasVariable() ? GeneralConfig.importerWorldBlockBaseConsumptionEnabled : GeneralConfig.importerWorldBlockBaseConsumptionDisabled;
    }
}
