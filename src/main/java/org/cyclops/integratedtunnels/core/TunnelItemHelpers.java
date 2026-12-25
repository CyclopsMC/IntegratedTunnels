package org.cyclops.integratedtunnels.core;

import com.google.common.collect.Lists;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.cyclops.commoncapabilities.api.capability.itemhandler.ItemMatch;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.commoncapabilities.api.ingredient.storage.IIngredientComponentStorage;
import org.cyclops.cyclopscore.helper.IModHelpers;
import org.cyclops.integrateddynamics.api.evaluate.EvaluationException;
import org.cyclops.integrateddynamics.api.evaluate.operator.IOperator;
import org.cyclops.integrateddynamics.api.evaluate.variable.IValueTypeListProxy;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integrateddynamics.api.network.IPositionedAddonsNetworkIngredients;
import org.cyclops.integrateddynamics.api.part.PartPos;
import org.cyclops.integrateddynamics.api.part.PartTarget;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueObjectTypeBlock;
import org.cyclops.integrateddynamics.core.evaluate.variable.ValueObjectTypeItemStack;
import org.cyclops.integratedtunnels.GeneralConfig;
import org.cyclops.integratedtunnels.core.predicate.IngredientPredicate;
import org.cyclops.integratedtunnels.core.predicate.IngredientPredicateBlockList;
import org.cyclops.integratedtunnels.core.predicate.IngredientPredicateItemStackList;
import org.cyclops.integratedtunnels.core.predicate.IngredientPredicateItemStackNbt;
import org.cyclops.integratedtunnels.core.predicate.IngredientPredicateItemStackOperator;
import org.cyclops.integratedtunnels.part.aspect.ITunnelConnection;

import javax.annotation.Nullable;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * @author rubensworks
 */
public class TunnelItemHelpers {

    public static final String ERROR_BLOCK_BREAK_DENIED = "aspect.integratedtunnels.error.block_break_denied";

    public static final IngredientPredicate<ItemStack, Integer> MATCH_NONE = new IngredientPredicate<ItemStack, Integer>(IngredientComponent.ITEMSTACK, ItemStack.EMPTY, ItemMatch.EXACT, false, true, 0, false) {
        @Override
        public boolean test(@Nullable ItemStack input) {
            return false;
        }

        @Override
        public boolean equals(Object obj) {
            return obj == TunnelItemHelpers.MATCH_NONE;
        }

        @Override
        public int hashCode() {
            return 9991029;
        }
    };

    public static IngredientPredicate<ItemStack, Integer> matchAll(final int amount, final boolean exactAmount) {
        return new IngredientPredicate<ItemStack, Integer>(IngredientComponent.ITEMSTACK, new ItemStack(Items.APPLE, amount), exactAmount ? ItemMatch.STACKSIZE : ItemMatch.ANY, false, false, amount, exactAmount) {
            @Override
            public boolean test(ItemStack input) {
                return true;
            }
        };
    }

    protected static int getItemStackMatchFlags(boolean checkItem, boolean checkStackSize, boolean checkNbt) {
        int matchFlags = ItemMatch.ANY;
        if (checkItem)      matchFlags = matchFlags | ItemMatch.ITEM;
        if (checkNbt)       matchFlags = matchFlags | ItemMatch.DATA;
        if (checkStackSize) matchFlags = matchFlags | ItemMatch.STACKSIZE;
        return matchFlags;
    }

    public static IngredientPredicate<ItemStack, Integer> matchItemStack(final ItemStack itemStack, final boolean checkItem,
                                                                         final boolean checkStackSize,
                                                                         final boolean checkNbt, final boolean blacklist,
                                                                         final boolean exactAmount) {
        return new IngredientPredicate<ItemStack, Integer>(IngredientComponent.ITEMSTACK, itemStack.copy(), getItemStackMatchFlags(checkItem, checkStackSize, checkNbt), blacklist, itemStack.isEmpty() && !blacklist,
                itemStack.getCount(), exactAmount) {
            @Override
            public boolean test(@Nullable ItemStack input) {
                boolean result = areItemStackEqual(input, itemStack, checkStackSize, true, checkNbt);
                if (blacklist) {
                    result = !result;
                }
                return result;
            }
        };
    }

    public static IngredientPredicate<ItemStack, Integer> matchItemStacks(final IValueTypeListProxy<ValueObjectTypeItemStack, ValueObjectTypeItemStack.ValueItemStack> itemStacks,
                                                                          final boolean checkItem, final boolean checkStackSize,
                                                                          final boolean checkNbt,
                                                                          final boolean blacklist, final int amount, final boolean exactAmount) {
        return new IngredientPredicateItemStackList(blacklist, amount, exactAmount, itemStacks, getItemStackMatchFlags(checkItem, checkStackSize, checkNbt), checkStackSize, checkItem, checkNbt);
    }

    public static IngredientPredicate<ItemStack, Integer> matchPredicateItem(final PartTarget partTarget, final IOperator predicate,
                                                                             final int amount, final boolean exactAmount) {
        return new IngredientPredicateItemStackOperator(amount, exactAmount, predicate, partTarget);
    }

    public static IngredientPredicate<ItemStack, Integer> matchBlocks(final IValueTypeListProxy<ValueObjectTypeBlock, ValueObjectTypeBlock.ValueBlock> blocks,
                                                                      final boolean checkItem, final boolean checkStackSize,
                                                                      final boolean checkNbt,
                                                                      final boolean blacklist, final int amount, final boolean exactAmount) {
        return new IngredientPredicateBlockList(blacklist, amount, exactAmount, blocks, getItemStackMatchFlags(checkItem, checkStackSize, checkNbt), checkStackSize, checkItem, checkNbt);
    }

    public static IngredientPredicate<ItemStack, Integer> matchPredicateBlock(final PartTarget partTarget, final IOperator predicate,
                                                                              final int amount, final boolean exactAmount) {
        return new IngredientPredicateBlockOperator(amount, exactAmount, predicate, partTarget);
    }

    public static IngredientPredicate<ItemStack, Integer> matchNbt(final Optional<Tag> tag, final boolean subset, final boolean superset,
                                                                   final boolean requireNbt, final boolean recursive, final boolean blacklist,
                                                                   final int amount, final boolean exactAmount) {
        return new IngredientPredicateItemStackNbt(blacklist, amount, exactAmount, requireNbt, subset, tag, recursive, superset);
    }

    public static boolean areItemStackEqual(ItemStack stackA, ItemStack stackB,
                                            boolean checkStackSize, boolean checkItem,
                                            boolean checkNbt) {
        if (stackA == null && stackB == null) return true;
        if (stackA != null && stackB != null) {
            if (checkStackSize && stackA.getCount() != stackB.getCount()) return false;
            if (checkItem && stackA.getItem() != stackB.getItem()) return false;
            if (checkNbt && !(Objects.equals(stackA.getComponents(), stackB.getComponents()))) return false;
            return true;
        }
        return false;
    }

    /**
     * Place item blocks from the given source in the world.
     * @param network The network in which the movement is happening.
     * @param ingredientsNetwork The ingredients network in which the movement is happening.
     * @param channel The channel.
     * @param connection The connection object.
     * @param source The source item storage.
     * @param world The destination world.
     * @param pos The destination position.
     * @param side The destination side.
     * @param itemStackMatcher The itemstack match predicate.
     * @param hand The hand to place the block with.
     * @param blockUpdate If a block update should occur after placement.
     * @param ignoreReplacable If replacable blocks should be overriden when placing blocks.
     * @param craftIfFailed If the exact ingredient from ingredientPredicate should be crafted if transfer failed.
     * @return The placed item.
     * @throws EvaluationException If illegal movement occured and further movement should stop.
     */
    public static ItemStack placeItems(INetwork network, IPositionedAddonsNetworkIngredients<ItemStack, Integer> ingredientsNetwork,
                                       int channel, ITunnelConnection connection,
                                       IIngredientComponentStorage<ItemStack, Integer> source,
                                       Level world, BlockPos pos, Direction side,
                                       IngredientPredicate<ItemStack, Integer> itemStackMatcher, InteractionHand hand,
                                       boolean blockUpdate, boolean ignoreReplacable, boolean craftIfFailed) throws EvaluationException {
        BlockState destBlockState = world.getBlockState(pos);
        if (!world.isEmptyBlock(pos)) {
            // Only determine replaceability when it can still influence the outcome,
            // as constructing a block place context is relatively expensive.
            if (destBlockState.isSolid()
                    || !ignoreReplacable
                    || !destBlockState.canBeReplaced(TunnelHelpers.createBlockItemUseContext(world, null, pos, side, hand))) {
                return null;
            }
        }

        IIngredientComponentStorage<ItemStack, Integer> destinationBlock = new ItemStorageBlockWrapper(
                true, (ServerLevel) world, pos, side, hand, blockUpdate, 0, false, ignoreReplacable, true);
        return TunnelHelpers.moveSingleStateOptimized(network, ingredientsNetwork, channel, connection, source,
                -1, destinationBlock, -1, itemStackMatcher, PartPos.of(world, pos, side), craftIfFailed);
    }

    /**
     * Pick up item blocks from the given source in the world.
     * @param network The network in which the movement is happening.
     * @param ingredientsNetwork The ingredients network in which the movement is happening.
     * @param channel The channel.
     * @param connection The connection object.
     * @param world The destination world.
     * @param pos The destination position.
     * @param side The destination side.
     * @param destination The destination item storage.
     * @param itemStackMatcher The itemstack match predicate.
     * @param hand The hand to place the block with.
     * @param blockUpdate If a block update should occur after placement.
     * @param ignoreReplacable If replacable blocks should be ignored from picking up.
     * @param fortune The fortune level.
     * @param silkTouch If the block should be broken with silk touch.
     * @param breakOnNoDrops If the block should be broken if it produced no drops.
     * @param matchBlock If the item form of the to-be-broken block should be matched
     *                   instead of the items that the block would drop.
     * @return The picked-up items.
     * @throws EvaluationException If illegal movement occured and further movement should stop,
     *                             or if another mod (such as a chunk claim mod) denied breaking the block.
     */
    public static List<ItemStack> pickUpItems(INetwork network, IPositionedAddonsNetworkIngredients<ItemStack, Integer> ingredientsNetwork,
                                              int channel, ITunnelConnection connection, Level world, BlockPos pos, Direction side,
                                              IIngredientComponentStorage<ItemStack, Integer> destination,
                                              IngredientPredicate<ItemStack, Integer> itemStackMatcher, InteractionHand hand, boolean blockUpdate,
                                              boolean ignoreReplacable, int fortune, boolean silkTouch,
                                              boolean breakOnNoDrops, boolean matchBlock) throws EvaluationException {
        BlockState destBlockState = world.getBlockState(pos);
        // Only determine replaceability when it can still influence the outcome,
        // as constructing a block place context is relatively expensive.
        if (world.isEmptyBlock(pos)
                || destBlockState.liquid()
                || (ignoreReplacable && destBlockState.canBeReplaced(TunnelHelpers.createBlockItemUseContext(world, null, pos, side, hand)))) {
            return null;
        }

        // If we have to match by block, check the item form of the block that is present in the world.
        // If it matches, all drops of that block are imported, no matter what they are.
        if (matchBlock) {
            if (!itemStackMatcher.test(IModHelpers.get().getBlockHelpers().getItemStackFromBlockState(destBlockState))) {
                return null;
            }
            itemStackMatcher = matchAll(itemStackMatcher.getMaxQuantity(), itemStackMatcher.isExactQuantity());
        }

        ItemStorageBlockWrapper sourceBlock = new ItemStorageBlockWrapper(
                false, (ServerLevel) world, pos, side, hand, blockUpdate, fortune, silkTouch, ignoreReplacable, breakOnNoDrops);
        List<ItemStack> itemStacks = Lists.newArrayList();
        ItemStack itemStack;
        while (!(itemStack = TunnelHelpers.moveSingleStateOptimized(network, ingredientsNetwork, channel, connection, sourceBlock, -1,
                destination, -1, itemStackMatcher, PartPos.of(world, pos, side), false)).isEmpty()) {
            itemStacks.add(itemStack);
        }

        // In some cases, the storage may still have cached drop.
        // In that case, make sure we insert or drop them, and DESTROY the block.
        List<ItemStack> cachedDrops = sourceBlock.getCachedDrops();
        if (sourceBlock.isExtracted() && cachedDrops != null) {
            Iterator<ItemStack> it = cachedDrops.iterator();
            while (it.hasNext()) {
                ItemStack cachedStack = it.next();
                if (!cachedStack.isEmpty()) {
                    ItemStack remaining = destination.insert(cachedStack, false);
                    if (GeneralConfig.ejectItemsOnBlockDropOverflow) {
                        IModHelpers.get().getItemStackHelpers().spawnItemStack(world, pos, remaining);
                    }
                    it.remove();
                }
            }
            sourceBlock.postExtract();
        }

        if (sourceBlock.isBreakDenied()) {
            GameProfile profile = PlayerHelpers.getFakePlayer((ServerLevel) world).getGameProfile();
            throw new EvaluationException(Component.translatable(ERROR_BLOCK_BREAK_DENIED,
                    pos.toShortString(), profile.name(), profile.id().toString()));
        }

        return itemStacks;
    }

    /**
     * @param errors Errors of an aspect.
     * @return If the errors contain an error thrown by {@link #pickUpItems} because another mod denied breaking a block.
     */
    public static boolean isBlockBreakDeniedError(List<Component> errors) {
        return errors.stream().anyMatch(error -> error.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals(ERROR_BLOCK_BREAK_DENIED));
    }

    /**
     * Helper function to get a copy of the given stack with the given stacksize.
     * @param prototype A prototype stack.
     * @param count A new stacksize.
     * @return A copy of the given stack with the given count.
     */
    public static ItemStack prototypeWithCount(ItemStack prototype, int count) {
        if (prototype.getCount() != count) {
            if (prototype.isEmpty()) {
                return new ItemStack(Items.APPLE, count);
            } else {
                prototype = prototype.copy();
                prototype.setCount(count);
            }
        }
        return prototype;
    }

}
