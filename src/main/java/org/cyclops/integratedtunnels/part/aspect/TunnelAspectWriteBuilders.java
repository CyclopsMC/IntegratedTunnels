package org.cyclops.integratedtunnels.part.aspect;

import com.google.common.collect.ImmutableList;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.ExperimentalRedstoneUtils;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import org.apache.commons.lang3.tuple.Triple;
import org.cyclops.commoncapabilities.IngredientComponents;
import org.cyclops.commoncapabilities.api.ingredient.storage.IIngredientComponentStorage;
import org.cyclops.cyclopscore.datastructure.DimPos;
import org.cyclops.cyclopscore.helper.IModHelpers;
import org.cyclops.cyclopscore.helper.IModHelpersNeoForge;
import org.cyclops.integrateddynamics.api.evaluate.EvaluationException;
import org.cyclops.integrateddynamics.api.evaluate.operator.IOperator;
import org.cyclops.integrateddynamics.api.evaluate.variable.IValue;
import org.cyclops.integrateddynamics.api.evaluate.variable.IValueType;
import org.cyclops.integrateddynamics.api.evaluate.variable.IValueTypeListProxy;
import org.cyclops.integrateddynamics.api.network.*;
import org.cyclops.integrateddynamics.api.part.PartCapability;
import org.cyclops.integrateddynamics.api.part.PartPos;
import org.cyclops.integrateddynamics.api.part.PartTarget;
import org.cyclops.integrateddynamics.api.part.aspect.property.IAspectProperties;
import org.cyclops.integrateddynamics.api.part.aspect.property.IAspectPropertyTypeInstance;
import org.cyclops.integrateddynamics.api.part.write.IPartStateWriter;
import org.cyclops.integrateddynamics.api.part.write.IPartTypeWriter;
import org.cyclops.integrateddynamics.core.evaluate.variable.*;
import org.cyclops.integrateddynamics.core.helper.L10NValues;
import org.cyclops.integrateddynamics.core.helper.NetworkHelpers;
import org.cyclops.integrateddynamics.core.helper.PartHelpers;
import org.cyclops.integrateddynamics.core.part.aspect.build.AspectBuilder;
import org.cyclops.integrateddynamics.core.part.aspect.build.IAspectValuePropagator;
import org.cyclops.integrateddynamics.core.part.aspect.build.IAspectWriteActivator;
import org.cyclops.integrateddynamics.core.part.aspect.build.IAspectWriteDeactivator;
import org.cyclops.integrateddynamics.core.part.aspect.property.AspectProperties;
import org.cyclops.integrateddynamics.core.part.aspect.property.AspectPropertyTypeInstance;
import org.cyclops.integrateddynamics.part.aspect.read.AspectReadBuilders;
import org.cyclops.integrateddynamics.part.aspect.write.AspectWriteBuilders;
import org.cyclops.integratedtunnels.Capabilities;
import org.cyclops.integratedtunnels.GeneralConfig;
import org.cyclops.integratedtunnels.Reference;
import org.cyclops.integratedtunnels.api.network.IItemNetwork;
import org.cyclops.integratedtunnels.core.*;
import org.cyclops.integratedtunnels.core.part.IPartTypeInterfacePositionedAddon;
import org.cyclops.integratedtunnels.core.part.PartStatePositionedAddon;
import org.cyclops.integratedtunnels.core.part.PartTypeInterfacePositionedAddonFiltering;
import org.cyclops.integratedtunnels.core.predicate.IngredientPredicate;
import org.cyclops.integratedtunnels.part.PartStatePlayerSimulator;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Collection of tunnel aspect write builders and value propagators.
 * @author rubensworks
 */
public class TunnelAspectWriteBuilders {

    public static final AspectBuilder<ValueTypeLong.ValueLong, ValueTypeLong, Triple<PartTarget, IAspectProperties, ValueTypeLong.ValueLong>>
            BUILDER_LONG = AspectWriteBuilders.getValue(AspectBuilder.forWriteType(ValueTypes.LONG));

    @Nullable
    public static Entity getEntity(PartPos target, int entityIndex) {
        List<Entity> entities = target.getPos().getLevel(true).getEntitiesOfClass(Entity.class,
                new AABB(target.getPos().getBlockPos()));
        Entity entity = null;
        if (entities.size() > 0 && entityIndex < entities.size()) {
            if (entityIndex == -1) {
                entity = entities.get(target.getPos().getLevel(true).getRandom().nextInt(entities.size()));
            } else {
                entity = entities.get(entityIndex);
            }
        }
        return entity;
    }

    public static void validateListValues(ValueTypeList.ValueList list, IValueType<?> expectedValueType) throws EvaluationException {
        // For typed lists, just check if they correspond to the expected type
        if (!ValueHelpers.correspondsTo(list.getRawValue().getValueType(), expectedValueType)) {
            throw new EvaluationException(Component.translatable(L10NValues.VALUETYPE_ERROR_INVALIDLISTVALUETYPE,
                    Component.translatable(expectedValueType.getTranslationKey()),
                    Component.translatable(list.getRawValue().getValueType().getTranslationKey())));
        }

        // If we have an ANY list, strictly check each value in the list
        if (list.getRawValue().getValueType() == ValueTypes.CATEGORY_ANY) {
            for (IValue value : (IValueTypeListProxy<ValueTypeCategoryAny, IValue>) list.getRawValue()) {
                if (value.getType() != expectedValueType) {
                    throw new EvaluationException(Component.translatable(L10NValues.VALUETYPE_ERROR_INVALIDLISTVALUETYPE,
                            Component.translatable(expectedValueType.getTranslationKey()),
                            Component.translatable(value.getType().getTranslationKey())));
                }
            }
        }
    }

    public static <T, M> IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<T, M>>, Void> propSetFilter() {
        return input -> {
            // This will only be called once, due to our filter-specific update logic in PartTypeInterfacePositionedAddonFiltering
            PartHelpers.PartStateHolder<?, PartTypeInterfacePositionedAddonFiltering.State<?, T, ?, ?>>
                    partStateHolder = (PartHelpers.PartStateHolder<?, PartTypeInterfacePositionedAddonFiltering.State<?, T, ?, ?>>) PartHelpers
                    .getPart(input.getLeft().getCenter());
            if (partStateHolder != null) {
                IAspectProperties properties = input.getMiddle();
                PartTypeInterfacePositionedAddonFiltering partType = ((PartTypeInterfacePositionedAddonFiltering<?, T, ?, ?>) partStateHolder.getPart());
                PartTypeInterfacePositionedAddonFiltering.State<?, T, ?, ?> partState = partStateHolder.getState();
                PartTarget target = input.getLeft();

                partState.setTargetFilter(new PositionedAddonsNetworkIngredientsFilter<>(
                        input.getRight().getIngredientPredicate(),
                        properties.getValue(PROP_FILTER_APPLY_TO_INSERTIONS).getRawValue(),
                        properties.getValue(PROP_FILTER_APPLY_TO_EXTRACTIONS).getRawValue(),
                        properties.getValue(PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED).getRawValue()
                ));

                // Network may be null during chunk loading.
                // In that case, the network will be set later.
                if (partStateHolder.getState().getNetwork() != null) {
                    partType.addTargetToNetwork(
                            partStateHolder.getState().getNetwork(),
                            target,
                            partStateHolder.getState().getPriority(),
                            partStateHolder.getState().getChannelInterface(),
                            partState
                    );
                    partType.scheduleNetworkObservation(target, partState);
                }
            }
            return null;
        };
    }

    public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_BLACKLIST =
            new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.blacklist");
    public static final IAspectPropertyTypeInstance<ValueTypeInteger, ValueTypeInteger.ValueInteger> PROP_CHANNEL =
            new AspectPropertyTypeInstance<>(ValueTypes.INTEGER, "aspect.aspecttypes.integrateddynamics.integer.channel");
    public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_ROUNDROBIN =
            new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.roundrobin");
    // TODO: restore exact amount (their usages in AspectProperties and value inits are commented out; their getValue's are still in-place)
    public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_EXACTAMOUNT =
            new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.exactamount");
    public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_EMPTYISANY =
            new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.emptyisany");
    public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_CRAFT =
            new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.craft");
    public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_PASSIVE_IO =
            new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.passiveio");
    public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_PASSIVE_IO_IGNORE_FILTER =
            new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.passiveioignorefilter");
    public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_FILTER_APPLY_TO_INSERTIONS =
            new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.filter.applytoinsert");
    public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_FILTER_APPLY_TO_EXTRACTIONS =
            new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.filter.applytoextract");
    public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED =
            new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.filter.allowallifnotapplied");
    public static final IAspectProperties PROPERTIES_CHANNEL = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
            PROP_CHANNEL,
            PROP_ROUNDROBIN
    ));
    static {
        PROPERTIES_CHANNEL.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
        PROPERTIES_CHANNEL.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
    }

    public static final IAspectWriteActivator PREPARE_FILTER = new IAspectWriteActivator() {
        @Override
        public <P extends IPartTypeWriter<P, S>, S extends IPartStateWriter<P>> void onActivate(P partType, PartTarget target, S state) {
            if (state instanceof PartTypeInterfacePositionedAddonFiltering.State)
                ((PartTypeInterfacePositionedAddonFiltering.State<?, ?, ?, ?>) state).requireAspectUpdate();
        }
    };
    public static final IAspectWriteDeactivator RESET_FILTER = new IAspectWriteDeactivator() {
        @Override
        public <P extends IPartTypeWriter<P, S>, S extends IPartStateWriter<P>> void onDeactivate(P partType, PartTarget target, S state) {
            if (state instanceof PartTypeInterfacePositionedAddonFiltering.State) {
                PartTypeInterfacePositionedAddonFiltering.State<?, ?, ?, ?> stateCast = (PartTypeInterfacePositionedAddonFiltering.State<?, ?, ?, ?>) state;
                PartTypeInterfacePositionedAddonFiltering partTypeCast = (PartTypeInterfacePositionedAddonFiltering<?, ?, ?, ?>) partType;
                stateCast.setTargetFilter(null);
                INetwork network = stateCast.getNetwork();
                if (network != null) {
                    partTypeCast.removePositionFromNetwork(
                            network,
                            target.getTarget(),
                            stateCast
                    );
                }
                partTypeCast.scheduleNetworkObservation(target, stateCast);
            }
        }
    };

    public static final class Energy {

        public static final IAspectWriteActivator ACTIVATOR = createPositionedNetworkAddonActivator(
                org.cyclops.integrateddynamics.Capabilities.EnergyNetwork.NETWORK,
                Capabilities.Energy.PART);
        public static final IAspectWriteDeactivator DEACTIVATOR = createPositionedNetworkAddonDeactivator(
                org.cyclops.integrateddynamics.Capabilities.EnergyNetwork.NETWORK,
                Capabilities.Energy.PART);

        public static final AspectBuilder<ValueTypeBoolean.ValueBoolean, ValueTypeBoolean, Triple<PartTarget, IAspectProperties, Boolean>>
                BUILDER_BOOLEAN = AspectWriteBuilders.BUILDER_BOOLEAN.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("energy").handle(AspectWriteBuilders.PROP_GET_BOOLEAN).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeLong.ValueLong, ValueTypeLong, Triple<PartTarget, IAspectProperties, Long>>
                BUILDER_LONG = TunnelAspectWriteBuilders.BUILDER_LONG.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("energy").handle(AspectWriteBuilders.PROP_GET_LONG).withProperties(PROPERTIES_CHANNEL);

        public static final Predicate<ValueTypeLong.ValueLong> VALIDATOR_LONG_MAXRATE =
                input -> input.getRawValue() <= org.cyclops.integrateddynamics.GeneralConfig.energyRateLimit;

        public static final Predicate<ValueTypeLong.ValueLong>
                VALIDATOR_LONG_POSITIVE = input -> input.getRawValue() >= 0;

        public static final IAspectPropertyTypeInstance<ValueTypeLong, ValueTypeLong.ValueLong> PROP_RATE =
                new AspectPropertyTypeInstance<>(ValueTypes.LONG, "aspect.aspecttypes.integratedtunnels.long.energy.rate",
                        VALIDATOR_LONG_POSITIVE.and(VALIDATOR_LONG_MAXRATE));
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_CHECK_AMOUNT =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.energy.checkamount");
        public static final IAspectProperties PROPERTIES_RATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_RATE,
                //PROP_EXACTAMOUNT,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_AMOUNT
        ));
        public static final IAspectProperties PROPERTIES_RATECRAFT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_RATE,
                //PROP_EXACTAMOUNT,
                PROP_CRAFT,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_AMOUNT
        ));
        public static final IAspectProperties PROPERTIES = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                //PROP_EXACTAMOUNT
                PROP_CHECK_AMOUNT
        ));
        public static final IAspectProperties PROPERTIES_FILTER = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_FILTER_APPLY_TO_INSERTIONS,
                PROP_FILTER_APPLY_TO_EXTRACTIONS,
                PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED
        ));
        static {
            PROPERTIES_RATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATE.setValue(PROP_RATE, ValueTypeLong.ValueLong.of(1000L));
            PROPERTIES_RATE.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            //PROPERTIES_RATE.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_CHECK_AMOUNT, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_RATECRAFT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATECRAFT.setValue(PROP_RATE, ValueTypeLong.ValueLong.of(1000L));
            //PROPERTIES_RATECRAFT.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECRAFT.setValue(PROP_CRAFT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECRAFT.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECRAFT.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECRAFT.setValue(PROP_CHECK_AMOUNT, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            //PROPERTIES.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES.setValue(PROP_CHECK_AMOUNT, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_FILTER.setValue(PROP_FILTER_APPLY_TO_INSERTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER.setValue(PROP_FILTER_APPLY_TO_EXTRACTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER.setValue(PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED, ValueTypeBoolean.ValueBoolean.of(false));
        }

        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Boolean>, Triple<PartTarget, IAspectProperties, Long>>
                PROP_GETRATE = input -> Triple.of(input.getLeft(), input.getMiddle(), input.getRight() ? input.getMiddle().getValue(PROP_RATE).getRawValue() : 0);
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Long>, IEnergyTarget>
                PROP_ENERGYTARGET = input -> IEnergyTarget.ofTile(input.getLeft(), input.getMiddle(), input.getRight());
        public static final IAspectValuePropagator<IEnergyTarget, Void>
                PROP_EXPORT = input -> {
            // Save this filter into the part state to handle passive exports
            if (input.isPassiveIO()) {
                Predicate<Long> passiveFilter = input.isPassiveIOIgnoreFilter() ? (amount) -> true : (amount) -> amount <= input.getAmount();
                input.getPartStatePositionedAddon().setStorageFilter(new PositionedAddonsNetworkIngredientsFilter<>(
                        passiveFilter,
                        false,
                        true,
                        false
                ));
            }

            if (input.hasValidTarget() && input.getAmount() != 0) {
                input.preTransfer();
                TunnelEnergyHelpers.moveEnergy(
                        input.getNetwork(),
                        input.getChanneledNetwork(),
                        input.getChannel(),
                        input.getEnergyChannel(),
                        input.getStorage(),
                        input.getAmount(),
                        input.isExactAmount(),
                        input.isCraftIfFailed()
                );
                input.postTransfer();
            }
            return null;
        };
        public static final IAspectValuePropagator<IEnergyTarget, Void>
                PROP_IMPORT = input -> {
            // Save this filter into the part state to handle passive imports
            if (input.isPassiveIO()) {
                Predicate<Long> passiveFilter = input.isPassiveIOIgnoreFilter() ? (amount) -> true : (amount) -> amount <= input.getAmount();
                input.getPartStatePositionedAddon().setStorageFilter(new PositionedAddonsNetworkIngredientsFilter<>(
                        passiveFilter,
                        true,
                        false,
                        false
                ));
            }

            if (input.hasValidTarget() && input.getAmount() != 0) {
                input.preTransfer();
                TunnelEnergyHelpers.moveEnergy(
                        input.getNetwork(),
                        input.getChanneledNetwork(),
                        input.getChannel(),
                        input.getStorage(),
                        input.getEnergyChannel(),
                        input.getAmount(),
                        input.isExactAmount(),
                        false
                );
                input.postTransfer();
            }
            return null;
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Boolean>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<Long, Boolean>>>
                PROP_BOOLEAN_PREDICATE = input -> {
            IngredientPredicate<Long, Boolean> energyMatcher = new IngredientPredicate<Long, Boolean>(IngredientComponents.ENERGY, false, false, 0, false) {
                @Override
                public boolean test(Long integer) {
                    return input.getRight();
                }
            };
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(energyMatcher, energyMatcher, -1));
        };

    }

    public static final class Item {

        public static final IAspectWriteActivator ACTIVATOR = createPositionedNetworkAddonActivator(
                Capabilities.ItemNetwork.NETWORK,
                Capabilities.Item.PART);
        public static final IAspectWriteDeactivator DEACTIVATOR = createPositionedNetworkAddonDeactivator(
                Capabilities.ItemNetwork.NETWORK,
                Capabilities.Item.PART);

        public static final AspectBuilder<ValueTypeBoolean.ValueBoolean, ValueTypeBoolean, Triple<PartTarget, IAspectProperties, Boolean>>
                BUILDER_BOOLEAN = AspectWriteBuilders.BUILDER_BOOLEAN.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("item").handle(AspectWriteBuilders.PROP_GET_BOOLEAN).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeInteger.ValueInteger, ValueTypeInteger, Triple<PartTarget, IAspectProperties, Integer>>
                BUILDER_INTEGER = AspectWriteBuilders.BUILDER_INTEGER.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("item").handle(AspectWriteBuilders.PROP_GET_INTEGER).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueObjectTypeItemStack.ValueItemStack, ValueObjectTypeItemStack, Triple<PartTarget, IAspectProperties, ItemStack>>
                BUILDER_ITEMSTACK = AspectWriteBuilders.BUILDER_ITEMSTACK.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("item").handle(AspectWriteBuilders.PROP_GET_ITEMSTACK).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeList.ValueList, ValueTypeList, Triple<PartTarget, IAspectProperties, ValueTypeList.ValueList>>
                BUILDER_LIST = AspectWriteBuilders.BUILDER_LIST.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("item").withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeOperator.ValueOperator, ValueTypeOperator, Triple<PartTarget, IAspectProperties, ValueTypeOperator.ValueOperator>>
                BUILDER_OPERATOR = AspectWriteBuilders.BUILDER_OPERATOR.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("item").withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeNbt.ValueNbt, ValueTypeNbt, Triple<PartTarget, IAspectProperties, Optional<Tag>>>
                BUILDER_NBT = AspectWriteBuilders.BUILDER_NBT.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("item").handle(AspectWriteBuilders.PROP_GET_NBT).withProperties(PROPERTIES_CHANNEL);

        public static final Predicate<ValueTypeInteger.ValueInteger> VALIDATOR_INTEGER_MAXRATE =
                input -> input.getRawValue() <= GeneralConfig.itemRateLimit;

        public static final IAspectPropertyTypeInstance<ValueTypeInteger, ValueTypeInteger.ValueInteger> PROP_RATE =
                new AspectPropertyTypeInstance<>(ValueTypes.INTEGER, "aspect.aspecttypes.integratedtunnels.integer.item.rate",
                        AspectReadBuilders.VALIDATOR_INTEGER_POSITIVE.and(VALIDATOR_INTEGER_MAXRATE));
        public static final IAspectPropertyTypeInstance<ValueTypeInteger, ValueTypeInteger.ValueInteger> PROP_SLOT =
                new AspectPropertyTypeInstance<>(ValueTypes.INTEGER, "aspect.aspecttypes.integratedtunnels.integer.item.slot");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_CHECK_STACKSIZE =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.item.checkstacksize");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_CHECK_NBT =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.item.checknbt");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_NBT_SUBSET =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.item.nbtsubset");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_NBT_SUPERSET =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.item.nbtsuperset");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_NBT_REQUIRE =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.item.nbtrequire");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_NBT_RECURSIVE =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.item.nbtrecursive");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_PREDICATE_SLOTBASED =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.item.predicateslotbased");
        public static final IAspectProperties PROPERTIES_RATESLOT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_RATE,
                //PROP_EXACTAMOUNT,
                PROP_SLOT,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_STACKSIZE
        ));
        public static final IAspectProperties PROPERTIES_RATESLOTPREDICATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_RATE,
                //PROP_EXACTAMOUNT,
                PROP_SLOT,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_STACKSIZE,
                PROP_PREDICATE_SLOTBASED
        ));
        public static final IAspectProperties PROPERTIES_SLOT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                //PROP_EXACTAMOUNT,
                PROP_SLOT,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_STACKSIZE
        ));
        public static final IAspectProperties PROPERTIES_RATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_RATE,
                //PROP_EXACTAMOUNT
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_STACKSIZE
        ));
        public static final IAspectProperties PROPERTIES_RATESLOTCHECKS = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_BLACKLIST,
                PROP_RATE,
                //PROP_EXACTAMOUNT,
                PROP_SLOT,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_STACKSIZE,
                PROP_CHECK_NBT,
                PROP_EMPTYISANY
        ));
        public static final IAspectProperties PROPERTIES_RATESLOTCHECKSCRAFT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_BLACKLIST,
                PROP_RATE,
                //PROP_EXACTAMOUNT,
                PROP_SLOT,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_STACKSIZE,
                PROP_CHECK_NBT,
                PROP_EMPTYISANY,
                PROP_CRAFT
        ));
        public static final IAspectProperties PROPERTIES_RATESLOTCHECKSLIST = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_BLACKLIST,
                PROP_RATE,
                //PROP_EXACTAMOUNT,
                PROP_SLOT,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_STACKSIZE,
                PROP_CHECK_NBT,
                PROP_CRAFT
        ));
        public static final IAspectProperties PROPERTIES_NBT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_BLACKLIST,
                PROP_RATE,
                //PROP_EXACTAMOUNT,
                PROP_SLOT,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_NBT_SUBSET,
                PROP_NBT_SUPERSET,
                PROP_NBT_REQUIRE,
                PROP_NBT_RECURSIVE
        ));
        public static final IAspectProperties PROPERTIES_FILTER = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_FILTER_APPLY_TO_INSERTIONS,
                PROP_FILTER_APPLY_TO_EXTRACTIONS,
                PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED
        ));
        public static final IAspectProperties PROPERTIES_FILTER_CHECKS = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_FILTER_APPLY_TO_INSERTIONS,
                PROP_FILTER_APPLY_TO_EXTRACTIONS,
                PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED,
                PROP_BLACKLIST,
                PROP_RATE,
                PROP_CHECK_STACKSIZE,
                PROP_CHECK_NBT,
                PROP_EMPTYISANY
        ));
        public static final IAspectProperties PROPERTIES_FILTER_NBT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_FILTER_APPLY_TO_INSERTIONS,
                PROP_FILTER_APPLY_TO_EXTRACTIONS,
                PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED,
                PROP_BLACKLIST,
                PROP_NBT_SUBSET,
                PROP_NBT_SUPERSET,
                PROP_NBT_REQUIRE,
                PROP_NBT_RECURSIVE
        ));
        static {
            PROPERTIES_RATESLOT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATESLOT.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOT.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
            //PROPERTIES_RATESLOT.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOT.setValue(PROP_SLOT, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_RATESLOT.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOT.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOT.setValue(PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_RATESLOTPREDICATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATESLOTPREDICATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTPREDICATE.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
            //PROPERTIES_RATESLOTPREDICATE.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTPREDICATE.setValue(PROP_SLOT, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_RATESLOTPREDICATE.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_RATESLOTPREDICATE.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTPREDICATE.setValue(PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTPREDICATE.setValue(PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_SLOT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_SLOT.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            //PROPERTIES_SLOT.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_SLOT.setValue(PROP_SLOT, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_SLOT.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_SLOT.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_SLOT.setValue(PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_RATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
            //PROPERTIES_RATE.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_RATESLOTCHECKS.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATESLOTCHECKS.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKS.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKS.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
            //PROPERTIES_RATESLOTCHECKS.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKS.setValue(PROP_SLOT, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_RATESLOTCHECKS.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKS.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKS.setValue(PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKS.setValue(PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_RATESLOTCHECKS.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
            //PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_SLOT, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_CRAFT, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
            //PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_SLOT, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_CRAFT, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_NBT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_NBT.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_NBT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_NBT.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
            //PROPERTIES_NBT.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_NBT.setValue(PROP_SLOT, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_NBT.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_NBT.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_NBT.setValue(PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_NBT.setValue(PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_NBT.setValue(PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_NBT.setValue(PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));

            PROPERTIES_FILTER.setValue(PROP_FILTER_APPLY_TO_INSERTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER.setValue(PROP_FILTER_APPLY_TO_EXTRACTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER.setValue(PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_FILTER_CHECKS.setValue(PROP_FILTER_APPLY_TO_INSERTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_FILTER_APPLY_TO_EXTRACTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_FILTER_NBT.setValue(PROP_FILTER_APPLY_TO_INSERTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_NBT.setValue(PROP_FILTER_APPLY_TO_EXTRACTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_NBT.setValue(PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_FILTER_NBT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_FILTER_NBT.setValue(PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_NBT.setValue(PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_NBT.setValue(PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_NBT.setValue(PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));
        }

        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Boolean>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>>
                PROP_BOOLEAN_ITEMPREDICATE = input -> {
            IAspectProperties properties = input.getMiddle();
            int amount = input.getRight() ? input.getMiddle().getValue(PROP_RATE).getRawValue() : 0;
            boolean exactAmount = properties.getValue(PROP_CHECK_STACKSIZE).getRawValue() || properties.getValue(PROP_EXACTAMOUNT).getRawValue(); // TODO: restore exact amount
            IngredientPredicate<ItemStack, Integer> itemStackMatcher = input.getRight() ? TunnelItemHelpers.matchAll(amount, exactAmount) : TunnelItemHelpers.MATCH_NONE;
            int slot = input.getMiddle().getValue(PROP_SLOT).getRawValue();
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(itemStackMatcher, itemStackMatcher, slot));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Integer>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>>
                PROP_INTEGER_ITEMPREDICATE = input -> {
            IAspectProperties properties = input.getMiddle();
            int amount = input.getRight();
            boolean exactAmount = properties.getValue(PROP_CHECK_STACKSIZE).getRawValue() || properties.getValue(PROP_EXACTAMOUNT).getRawValue(); // TODO: restore exact amount
            IngredientPredicate<ItemStack, Integer> itemStackMatcher = TunnelItemHelpers.matchAll(amount, exactAmount);
            int slot = properties.getValue(PROP_SLOT).getRawValue();
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(itemStackMatcher, itemStackMatcher, slot));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Integer>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>>
                PROP_INTEGER_SLOT_ITEMPREDICATE = input -> {
            IAspectProperties properties = input.getMiddle();
            int amount = input.getRight() >= -1 ? properties.getValue(PROP_RATE).getRawValue() : 0;
            boolean exactAmount = properties.getValue(PROP_CHECK_STACKSIZE).getRawValue() || properties.getValue(PROP_EXACTAMOUNT).getRawValue(); // TODO: restore exact amount
            IngredientPredicate<ItemStack, Integer> itemStackMatcher = TunnelItemHelpers.matchAll(amount, exactAmount);
            int slot = input.getRight();
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(itemStackMatcher, itemStackMatcher, slot));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ItemStack>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>>
                PROP_ITEMSTACK_ITEMPREDICATE = input -> {
            IAspectProperties properties = input.getMiddle();
            boolean checkStackSize = properties.getValue(PROP_CHECK_STACKSIZE).getRawValue();
            boolean checkNbt = properties.getValue(PROP_CHECK_NBT).getRawValue();
            boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
            boolean exactAmount = properties.getValue(PROP_EXACTAMOUNT).getRawValue();
            int amount = properties.getValue(PROP_RATE).getRawValue();
            ItemStack prototype = TunnelItemHelpers.prototypeWithCount(input.getRight(), amount);
            boolean checkItem = true;

            // If the (original) prototype is empty, adjust match flags based on the empty behaviour
            if (input.getRight().isEmpty()) {
                IngredientPredicate.EmptyBehaviour emptyBehaviour = IngredientPredicate.EmptyBehaviour.fromBoolean(properties.getValue(PROP_EMPTYISANY).getRawValue());
                if (emptyBehaviour == IngredientPredicate.EmptyBehaviour.ANY) {
                    checkStackSize = false;
                    checkNbt = false;
                    checkItem = false;
                } else {
                    prototype = ItemStack.EMPTY;
                }
            }

            IngredientPredicate<ItemStack, Integer> itemStackMatcher = TunnelItemHelpers.matchItemStack(prototype, checkItem, checkStackSize, checkNbt, blacklist, exactAmount);
            int slot = properties.getValue(PROP_SLOT).getRawValue();
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(itemStackMatcher, itemStackMatcher, slot));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ValueTypeList.ValueList>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>>
                PROP_ITEMSTACKLIST_ITEMPREDICATE = input -> {
            ValueTypeList.ValueList list = input.getRight();
            validateListValues(list, ValueTypes.OBJECT_ITEMSTACK);

            IAspectProperties properties = input.getMiddle();
            boolean checkStackSize = properties.getValue(PROP_CHECK_STACKSIZE).getRawValue();
            boolean checkNbt = properties.getValue(PROP_CHECK_NBT).getRawValue();
            boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
            boolean exactAmount = properties.getValue(PROP_EXACTAMOUNT).getRawValue()
                    || checkStackSize; // TODO: restore exact amount
            int amount = properties.getValue(PROP_RATE).getRawValue();

            IngredientPredicate<ItemStack, Integer> itemStackMatcher = TunnelItemHelpers.matchItemStacks(list.getRawValue(), true, checkStackSize, checkNbt, blacklist, amount, exactAmount);
            int slot = properties.getValue(PROP_SLOT).getRawValue();
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(itemStackMatcher, itemStackMatcher, slot));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ValueTypeOperator.ValueOperator>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>>
                PROP_ITEMSTACKPREDICATE_ITEMPREDICATE = input -> {
            IOperator predicate = input.getRight().getRawValue();
            if (predicate.getInputTypes().length == 1
                    && ValueHelpers.correspondsTo(predicate.getInputTypes()[0], ValueTypes.OBJECT_ITEMSTACK)
                    && ValueHelpers.correspondsTo(predicate.getOutputType(), ValueTypes.BOOLEAN)) {
                IAspectProperties properties = input.getMiddle();
                int amount = properties.getValue(PROP_RATE).getRawValue();
                boolean checkStackSize = properties.getValue(PROP_CHECK_STACKSIZE).getRawValue();
                boolean exactAmount = properties.getValue(PROP_EXACTAMOUNT).getRawValue()
                        || checkStackSize; // TODO: restore exact amount
                IngredientPredicate<ItemStack, Integer> itemStackMatcher = TunnelItemHelpers.matchPredicateItem(input.getLeft(), predicate, amount, exactAmount);
                int slot = properties.getValue(PROP_SLOT).getRawValue();
                return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(itemStackMatcher, itemStackMatcher, slot));
            } else {
                Component current = ValueTypeOperator.getSignature(predicate);
                Component expected = ValueTypeOperator.getSignature(new IValueType[]{ValueTypes.OBJECT_ITEMSTACK}, ValueTypes.BOOLEAN);
                throw new EvaluationException(Component.translatable(L10NValues.ASPECT_ERROR_INVALIDTYPE,
                        expected, current));
            }
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Optional<Tag>>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>>
                PROP_NBT_ITEMPREDICATE = input -> {
            Optional<Tag> tag = input.getRight();
            IAspectProperties properties = input.getMiddle();
            int amount = properties.getValue(PROP_RATE).getRawValue();
            boolean exactAmount = properties.getValue(PROP_EXACTAMOUNT).getRawValue();
            int slot = properties.getValue(PROP_SLOT).getRawValue();
            boolean subset = properties.getValue(PROP_NBT_SUBSET).getRawValue();
            boolean superset = properties.getValue(PROP_NBT_SUPERSET).getRawValue();
            boolean requireNbt = properties.getValue(PROP_NBT_REQUIRE).getRawValue();
            boolean recursive = properties.getValue(PROP_NBT_RECURSIVE).getRawValue();
            boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
            IngredientPredicate<ItemStack, Integer> itemStackMatcher = TunnelItemHelpers.matchNbt(tag, subset, superset, requireNbt, recursive, blacklist, amount, exactAmount);
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(itemStackMatcher, itemStackMatcher, slot));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, BlockState>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>>
                PROP_BLOCK_ITEMPREDICATE = input -> {
            IAspectProperties properties = input.getMiddle();

            boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
            int amount = 1;
            boolean exactAmount = false;
            ItemStack itemBlock = input.getRight() == null ? ItemStack.EMPTY : IModHelpers.get().getBlockHelpers().getItemStackFromBlockState(input.getRight());
            ItemStack prototype = TunnelItemHelpers.prototypeWithCount(itemBlock, amount);
            boolean checkItem = true;

            // If the (original) prototype is empty, adjust match flags based on the empty behaviour
            if (itemBlock.isEmpty()) {
                IngredientPredicate.EmptyBehaviour emptyBehaviour = IngredientPredicate.EmptyBehaviour.fromBoolean(properties.getValue(PROP_EMPTYISANY).getRawValue());
                if (emptyBehaviour == IngredientPredicate.EmptyBehaviour.ANY) {
                    checkItem = false;
                } else {
                    prototype = ItemStack.EMPTY;
                }
            }

            IngredientPredicate<ItemStack, Integer> itemStackMatcher = TunnelItemHelpers.matchItemStack(prototype, checkItem, false, false, blacklist, exactAmount);
            int slot = properties.getValue(PROP_SLOT).getRawValue();
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(itemStackMatcher, itemStackMatcher, slot));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ValueTypeList.ValueList>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>>
                PROP_BLOCKLIST_ITEMPREDICATE = input -> {
            ValueTypeList.ValueList list = input.getRight();
            validateListValues(list, ValueTypes.OBJECT_BLOCK);

            IAspectProperties properties = input.getMiddle();
            boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
            int amount = 1;
            boolean exactAmount = false;

            IngredientPredicate<ItemStack, Integer> itemStackMatcher = TunnelItemHelpers.matchBlocks(list.getRawValue(), true, false, false, blacklist, amount, exactAmount);
            int slot = properties.getValue(PROP_SLOT).getRawValue();
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(itemStackMatcher, itemStackMatcher, slot));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ValueTypeOperator.ValueOperator>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>>
                PROP_BLOCKPREDICATE_ITEMPREDICATE = input -> {
            IOperator predicate = input.getRight().getRawValue();
            if (predicate.getInputTypes().length == 1
                    && ValueHelpers.correspondsTo(predicate.getInputTypes()[0], ValueTypes.OBJECT_BLOCK)
                    && ValueHelpers.correspondsTo(predicate.getOutputType(), ValueTypes.BOOLEAN)) {
                IAspectProperties properties = input.getMiddle();
                int amount = 1;
                boolean exactAmount = false;
                IngredientPredicate<ItemStack, Integer> itemStackMatcher = TunnelItemHelpers.matchPredicateBlock(input.getLeft(), predicate, amount, exactAmount);
                int slot = properties.getValue(PROP_SLOT).getRawValue();
                return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(itemStackMatcher, itemStackMatcher, slot));
            } else {
                Component current = ValueTypeOperator.getSignature(predicate);
                Component expected = ValueTypeOperator.getSignature(new IValueType[]{ValueTypes.OBJECT_BLOCK}, ValueTypes.BOOLEAN);
                throw new EvaluationException(Component.translatable(L10NValues.ASPECT_ERROR_INVALIDTYPE,
                        expected, current));
            }
        };

        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>, IItemTarget>
                PROP_ITEMTARGET = input -> IItemTarget.ofCapabilityProvider(input.getRight().getIngredientPredicate(), input.getLeft(),
                input.getMiddle(), input.getRight().getIngredientPredicate(), input.getRight().getSlot());

        public static final IAspectValuePropagator<IItemTarget, Void>
                PROP_EXPORT = input -> {
            // Save this filter into the part state to handle passive exports
            if (input.isPassiveIO()) {
                Predicate<ItemStack> passiveFilter = input.isPassiveIOIgnoreFilter() ? (itemStack) -> true : input.getItemStackMatcher();
                input.getPartStatePositionedAddon().setStorageFilter(new PositionedAddonsNetworkIngredientsFilter<>(
                        passiveFilter,
                        false,
                        true,
                        false
                ));
            }

            if (input.hasValidTarget()) {
                input.preTransfer();
                // For predicate-based matchers, make sure we can iterate over the contents in a slotted manner,
                // as the predicate must apply to each slotted ingredient.
                // Only do this for exporting, not for importing, as this would otherwise break round-robin imports.
                IIngredientComponentStorage<ItemStack, Integer> source = input.getItemStackMatcher().hasMatchFlags() || !input.getProperties().getValue(TunnelAspectWriteBuilders.Item.PROP_PREDICATE_SLOTBASED).getRawValue() ? input.getItemChannel() : input.getItemChannelSlotted();
                TunnelHelpers.moveSingleStateOptimized(
                        input.getNetwork(),
                        input.getChanneledNetwork(),
                        input.getChannel(),
                        input.getConnection(),
                        source, -1,
                        input.getStorage(), input.getSlot(),
                        input.getItemStackMatcher(),
                        input.getPartTarget().getCenter(),
                        input.isCraftIfFailed());
                input.postTransfer();
            }
            return null;
        };
        public static final IAspectValuePropagator<IItemTarget, Void>
                PROP_IMPORT = input -> {
            // Save this filter into the part state to handle passive imports
            if (input.isPassiveIO()) {
                Predicate<ItemStack> passiveFilter = input.isPassiveIOIgnoreFilter() ? (itemStack) -> true : input.getItemStackMatcher();
                input.getPartStatePositionedAddon().setStorageFilter(new PositionedAddonsNetworkIngredientsFilter<>(
                        passiveFilter,
                        true,
                        false,
                        false
                ));
            }

            if (input.hasValidTarget()) {
                input.preTransfer();
                TunnelHelpers.moveSingleStateOptimized(
                        input.getNetwork(),
                        input.getChanneledNetwork(),
                        input.getChannel(),
                        input.getConnection(),
                        input.getStorage(), input.getSlot(),
                        input.getItemChannel(), -1,
                        input.getItemStackMatcher(),
                        input.getPartTarget().getCenter(),
                        false);
                input.postTransfer();
            }
            return null;
        };

    }

    public static final class Fluid {

        public static final IAspectWriteActivator ACTIVATOR = createPositionedNetworkAddonActivator(
                Capabilities.FluidNetwork.NETWORK,
                Capabilities.Fluid.PART);
        public static final IAspectWriteDeactivator DEACTIVATOR = createPositionedNetworkAddonDeactivator(
                Capabilities.FluidNetwork.NETWORK,
                Capabilities.Fluid.PART);

        public static final AspectBuilder<ValueTypeBoolean.ValueBoolean, ValueTypeBoolean, Triple<PartTarget, IAspectProperties, Boolean>>
                BUILDER_BOOLEAN = AspectWriteBuilders.BUILDER_BOOLEAN.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("fluid").handle(AspectWriteBuilders.PROP_GET_BOOLEAN).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeInteger.ValueInteger, ValueTypeInteger, Triple<PartTarget, IAspectProperties, Integer>>
                BUILDER_INTEGER = AspectWriteBuilders.BUILDER_INTEGER.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("fluid").handle(AspectWriteBuilders.PROP_GET_INTEGER).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueObjectTypeFluidStack.ValueFluidStack, ValueObjectTypeFluidStack, Triple<PartTarget, IAspectProperties, FluidStack>>
                BUILDER_FLUIDSTACK = AspectWriteBuilders.BUILDER_FLUIDSTACK.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("fluid").handle(AspectWriteBuilders.PROP_GET_FLUIDSTACK).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeList.ValueList, ValueTypeList, Triple<PartTarget, IAspectProperties, ValueTypeList.ValueList>>
                BUILDER_LIST = AspectWriteBuilders.BUILDER_LIST.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("fluid").withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeOperator.ValueOperator, ValueTypeOperator, Triple<PartTarget, IAspectProperties, ValueTypeOperator.ValueOperator>>
                BUILDER_OPERATOR = AspectWriteBuilders.BUILDER_OPERATOR.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("fluid").withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeNbt.ValueNbt, ValueTypeNbt, Triple<PartTarget, IAspectProperties, Optional<Tag>>>
                BUILDER_NBT = AspectWriteBuilders.BUILDER_NBT.byMod(Reference.MOD_ID)
                .appendActivator(ACTIVATOR).appendDeactivator(DEACTIVATOR)
                .appendKind("fluid").handle(AspectWriteBuilders.PROP_GET_NBT).withProperties(PROPERTIES_CHANNEL);

        public static final Predicate<ValueTypeInteger.ValueInteger> VALIDATOR_INTEGER_MAXRATE =
                input -> input.getRawValue() <= GeneralConfig.fluidRateLimit;

        public static final IAspectPropertyTypeInstance<ValueTypeInteger, ValueTypeInteger.ValueInteger> PROP_RATE =
                new AspectPropertyTypeInstance<>(ValueTypes.INTEGER, "aspect.aspecttypes.integratedtunnels.integer.fluid.rate",
                        AspectReadBuilders.VALIDATOR_INTEGER_POSITIVE.and(VALIDATOR_INTEGER_MAXRATE));
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_CHECK_AMOUNT =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.fluid.checkamount");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_CHECK_NBT =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.fluid.checknbt");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_NBT_SUBSET =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.fluid.nbtsubset");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_NBT_SUPERSET =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.fluid.nbtsuperset");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_NBT_REQUIRE=
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.fluid.nbtrequire");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_NBT_RECURSIVE=
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.fluid.nbtrecursive");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_PREDICATE_SLOTBASED =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.fluid.predicateslotbased");

        public static final IAspectProperties PROPERTIES = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                //PROP_EXACTAMOUNT
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_AMOUNT
        ));
        public static final IAspectProperties PROPERTIES_RATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_RATE,
                //PROP_EXACTAMOUNT
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_AMOUNT
        ));
        public static final IAspectProperties PROPERTIES_RATEPREDICATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_RATE,
                //PROP_EXACTAMOUNT
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_CHECK_AMOUNT,
                PROP_PREDICATE_SLOTBASED
        ));
        public static final IAspectProperties PROPERTIES_RATECHECKS = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_BLACKLIST,
                PROP_EMPTYISANY,
                PROP_RATE,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                //PROP_EXACTAMOUNT,
                PROP_CHECK_AMOUNT,
                PROP_CHECK_NBT
        ));
        public static final IAspectProperties PROPERTIES_RATECHECKSCRAFT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_BLACKLIST,
                PROP_EMPTYISANY,
                PROP_RATE,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                //PROP_EXACTAMOUNT,
                PROP_CHECK_AMOUNT,
                PROP_CHECK_NBT,
                PROP_CRAFT
        ));
        public static final IAspectProperties PROPERTIES_RATECHECKSLIST = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_BLACKLIST,
                PROP_RATE,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                //PROP_EXACTAMOUNT,
                PROP_CHECK_AMOUNT,
                PROP_CHECK_NBT
        ));
        public static final IAspectProperties PROPERTIES_NBT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_RATE,
                PROP_PASSIVE_IO,
                PROP_PASSIVE_IO_IGNORE_FILTER,
                PROP_NBT_SUBSET,
                PROP_NBT_SUPERSET,
                PROP_NBT_REQUIRE,
                PROP_NBT_RECURSIVE
        ));
        public static final IAspectProperties PROPERTIES_FILTER = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_FILTER_APPLY_TO_INSERTIONS,
                PROP_FILTER_APPLY_TO_EXTRACTIONS,
                PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED
        ));
        public static final IAspectProperties PROPERTIES_FILTER_CHECKS = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_FILTER_APPLY_TO_INSERTIONS,
                PROP_FILTER_APPLY_TO_EXTRACTIONS,
                PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED,
                PROP_BLACKLIST,
                PROP_RATE,
                PROP_CHECK_AMOUNT,
                PROP_CHECK_NBT
        ));
        public static final IAspectProperties PROPERTIES_FILTER_NBT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_FILTER_APPLY_TO_INSERTIONS,
                PROP_FILTER_APPLY_TO_EXTRACTIONS,
                PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED,
                PROP_BLACKLIST,
                PROP_NBT_SUBSET,
                PROP_NBT_SUPERSET,
                PROP_NBT_REQUIRE,
                PROP_NBT_RECURSIVE
        ));
        static {
            PROPERTIES.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            //PROPERTIES.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES.setValue(PROP_CHECK_AMOUNT, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_RATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(1000));
            //PROPERTIES_RATE.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATE.setValue(PROP_CHECK_AMOUNT, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_RATEPREDICATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATEPREDICATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATEPREDICATE.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(1000));
            //PROPERTIES_RATEPREDICATE.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATEPREDICATE.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_RATEPREDICATE.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATEPREDICATE.setValue(PROP_CHECK_AMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATEPREDICATE.setValue(PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_RATECHECKS.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATECHECKS.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKS.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKS.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKS.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(1000));
            PROPERTIES_RATECHECKS.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKS.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            //PROPERTIES_RATECHECKS.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKS.setValue(PROP_CHECK_AMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKS.setValue(PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));

            PROPERTIES_RATECHECKSCRAFT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATECHECKSCRAFT.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSCRAFT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSCRAFT.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSCRAFT.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(1000));
            PROPERTIES_RATECHECKSCRAFT.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSCRAFT.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            //PROPERTIES_RATECHECKSCRAFT.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSCRAFT.setValue(PROP_CHECK_AMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSCRAFT.setValue(PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_RATECHECKSCRAFT.setValue(PROP_CRAFT, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_RATECHECKSLIST.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_RATECHECKSLIST.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSLIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSLIST.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(1000));
            //PROPERTIES_RATECHECKSLIST.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSLIST.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSLIST.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_RATECHECKSLIST.setValue(PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_RATECHECKSLIST.setValue(PROP_CHECK_AMOUNT, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_NBT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_NBT.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(1000));
            PROPERTIES_NBT.setValue(PROP_PASSIVE_IO, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_NBT.setValue(PROP_PASSIVE_IO_IGNORE_FILTER, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_NBT.setValue(PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_NBT.setValue(PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_NBT.setValue(PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_NBT.setValue(PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));

            PROPERTIES_FILTER.setValue(PROP_FILTER_APPLY_TO_INSERTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER.setValue(PROP_FILTER_APPLY_TO_EXTRACTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER.setValue(PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_FILTER_CHECKS.setValue(PROP_FILTER_APPLY_TO_INSERTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_FILTER_APPLY_TO_EXTRACTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_RATE, ValueTypeInteger.ValueInteger.of(1000));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_CHECK_AMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_FILTER_CHECKS.setValue(PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));

            PROPERTIES_FILTER_NBT.setValue(PROP_FILTER_APPLY_TO_INSERTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_NBT.setValue(PROP_FILTER_APPLY_TO_EXTRACTIONS, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_NBT.setValue(PROP_FILTER_ALLOW_ALL_IF_NOT_APPLIED, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_FILTER_NBT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_FILTER_NBT.setValue(PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_NBT.setValue(PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_NBT.setValue(PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_FILTER_NBT.setValue(PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));
        }

        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Boolean>, Triple<PartTarget, IAspectProperties, Integer>>
                PROP_BOOLEAN_GETRATE = input -> Triple.of(input.getLeft(), input.getMiddle(), input.getRight() ? input.getMiddle().getValue(PROP_RATE).getRawValue() : 0);
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Boolean>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<FluidStack, Integer>>>
                PROP_BOOLEAN_PREDICATE = input -> {
            IAspectProperties properties = input.getMiddle();
            // TODO: restore exact amount
            IngredientPredicate<FluidStack, Integer> fluidMatcher = new IngredientPredicate<FluidStack, Integer>(IngredientComponents.FLUIDSTACK, false, false, 0, properties.getValue(PROP_CHECK_AMOUNT).getRawValue()) {
                @Override
                public boolean test(FluidStack integer) {
                    return input.getRight();
                }
            };
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(fluidMatcher, fluidMatcher, -1));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Integer>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<FluidStack, Integer>>>
                PROP_INTEGER_FLUIDPREDICATE = input -> {
            // TODO: restore exact amount
            IngredientPredicate<FluidStack, Integer> fluidStackMatcher = TunnelFluidHelpers.matchAll(input.getRight(), input.getMiddle().getValue(PROP_CHECK_AMOUNT).getRawValue() || input.getMiddle().getValue(PROP_EXACTAMOUNT).getRawValue());
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(fluidStackMatcher, fluidStackMatcher, -1));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, FluidStack>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<FluidStack, Integer>>>
                PROP_FLUIDSTACK_FLUIDPREDICATE = input -> {
            IAspectProperties properties = input.getMiddle();
            int rate = properties.getValue(PROP_RATE).getRawValue();
            boolean checkAmount = properties.getValue(PROP_CHECK_AMOUNT).getRawValue();
            boolean exactAmount = properties.getValue(PROP_EXACTAMOUNT).getRawValue();
            boolean checkNbt = properties.getValue(PROP_CHECK_NBT).getRawValue();
            boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
            boolean checkFluid = true;
            FluidStack prototype = TunnelFluidHelpers.prototypeWithCount(input.getRight(), rate);

            // If the (original) prototype is empty, adjust match flags based on the empty behaviour
            if (input.getRight() == null) {
                IngredientPredicate.EmptyBehaviour emptyBehaviour = IngredientPredicate.EmptyBehaviour.fromBoolean(properties.getValue(PROP_EMPTYISANY).getRawValue());
                if (emptyBehaviour == IngredientPredicate.EmptyBehaviour.ANY) {
                    checkAmount = false;
                    checkNbt = false;
                    checkFluid = false;
                } else {
                    prototype = null;
                }
            }

            IngredientPredicate<FluidStack, Integer> ingredientPredicate = TunnelFluidHelpers.matchFluidStack(prototype, checkFluid, checkAmount, checkNbt, blacklist, exactAmount);
            return Triple.of(input.getLeft(), input.getMiddle(),
                    ChanneledTargetInformation.of(ingredientPredicate, ingredientPredicate, -1));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ValueTypeList.ValueList>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<FluidStack, Integer>>>
                PROP_FLUIDSTACKLIST_FLUIDPREDICATE = input -> {
            ValueTypeList.ValueList<ValueObjectTypeFluidStack, ValueObjectTypeFluidStack.ValueFluidStack> list = input.getRight();
            validateListValues(list, ValueTypes.OBJECT_FLUIDSTACK);

            IAspectProperties properties = input.getMiddle();
            int rate = properties.getValue(PROP_RATE).getRawValue();
            boolean checkAmount = properties.getValue(PROP_CHECK_AMOUNT).getRawValue();
            boolean exactAmount = properties.getValue(PROP_EXACTAMOUNT).getRawValue()
                    || checkAmount; // TODO: restore exact amount
            boolean checkNbt = properties.getValue(PROP_CHECK_NBT).getRawValue();
            boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
            IngredientPredicate<FluidStack, Integer> fluidStackMatcher = TunnelFluidHelpers.matchFluidStacks(list.getRawValue(), true, checkAmount, checkNbt, blacklist, rate, exactAmount);
            return Triple.of(input.getLeft(), input.getMiddle(),
                    ChanneledTargetInformation.of(fluidStackMatcher, fluidStackMatcher, -1));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ValueTypeOperator.ValueOperator>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<FluidStack, Integer>>>
                PROP_FLUIDSTACKPREDICATE_FLUIDPREDICATE = input -> {
            IOperator predicate = input.getRight().getRawValue();
            if (predicate.getInputTypes().length == 1
                    && ValueHelpers.correspondsTo(predicate.getInputTypes()[0], ValueTypes.OBJECT_FLUIDSTACK)
                    && ValueHelpers.correspondsTo(predicate.getOutputType(), ValueTypes.BOOLEAN)) {
                IAspectProperties properties = input.getMiddle();
                int rate = properties.getValue(PROP_RATE).getRawValue();
                boolean checkAmount = properties.getValue(PROP_CHECK_AMOUNT).getRawValue();
                boolean exactAmount = properties.getValue(PROP_EXACTAMOUNT).getRawValue()
                        || checkAmount; // TODO: restore exact amount
                IngredientPredicate<FluidStack, Integer> fluidStackMatcher = TunnelFluidHelpers.matchPredicate(input.getLeft(), predicate, rate, exactAmount);
                return Triple.of(input.getLeft(), input.getMiddle(),
                        ChanneledTargetInformation.of(fluidStackMatcher, fluidStackMatcher, -1));
            } else {
                Component current = ValueTypeOperator.getSignature(predicate);
                Component expected = ValueTypeOperator.getSignature(new IValueType[]{ValueTypes.OBJECT_FLUIDSTACK}, ValueTypes.BOOLEAN);
                throw new EvaluationException(Component.translatable(L10NValues.ASPECT_ERROR_INVALIDTYPE,
                        expected, current));
            }
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Optional<Tag>>, Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<FluidStack, Integer>>>
                PROP_NBT_FLUIDPREDICATE = input -> {
            IAspectProperties properties = input.getMiddle();
            Optional<Tag> tag = input.getRight();
            int rate = properties.getValue(PROP_RATE).getRawValue();
            boolean exactAmount = properties.getValue(PROP_EXACTAMOUNT).getRawValue();
            boolean subset = properties.getValue(PROP_NBT_SUBSET).getRawValue();
            boolean superset = properties.getValue(PROP_NBT_SUPERSET).getRawValue();
            boolean requireNbt = properties.getValue(PROP_NBT_REQUIRE).getRawValue();
            boolean recursive = properties.getValue(PROP_NBT_RECURSIVE).getRawValue();
            boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
            IngredientPredicate<FluidStack, Integer> fluidStackMatcher = TunnelFluidHelpers.matchNbt(tag, subset, superset, requireNbt, recursive, blacklist, rate, exactAmount);
            return Triple.of(input.getLeft(), input.getMiddle(), ChanneledTargetInformation.of(fluidStackMatcher, fluidStackMatcher, -1));
        };
        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<FluidStack, Integer>>, IFluidTarget>
                PROP_FLUIDTARGET = input -> IFluidTarget.ofCapabilityProvider(input.getRight().getTransfer(),
                input.getLeft(), input.getMiddle(), input.getRight().getIngredientPredicate());

        public static final IAspectValuePropagator<IFluidTarget, Void>
                PROP_EXPORT = input -> {
            // Save this filter into the part state to handle passive exports
            if (input.isPassiveIO()) {
                Predicate<FluidStack> passiveFilter = input.isPassiveIOIgnoreFilter() ? (fluidStack) -> true : input.getFluidStackMatcher();
                input.getPartStatePositionedAddon().setStorageFilter(new PositionedAddonsNetworkIngredientsFilter<>(
                        passiveFilter,
                        false,
                        true,
                        false
                ));
            }

            if (input.hasValidTarget()) {
                input.preTransfer();
                // For predicate-based matchers, make sure we can iterate over the contents in a slotted manner,
                // as the predicate must apply to each slotted ingredient.
                // Only do this for exporting, not for importing, as this would otherwise break round-robin imports.
                IIngredientComponentStorage<FluidStack, Integer> source = input.getFluidStackMatcher().hasMatchFlags() ? input.getFluidChannel() : input.getFluidChannelSlotted();
                TunnelHelpers.moveSingleStateOptimized(
                        input.getNetwork(),
                        input.getChanneledNetwork(),
                        input.getChannel(),
                        input.getConnection(),
                        source,
                        -1,
                        input.getStorage(),
                        -1,
                        input.getFluidStackMatcher(),
                        input.getPartTarget().getCenter(),
                        input.isCraftIfFailed()
                );
                input.postTransfer();
            }
            return null;
        };
        public static final IAspectValuePropagator<IFluidTarget, Void>
                PROP_IMPORT = input -> {
            // Save this filter into the part state to handle passive imports
            if (input.isPassiveIO()) {
                Predicate<FluidStack> passiveFilter = input.isPassiveIOIgnoreFilter() ? (fluidStack) -> true : input.getFluidStackMatcher();
                input.getPartStatePositionedAddon().setStorageFilter(new PositionedAddonsNetworkIngredientsFilter<>(
                        passiveFilter,
                        true,
                        false,
                        false
                ));
            }

            if (input.hasValidTarget()) {
                input.preTransfer();
                TunnelHelpers.moveSingleStateOptimized(
                        input.getNetwork(),
                        input.getChanneledNetwork(),
                        input.getChannel(),
                        input.getConnection(),
                        input.getStorage(),
                        -1,
                        input.getFluidChannel(),
                        -1,
                        input.getFluidStackMatcher(),
                        input.getPartTarget().getCenter(),
                        false
                );
                input.postTransfer();
            }
            return null;
        };

    }

    public static final class World {

        public static final AspectBuilder<ValueObjectTypeBlock.ValueBlock, ValueObjectTypeBlock, Triple<PartTarget, IAspectProperties, ValueObjectTypeBlock.ValueBlock>>
                BUILDER_BLOCK_BASE = AspectWriteBuilders.getValue(AspectBuilder.forWriteType(ValueTypes.OBJECT_BLOCK)).withProperties(PROPERTIES_CHANNEL);

        public static final AspectBuilder<ValueTypeBoolean.ValueBoolean, ValueTypeBoolean, Triple<PartTarget, IAspectProperties, Boolean>>
                BUILDER_BOOLEAN = AspectWriteBuilders.BUILDER_BOOLEAN.byMod(Reference.MOD_ID)
                .appendKind("world").handle(AspectWriteBuilders.PROP_GET_BOOLEAN).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeInteger.ValueInteger, ValueTypeInteger, Triple<PartTarget, IAspectProperties, Integer>>
                BUILDER_INTEGER = AspectWriteBuilders.BUILDER_INTEGER.byMod(Reference.MOD_ID)
                .appendKind("world").handle(AspectWriteBuilders.PROP_GET_INTEGER).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeLong.ValueLong, ValueTypeLong, Triple<PartTarget, IAspectProperties, Long>>
                BUILDER_LONG = TunnelAspectWriteBuilders.BUILDER_LONG.byMod(Reference.MOD_ID)
                .appendKind("world").handle(AspectWriteBuilders.PROP_GET_LONG).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueObjectTypeItemStack.ValueItemStack, ValueObjectTypeItemStack, Triple<PartTarget, IAspectProperties, ItemStack>>
                BUILDER_ITEMSTACK = AspectWriteBuilders.BUILDER_ITEMSTACK.byMod(Reference.MOD_ID)
                .appendKind("world").handle(AspectWriteBuilders.PROP_GET_ITEMSTACK).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueObjectTypeBlock.ValueBlock, ValueObjectTypeBlock, Triple<PartTarget, IAspectProperties, BlockState>>
                BUILDER_BLOCK = BUILDER_BLOCK_BASE.byMod(Reference.MOD_ID)
                .appendKind("world").handle(AspectWriteBuilders.PROP_GET_BLOCK).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueObjectTypeFluidStack.ValueFluidStack, ValueObjectTypeFluidStack, Triple<PartTarget, IAspectProperties, FluidStack>>
                BUILDER_FLUIDSTACK = AspectWriteBuilders.BUILDER_FLUIDSTACK.byMod(Reference.MOD_ID)
                .appendKind("world").handle(AspectWriteBuilders.PROP_GET_FLUIDSTACK).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeList.ValueList, ValueTypeList, Triple<PartTarget, IAspectProperties, ValueTypeList.ValueList>>
                BUILDER_LIST = AspectWriteBuilders.BUILDER_LIST.byMod(Reference.MOD_ID)
                .appendKind("world").withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeOperator.ValueOperator, ValueTypeOperator, Triple<PartTarget, IAspectProperties, ValueTypeOperator.ValueOperator>>
                BUILDER_OPERATOR = AspectWriteBuilders.BUILDER_OPERATOR.byMod(Reference.MOD_ID)
                .appendKind("world").withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeNbt.ValueNbt, ValueTypeNbt, Triple<PartTarget, IAspectProperties, Optional<Tag>>>
                BUILDER_NBT = AspectWriteBuilders.BUILDER_NBT.byMod(Reference.MOD_ID)
                .appendKind("world").handle(AspectWriteBuilders.PROP_GET_NBT).withProperties(PROPERTIES_CHANNEL);

        public static final Predicate<ValueTypeDouble.ValueDouble> VALIDATOR_DOUBLE_ANGLE =
                input -> input.getRawValue() >= -180D && input.getRawValue() <= 180F;
        public static final Predicate<ValueTypeDouble.ValueDouble> VALIDATOR_DOUBLE_OFFSET =
                input -> input.getRawValue() >= 0.0D && input.getRawValue() <= 1.01F;

        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_BLOCK_UPDATE =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.world.blockupdate");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_HAND_RIGHT =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.world.righthand");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_SILK_TOUCH =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.world.silktouch");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_IGNORE_REPLACABLE =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.world.ignorereplacable");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_BREAK_ON_NO_DROPS =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.world.breaknodrops");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_MATCH_BLOCK =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.world.matchblock");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_IGNORE_PICK_UP_DELAY =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.world.ignorepickupdelay");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_DISPENSE =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.world.dispense");
        public static final IAspectPropertyTypeInstance<ValueTypeDouble, ValueTypeDouble.ValueDouble> PROP_OFFSET_X =
                new AspectPropertyTypeInstance<>(ValueTypes.DOUBLE, "aspect.aspecttypes.integratedtunnels.double.world.offsetx", VALIDATOR_DOUBLE_OFFSET);
        public static final IAspectPropertyTypeInstance<ValueTypeDouble, ValueTypeDouble.ValueDouble> PROP_OFFSET_Y =
                new AspectPropertyTypeInstance<>(ValueTypes.DOUBLE, "aspect.aspecttypes.integratedtunnels.double.world.offsety", VALIDATOR_DOUBLE_OFFSET);
        public static final IAspectPropertyTypeInstance<ValueTypeDouble, ValueTypeDouble.ValueDouble> PROP_OFFSET_Z =
                new AspectPropertyTypeInstance<>(ValueTypes.DOUBLE, "aspect.aspecttypes.integratedtunnels.double.world.offsetz", VALIDATOR_DOUBLE_OFFSET);
        public static final IAspectPropertyTypeInstance<ValueTypeInteger, ValueTypeInteger.ValueInteger> PROP_LIFESPAN =
                new AspectPropertyTypeInstance<>(ValueTypes.INTEGER, "aspect.aspecttypes.integratedtunnels.boolean.world.lifespan", AspectReadBuilders.VALIDATOR_INTEGER_POSITIVE);
        public static final IAspectPropertyTypeInstance<ValueTypeInteger, ValueTypeInteger.ValueInteger> PROP_DELAY_BEFORE_PICKUP =
                new AspectPropertyTypeInstance<>(ValueTypes.INTEGER, "aspect.aspecttypes.integratedtunnels.boolean.world.delaybeforepickup", AspectReadBuilders.VALIDATOR_INTEGER_POSITIVE);
        public static final IAspectPropertyTypeInstance<ValueTypeDouble, ValueTypeDouble.ValueDouble> PROP_VELOCITY =
                new AspectPropertyTypeInstance<>(ValueTypes.DOUBLE, "aspect.aspecttypes.integratedtunnels.double.world.velocity",
                        input -> input.getRawValue() >= 0 && input.getRawValue() <= 25D);
        public static final IAspectPropertyTypeInstance<ValueTypeDouble, ValueTypeDouble.ValueDouble> PROP_YAW =
                new AspectPropertyTypeInstance<>(ValueTypes.DOUBLE, "aspect.aspecttypes.integratedtunnels.double.world.yaw", VALIDATOR_DOUBLE_ANGLE);
        public static final IAspectPropertyTypeInstance<ValueTypeDouble, ValueTypeDouble.ValueDouble> PROP_PITCH =
                new AspectPropertyTypeInstance<>(ValueTypes.DOUBLE, "aspect.aspecttypes.integratedtunnels.double.world.pitch", VALIDATOR_DOUBLE_ANGLE);
        public static final IAspectPropertyTypeInstance<ValueTypeInteger, ValueTypeInteger.ValueInteger> PROPERTY_ENTITYINDEX =
                new AspectPropertyTypeInstance<>(ValueTypes.INTEGER, "aspect.aspecttypes.integratedtunnels.integer.entityindex");

        public static final class Energy {

            public static final IAspectProperties PROPERTIES = TunnelAspectWriteBuilders.Energy.PROPERTIES_RATE.clone();
            static {
                PROPERTIES.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES.removeValue(PROP_PASSIVE_IO);
                PROPERTIES.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);
            }
            public static final IAspectProperties PROPERTIES_ENTITY = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    //PROP_EXACTAMOUNT,
                    World.PROPERTY_ENTITYINDEX
            ));
            public static final IAspectProperties PROPERTIES_ENTITYCRAFT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    //PROP_EXACTAMOUNT,
                    World.PROPERTY_ENTITYINDEX,
                    PROP_CRAFT
            ));
            static {
                PROPERTIES_ENTITY.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                //PROPERTIES_ENTITY.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITY.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));

                PROPERTIES_ENTITYCRAFT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                //PROPERTIES_ENTITYCRAFT.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYCRAFT.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_ENTITYCRAFT.setValue(PROP_CRAFT, ValueTypeBoolean.ValueBoolean.of(false));
            }

            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Long>, IEnergyTarget>
                    PROP_ENTITY_ENERGYTARGET = input -> {
                PartTarget partTarget = input.getLeft();
                IAspectProperties properties = input.getMiddle();
                long amount = input.getRight();
                int entityIndex = properties.getValue(World.PROPERTY_ENTITYINDEX).getRawValue();

                Entity entity = getEntity(partTarget.getTarget(), entityIndex);
                return IEnergyTarget.ofEntity(partTarget, entity, properties, amount);
            };
        }

        public static final class Item {

            public static final IAspectProperties PROPERTIES_ENTITYITEM_PICK_UP_NORATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    //PROP_EXACTAMOUNT,
                    TunnelAspectWriteBuilders.Item.PROP_CHECK_STACKSIZE,
                    TunnelAspectWriteBuilders.Item.PROP_CHECK_NBT,
                    PROP_IGNORE_PICK_UP_DELAY
            ));
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    //PROP_EXACTAMOUNT,
                    PROP_DISPENSE,
                    PROP_OFFSET_X,
                    PROP_OFFSET_Y,
                    PROP_OFFSET_Z,
                    PROP_LIFESPAN,
                    PROP_DELAY_BEFORE_PICKUP,
                    PROP_VELOCITY,
                    PROP_YAW,
                    PROP_PITCH
            ));
            static {
                PROPERTIES_ENTITYITEM_PICK_UP_NORATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ENTITYITEM_PICK_UP_NORATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                //PROPERTIES_ENTITYITEM_PICK_UP_NORATE.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PICK_UP_NORATE.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PICK_UP_NORATE.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PICK_UP_NORATE.setValue(PROP_IGNORE_PICK_UP_DELAY, ValueTypeBoolean.ValueBoolean.of(true));

                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                //PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_DISPENSE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_OFFSET_X, ValueTypeDouble.ValueDouble.of(0.5D));
                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_OFFSET_Y, ValueTypeDouble.ValueDouble.of(0.5D));
                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_OFFSET_Z, ValueTypeDouble.ValueDouble.of(0.5D));
                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_LIFESPAN, ValueTypeInteger.ValueInteger.of(6000));
                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_DELAY_BEFORE_PICKUP, ValueTypeInteger.ValueInteger.of(10));
                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_VELOCITY, ValueTypeDouble.ValueDouble.of(0.1D));
                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_YAW, ValueTypeDouble.ValueDouble.of(0D));
                PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.setValue(PROP_PITCH, ValueTypeDouble.ValueDouble.of(0D));
            }
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PICK_UP = PROPERTIES_ENTITYITEM_PICK_UP_NORATE.clone();
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PLACE_NORATE = PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.clone();
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PLACE_NOCHECKS = PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.clone();
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PLACE_NOCHECKSPREDICATE = PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.clone();
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PLACE_NBT = PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.clone();
            public static final IAspectProperties PROPERTIES_ENTITYITEMCRAFT_PLACE = PROPERTIES_ENTITYITEM_PLACE_NORATE_NOCHECKS.clone();
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKS = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    //PROP_EXACTAMOUNT,
                    PROP_IGNORE_PICK_UP_DELAY,
                    TunnelAspectWriteBuilders.Item.PROP_RATE
            ));
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKSPREDICATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    //PROP_EXACTAMOUNT,
                    PROP_IGNORE_PICK_UP_DELAY,
                    TunnelAspectWriteBuilders.Item.PROP_RATE,
                    TunnelAspectWriteBuilders.Item.PROP_PREDICATE_SLOTBASED
            ));
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PICK_UP_NORATE_NOCHECKS = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    //PROP_EXACTAMOUNT,
                    PROP_IGNORE_PICK_UP_DELAY
            ));
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PICK_UP_NBT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLACKLIST,
                    PROP_IGNORE_PICK_UP_DELAY,
                    TunnelAspectWriteBuilders.Item.PROP_RATE
            ));
            static {
                PROPERTIES_ENTITYITEM_PICK_UP.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
                PROPERTIES_ENTITYITEM_PICK_UP.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PICK_UP.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PICK_UP.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PICK_UP.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKS.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKS.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                //PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKS.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKS.setValue(PROP_IGNORE_PICK_UP_DELAY, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKS.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(64));

                PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKSPREDICATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKSPREDICATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                //PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKSPREDICATE.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKSPREDICATE.setValue(PROP_IGNORE_PICK_UP_DELAY, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKSPREDICATE.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
                PROPERTIES_ENTITYITEM_PICK_UP_NOCHECKSPREDICATE.setValue(TunnelAspectWriteBuilders.Item.PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_ENTITYITEM_PICK_UP_NORATE_NOCHECKS.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ENTITYITEM_PICK_UP_NORATE_NOCHECKS.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                //PROPERTIES_ENTITYITEM_PICK_UP_NORATE_NOCHECKS.setValue(PROP_EXACTAMOUNT, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PICK_UP_NORATE_NOCHECKS.setValue(PROP_IGNORE_PICK_UP_DELAY, ValueTypeBoolean.ValueBoolean.of(true));

                PROPERTIES_ENTITYITEM_PICK_UP_NBT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ENTITYITEM_PICK_UP_NBT.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PICK_UP_NBT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PICK_UP_NBT.setValue(PROP_IGNORE_PICK_UP_DELAY, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PICK_UP_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
                PROPERTIES_ENTITYITEM_PICK_UP_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PICK_UP_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PICK_UP_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PICK_UP_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));

                PROPERTIES_ENTITYITEMCRAFT_PLACE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ENTITYITEMCRAFT_PLACE.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
                PROPERTIES_ENTITYITEMCRAFT_PLACE.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEMCRAFT_PLACE.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEMCRAFT_PLACE.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEMCRAFT_PLACE.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEMCRAFT_PLACE.setValue(PROP_CRAFT, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_ENTITYITEM_PLACE_NORATE.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PLACE_NORATE.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));

                PROPERTIES_ENTITYITEM_PLACE_NOCHECKS.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(64));

                PROPERTIES_ENTITYITEM_PLACE_NOCHECKSPREDICATE.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
                PROPERTIES_ENTITYITEM_PLACE_NOCHECKSPREDICATE.setValue(TunnelAspectWriteBuilders.Item.PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_ENTITYITEM_PLACE_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(64));
                PROPERTIES_ENTITYITEM_PLACE_NBT.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PLACE_NBT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ENTITYITEM_PLACE_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PLACE_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PLACE_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ENTITYITEM_PLACE_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));
            }
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PICK_UPLIST = PROPERTIES_ENTITYITEM_PICK_UP.clone();
            public static final IAspectProperties PROPERTIES_ENTITYITEM_PLACELIST = PROPERTIES_ENTITYITEMCRAFT_PLACE.clone();
            static {
                PROPERTIES_ENTITYITEM_PICK_UPLIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_ENTITYITEM_PLACELIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            }
            public static final IAspectProperties PROPERTIES_RATESLOT = TunnelAspectWriteBuilders.Item.PROPERTIES_RATESLOT.clone();
            public static final IAspectProperties PROPERTIES_RATESLOTPREDICATE = TunnelAspectWriteBuilders.Item.PROPERTIES_RATESLOTPREDICATE.clone();
            public static final IAspectProperties PROPERTIES_SLOT = TunnelAspectWriteBuilders.Item.PROPERTIES_SLOT.clone();
            public static final IAspectProperties PROPERTIES_RATE = TunnelAspectWriteBuilders.Item.PROPERTIES_RATE.clone();
            public static final IAspectProperties PROPERTIES_RATESLOTCHECKS = TunnelAspectWriteBuilders.Item.PROPERTIES_RATESLOTCHECKS.clone();
            public static final IAspectProperties PROPERTIES_RATESLOTCHECKSPREDICATE = TunnelAspectWriteBuilders.Item.PROPERTIES_RATESLOTCHECKS.clone();
            public static final IAspectProperties PROPERTIES_RATESLOTCHECKSCRAFT = TunnelAspectWriteBuilders.Item.PROPERTIES_RATESLOTCHECKSCRAFT.clone();
            public static final IAspectProperties PROPERTIES_NBT = TunnelAspectWriteBuilders.Item.PROPERTIES_NBT.clone();
            static {
                PROPERTIES_RATESLOT.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATESLOT.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATESLOT.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_RATESLOTPREDICATE.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATESLOTPREDICATE.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATESLOTPREDICATE.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);
                PROPERTIES_RATESLOTPREDICATE.setValue(TunnelAspectWriteBuilders.Item.PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_SLOT.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_SLOT.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_SLOT.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_RATE.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATE.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATE.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_RATESLOTCHECKS.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATESLOTCHECKS.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_RATESLOTCHECKS.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_RATESLOTCHECKS.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATESLOTCHECKS.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_RATESLOTCHECKSPREDICATE.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATESLOTCHECKSPREDICATE.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_RATESLOTCHECKSPREDICATE.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_RATESLOTCHECKSPREDICATE.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATESLOTCHECKSPREDICATE.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);
                PROPERTIES_RATESLOTCHECKSPREDICATE.setValue(TunnelAspectWriteBuilders.Item.PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_RATESLOTCHECKSCRAFT.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATESLOTCHECKSCRAFT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_RATESLOTCHECKSCRAFT.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATESLOTCHECKSCRAFT.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_NBT.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_NBT.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_NBT.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);
            }
            public static final IAspectProperties PROPERTIES_RATESLOTCHECKSLIST = PROPERTIES_RATESLOTCHECKS.clone();
            static {
                PROPERTIES_RATESLOTCHECKSLIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
            }

            public static <T> IAspectValuePropagator<Triple<PartTarget, IAspectProperties, T>, Triple<PartTarget, IAspectProperties, T>>
            ignoreStackSize() {
                return input -> {
                    IAspectProperties aspectProperties = input.getMiddle().clone();
                    aspectProperties.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
                    aspectProperties.setValue(TunnelAspectWriteBuilders.Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(1));
                    return Triple.of(input.getLeft(), aspectProperties, input.getRight());
                };
            }
            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Boolean>, IItemTarget>
                    PROP_BOOLEAN_ITEMTARGET = input -> {
                IngredientPredicate<ItemStack, Integer> itemMatcher = input.getRight() ? TunnelItemHelpers.matchAll(64, false) : TunnelItemHelpers.MATCH_NONE;
                return IItemTarget.ofBlock(itemMatcher,
                        input.getLeft(), input.getMiddle(),
                        itemMatcher,
                        input.getMiddle().getValue(TunnelAspectWriteBuilders.Item.PROP_SLOT).getRawValue());
            };

            public static IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>, IItemTarget>
            newPropEntityItemItemTarget(final boolean doImport) {
                return input -> {
                    PartTarget partTarget = input.getLeft();
                    IAspectProperties properties = input.getMiddle();
                    IngredientPredicate<ItemStack, Integer> itemStackMatcher = input.getRight().getIngredientPredicate();

                    PartPos center = partTarget.getCenter();
                    PartPos target = partTarget.getTarget();
                    INetwork network = IChanneledTarget.getNetworkChecked(center);
                    IIngredientComponentStorage<ItemStack, Integer> itemStorage;
                    ITunnelTransfer transfer;
                    if (doImport) {
                        boolean ignorePickupDelay = properties.getValue(PROP_IGNORE_PICK_UP_DELAY).getRawValue();
                        itemStorage = new ItemHandlerWorldEntityImportWrapper((ServerLevel) target.getPos().getLevel(true),
                                target.getPos().getBlockPos(), target.getSide(), ignorePickupDelay
                        );
                        transfer = new TunnelTransferComposite(
                                input.getRight().getTransfer(),
                                new TunnelTransferEntities(((ItemHandlerWorldEntityImportWrapper) itemStorage).getEntities())
                        );
                    } else {
                        double offsetX = properties.getValue(PROP_OFFSET_X).getRawValue();
                        double offsetY = properties.getValue(PROP_OFFSET_Y).getRawValue();
                        double offsetZ = properties.getValue(PROP_OFFSET_Z).getRawValue();
                        int lifespan = properties.getValue(PROP_LIFESPAN).getRawValue();
                        int delayBeforePickup = properties.getValue(PROP_DELAY_BEFORE_PICKUP).getRawValue();
                        Direction facing = center.getSide();
                        double velocity = properties.getValue(PROP_VELOCITY).getRawValue();
                        double yaw = properties.getValue(PROP_YAW).getRawValue();
                        double pitch = properties.getValue(PROP_PITCH).getRawValue();
                        boolean dispense = properties.getValue(PROP_DISPENSE).getRawValue();
                        int channel = properties.getValue(PROP_CHANNEL).getRawValue();
                        itemStorage = new ItemHandlerWorldEntityExportWrapper(
                                (ServerLevel) target.getPos().getLevel(true),
                                target.getPos().getBlockPos(), offsetX, offsetY, offsetZ,
                                lifespan, delayBeforePickup, facing, velocity, yaw, pitch,
                                dispense, network.getCapability(Capabilities.ItemNetwork.NETWORK).orElse(null).getChannel(channel)
                        );
                        transfer = input.getRight().getTransfer();
                    }
                    return IItemTarget.ofStorage(transfer, network, partTarget, properties, itemStackMatcher, itemStorage, -1);
                };
            }

            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>, IItemTarget>
                    PROP_ENTITYITEM_ITEMTARGET_IMPORT = newPropEntityItemItemTarget(true);
            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>, IItemTarget>
                    PROP_ENTITYITEM_ITEMTARGET_EXPORT = newPropEntityItemItemTarget(false);

            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>, IItemTarget>
                    PROP_ENTITY_ITEMTARGET = input -> {
                PartTarget partTarget = input.getLeft();
                IAspectProperties properties = input.getMiddle();
                IngredientPredicate<ItemStack, Integer> itemStackMatcher = input.getRight().getIngredientPredicate();
                int entityIndex = properties.getValue(World.PROPERTY_ENTITYINDEX).getRawValue();

                Entity entity = getEntity(partTarget.getTarget(), entityIndex);
                ITunnelTransfer transfer = new TunnelTransferComposite(
                        input.getRight().getTransfer(),
                        new TunnelTransferEntity(entity)
                );
                return IItemTarget.ofEntity(transfer, partTarget, entity, properties, itemStackMatcher,  input.getRight().getSlot());
            };

        }

        public static final class Fluid {

            public static final IAspectProperties PROPERTIES_CHANNELPREDICATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    TunnelAspectWriteBuilders.Fluid.PROP_PREDICATE_SLOTBASED
            ));
            public static final IAspectProperties PROPERTIES_UPDATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLOCK_UPDATE,
                    PROP_IGNORE_REPLACABLE
            ));
            public static final IAspectProperties PROPERTIES_UPDATEPREDICATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLOCK_UPDATE,
                    PROP_IGNORE_REPLACABLE,
                    TunnelAspectWriteBuilders.Fluid.PROP_PREDICATE_SLOTBASED
            ));
            public static final IAspectProperties PROPERTIES_FLUIDCRAFT_UPDATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLACKLIST,
                    PROP_EMPTYISANY,
                    TunnelAspectWriteBuilders.Fluid.PROP_CHECK_NBT,
                    PROP_BLOCK_UPDATE,
                    PROP_IGNORE_REPLACABLE,
                    PROP_CRAFT
            ));
            public static final IAspectProperties PROPERTIES_FLUIDLIST_UPDATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLACKLIST,
                    TunnelAspectWriteBuilders.Fluid.PROP_CHECK_NBT,
                    PROP_BLOCK_UPDATE,
                    PROP_IGNORE_REPLACABLE
            ));
            public static final IAspectProperties PROPERTIES_FLUID = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_EMPTYISANY,
                    TunnelAspectWriteBuilders.Fluid.PROP_CHECK_NBT
            ));
            public static final IAspectProperties PROPERTIES_FLUIDLIST = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLACKLIST,
                    TunnelAspectWriteBuilders.Fluid.PROP_CHECK_NBT
            ));
            public static final IAspectProperties PROPERTIES_NBT_UPDATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_BLOCK_UPDATE,
                    PROP_IGNORE_REPLACABLE,
                    TunnelAspectWriteBuilders.Fluid.PROP_NBT_SUBSET,
                    TunnelAspectWriteBuilders.Fluid.PROP_NBT_SUPERSET,
                    TunnelAspectWriteBuilders.Fluid.PROP_NBT_REQUIRE,
                    TunnelAspectWriteBuilders.Fluid.PROP_NBT_RECURSIVE
            ));
            public static final IAspectProperties PROPERTIES_NBT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    TunnelAspectWriteBuilders.Fluid.PROP_NBT_SUBSET,
                    TunnelAspectWriteBuilders.Fluid.PROP_NBT_SUPERSET,
                    TunnelAspectWriteBuilders.Fluid.PROP_NBT_REQUIRE,
                    TunnelAspectWriteBuilders.Fluid.PROP_NBT_RECURSIVE
            ));
            public static final IAspectProperties PROPERTIES_RATE = TunnelAspectWriteBuilders.Fluid.PROPERTIES_RATE.clone();
            public static final IAspectProperties PROPERTIES_RATEPREDICATE = TunnelAspectWriteBuilders.Fluid.PROPERTIES_RATE.clone();
            public static final IAspectProperties PROPERTIES_RATECHECKS = TunnelAspectWriteBuilders.Fluid.PROPERTIES_RATECHECKS.clone();
            public static final IAspectProperties PROPERTIES_RATECHECKSCRAFT = TunnelAspectWriteBuilders.Fluid.PROPERTIES_RATECHECKSCRAFT.clone();
            public static final IAspectProperties PROPERTIES_RATECHECKSLIST = TunnelAspectWriteBuilders.Fluid.PROPERTIES_RATECHECKSLIST.clone();

            static {
                PROPERTIES_CHANNEL.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_CHANNEL.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_CHANNELPREDICATE.setValue(TunnelAspectWriteBuilders.Fluid.PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_UPDATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_UPDATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_UPDATE.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_UPDATE.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_UPDATE.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_UPDATE.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_UPDATEPREDICATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_UPDATEPREDICATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_UPDATEPREDICATE.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_UPDATEPREDICATE.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_UPDATEPREDICATE.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_UPDATEPREDICATE.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);
                PROPERTIES_UPDATEPREDICATE.setValue(TunnelAspectWriteBuilders.Fluid.PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_FLUIDCRAFT_UPDATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_FLUIDCRAFT_UPDATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDCRAFT_UPDATE.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDCRAFT_UPDATE.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDCRAFT_UPDATE.setValue(TunnelAspectWriteBuilders.Fluid.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_FLUIDCRAFT_UPDATE.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDCRAFT_UPDATE.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDCRAFT_UPDATE.setValue(PROP_CRAFT, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDCRAFT_UPDATE.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_FLUIDCRAFT_UPDATE.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_FLUIDLIST_UPDATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_FLUIDLIST_UPDATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDLIST_UPDATE.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDLIST_UPDATE.setValue(TunnelAspectWriteBuilders.Fluid.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_FLUIDLIST_UPDATE.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDLIST_UPDATE.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDLIST_UPDATE.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_FLUIDLIST_UPDATE.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_FLUID.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_FLUID.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUID.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUID.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUID.setValue(TunnelAspectWriteBuilders.Fluid.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_FLUID.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_FLUID.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_FLUIDLIST.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_FLUIDLIST.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDLIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_FLUIDLIST.setValue(TunnelAspectWriteBuilders.Fluid.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_FLUIDLIST.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_FLUIDLIST.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_RATE.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATE.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATE.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_RATEPREDICATE.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATEPREDICATE.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATEPREDICATE.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);
                PROPERTIES_RATEPREDICATE.setValue(TunnelAspectWriteBuilders.Fluid.PROP_PREDICATE_SLOTBASED, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_RATECHECKS.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATECHECKS.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_RATECHECKS.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATECHECKS.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_RATECHECKSCRAFT.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATECHECKSCRAFT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_RATECHECKSCRAFT.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATECHECKSCRAFT.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_RATECHECKSLIST.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(0));
                PROPERTIES_RATECHECKSLIST.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_RATECHECKSLIST.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_NBT_UPDATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_NBT_UPDATE.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_NBT_UPDATE.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_NBT_UPDATE.setValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_NBT_UPDATE.setValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_NBT_UPDATE.setValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_NBT_UPDATE.setValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_NBT_UPDATE.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_NBT_UPDATE.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);

                PROPERTIES_NBT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_NBT.setValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_NBT.setValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_NBT.setValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_NBT.setValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_NBT.removeValue(PROP_PASSIVE_IO);
                PROPERTIES_NBT.removeValue(PROP_PASSIVE_IO_IGNORE_FILTER);
            }

            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Boolean>, IFluidTarget>
                    PROP_BOOLEAN_FLUIDTARGET = input -> {
                IngredientPredicate<FluidStack, Integer> fluidStackPredicate = input.getRight() ? TunnelFluidHelpers
                        .matchAll(IModHelpersNeoForge.get().getFluidHelpers().getBucketVolume(), false)
                        : TunnelFluidHelpers.MATCH_NONE;
                return IFluidTarget.ofCapabilityProvider(
                        fluidStackPredicate,
                        input.getLeft(),
                        input.getMiddle(),
                        fluidStackPredicate);
            };
            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, FluidStack>, IFluidTarget>
                    PROP_FLUIDSTACK_FLUIDTARGET = input -> {
                IAspectProperties properties = input.getMiddle();
                boolean checkNbt = properties.getValue(TunnelAspectWriteBuilders.Fluid.PROP_CHECK_NBT).getRawValue();
                boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
                int amount = IModHelpersNeoForge.get().getFluidHelpers().getBucketVolume();
                FluidStack prototype = TunnelFluidHelpers.prototypeWithCount(input.getRight(), amount);
                boolean checkFluid = true;

                // If the (original) prototype is empty, adjust match flags based on the empty behaviour
                if (input.getRight() == null) {
                    IngredientPredicate.EmptyBehaviour emptyBehaviour = IngredientPredicate.EmptyBehaviour.fromBoolean(properties.getValue(PROP_EMPTYISANY).getRawValue());
                    if (emptyBehaviour == IngredientPredicate.EmptyBehaviour.ANY) {
                        checkNbt = false;
                        checkFluid = false;
                    } else {
                        prototype = null;
                    }
                }

                IngredientPredicate<FluidStack, Integer> fluidStackPredicate = TunnelFluidHelpers.matchFluidStack(prototype, checkFluid, false, checkNbt, blacklist, true);
                return IFluidTarget.ofBlock(fluidStackPredicate, input.getLeft(), input.getMiddle(), fluidStackPredicate);
            };
            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ValueTypeList.ValueList>, IFluidTarget>
                    PROP_FLUIDSTACKLIST_FLUIDTARGET = input -> {
                ValueTypeList.ValueList list = input.getRight();
                validateListValues(list, ValueTypes.OBJECT_FLUIDSTACK);

                IAspectProperties properties = input.getMiddle();
                boolean checkNbt = properties.getValue(TunnelAspectWriteBuilders.Fluid.PROP_CHECK_NBT).getRawValue();
                boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
                IngredientPredicate<FluidStack, Integer> fluidStackPredicate = TunnelFluidHelpers.matchFluidStacks(list.getRawValue(), true, false, checkNbt, blacklist, IModHelpersNeoForge.get().getFluidHelpers().getBucketVolume(), true);
                return IFluidTarget.ofBlock(fluidStackPredicate, input.getLeft(), input.getMiddle(), fluidStackPredicate);
            };
            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ValueTypeOperator.ValueOperator>, IFluidTarget>
                    PROP_FLUIDSTACKPREDICATE_FLUIDTARGET = input -> {
                IOperator predicate = input.getRight().getRawValue();
                if (predicate.getInputTypes().length == 1
                        && ValueHelpers.correspondsTo(predicate.getInputTypes()[0], ValueTypes.OBJECT_FLUIDSTACK)
                        && ValueHelpers.correspondsTo(predicate.getOutputType(), ValueTypes.BOOLEAN)) {
                    IngredientPredicate<FluidStack, Integer> fluidStackPredicate = TunnelFluidHelpers.matchPredicate(input.getLeft(), predicate,
                            IModHelpersNeoForge.get().getFluidHelpers().getBucketVolume(), true);
                    return IFluidTarget.ofBlock(fluidStackPredicate, input.getLeft(), input.getMiddle(), fluidStackPredicate);
                } else {
                    Component current = ValueTypeOperator.getSignature(predicate);
                    Component expected = ValueTypeOperator.getSignature(new IValueType[]{ValueTypes.OBJECT_FLUIDSTACK}, ValueTypes.BOOLEAN);
                    throw new EvaluationException(Component.translatable(L10NValues.ASPECT_ERROR_INVALIDTYPE,
                            expected, current));
                }
            };
            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Optional<Tag>>, IFluidTarget>
                    PROP_NBT_FLUIDTARGET = input -> {
                IAspectProperties properties = input.getMiddle();
                Optional<Tag> tag = input.getRight();
                boolean subset = properties.getValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_SUBSET).getRawValue();
                boolean superset = properties.getValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_SUPERSET).getRawValue();
                boolean requireNbt = properties.getValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_REQUIRE).getRawValue();
                boolean recursive = properties.getValue(TunnelAspectWriteBuilders.Fluid.PROP_NBT_RECURSIVE).getRawValue();
                boolean blacklist = properties.getValue(PROP_BLACKLIST).getRawValue();
                IngredientPredicate<FluidStack, Integer> fluidStackMatcher = TunnelFluidHelpers.matchNbt(tag, subset, superset, requireNbt, recursive, blacklist, IModHelpersNeoForge.get().getFluidHelpers().getBucketVolume(), true);
                return IFluidTarget.ofBlock(fluidStackMatcher, input.getLeft(), input.getMiddle(), fluidStackMatcher);
            };

            public static final IAspectValuePropagator<IFluidTarget, Void>
                    PROP_FLUIDSTACK_EXPORT = input -> {
                PartPos target = input.getPartTarget().getTarget();
                final DimPos pos = target.getPos();
                if (pos.isLoaded() && input.getChanneledNetwork() != null) {
                    IIngredientComponentStorage<FluidStack, Integer> fluidChannel = input.getFluidChannel();
                    input.preTransfer();
                    TunnelFluidHelpers.placeFluids(
                            input.getNetwork(),
                            input.getChanneledNetwork(),
                            input.getChannel(),
                            input.getConnection(),
                            fluidChannel,
                            pos.getLevel(true),
                            pos.getBlockPos(),
                            input.getFluidStackMatcher(),
                            input.getProperties().getValue(PROP_BLOCK_UPDATE).getRawValue(),
                            input.getProperties().getValue(PROP_IGNORE_REPLACABLE).getRawValue(),
                            input.isCraftIfFailed());
                    input.postTransfer();
                }
                return null;

            };

            public static final IAspectValuePropagator<IFluidTarget, Void>
                    PROP_FLUIDSTACK_IMPORT = input -> {
                PartPos target = input.getPartTarget().getTarget();
                final DimPos pos = target.getPos();
                if (pos.isLoaded() && input.getChanneledNetwork() != null) {
                    IIngredientComponentStorage<FluidStack, Integer> fluidChannel = input.getFluidChannel();
                    input.preTransfer();
                    TunnelFluidHelpers.pickUpFluids(
                            input.getNetwork(),
                            input.getChanneledNetwork(),
                            input.getChannel(),
                            input.getConnection(),
                            target.getPos().getLevel(true),
                            target.getPos().getBlockPos(),
                            target.getSide(),
                            fluidChannel,
                            input.getFluidStackMatcher()
                    );
                    input.postTransfer();
                }
                return null;
            };

            public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<FluidStack, Integer>>, IFluidTarget>
                    PROP_ENTITY_FLUIDTARGET = input -> {
                PartTarget partTarget = input.getLeft();
                IAspectProperties properties = input.getMiddle();
                IngredientPredicate<FluidStack, Integer> fluidStackPredicate = input.getRight().getIngredientPredicate();
                int entityIndex = properties.getValue(World.PROPERTY_ENTITYINDEX).getRawValue();

                Entity entity = getEntity(partTarget.getTarget(), entityIndex);
                return IFluidTarget.ofEntity(fluidStackPredicate, partTarget, entity, properties, fluidStackPredicate);
            };

        }

        public static final class Block {

            public static final IAspectProperties PROPERTIES_ITEM_PLACE_NOCHECKS = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLOCK_UPDATE,
                    PROP_HAND_RIGHT,
                    PROP_IGNORE_REPLACABLE
            ));
            public static final IAspectProperties PROPERTIES_ITEMCRAFT_PLACE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLACKLIST,
                    PROP_EMPTYISANY,
                    TunnelAspectWriteBuilders.Item.PROP_CHECK_NBT,
                    PROP_BLOCK_UPDATE,
                    PROP_HAND_RIGHT,
                    PROP_IGNORE_REPLACABLE,
                    PROP_CRAFT
            ));
            public static final IAspectProperties PROPERTIES_ITEM_PLACE_NBT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLACKLIST,
                    PROP_BLOCK_UPDATE,
                    PROP_HAND_RIGHT,
                    PROP_IGNORE_REPLACABLE,
                    TunnelAspectWriteBuilders.Item.PROP_NBT_SUBSET,
                    TunnelAspectWriteBuilders.Item.PROP_NBT_SUPERSET,
                    TunnelAspectWriteBuilders.Item.PROP_NBT_REQUIRE,
                    TunnelAspectWriteBuilders.Item.PROP_NBT_RECURSIVE
            ));
            public static final IAspectProperties PROPERTIES_ITEM_PICK_UP_NOCHECKS = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLOCK_UPDATE,
                    PROP_HAND_RIGHT,
                    PROP_SILK_TOUCH,
                    PROP_IGNORE_REPLACABLE,
                    PROP_BREAK_ON_NO_DROPS,
                    PROP_MATCH_BLOCK
            ));
            public static final IAspectProperties PROPERTIES_ITEM_PICK_UP = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLACKLIST,
                    PROP_EMPTYISANY,
                    TunnelAspectWriteBuilders.Item.PROP_CHECK_NBT,
                    PROP_BLOCK_UPDATE,
                    PROP_HAND_RIGHT,
                    PROP_SILK_TOUCH,
                    PROP_IGNORE_REPLACABLE,
                    PROP_BREAK_ON_NO_DROPS,
                    PROP_MATCH_BLOCK
            ));
            public static final IAspectProperties PROPERTIES_ITEM_PICK_UP_NBT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLACKLIST,
                    PROP_BLOCK_UPDATE,
                    PROP_HAND_RIGHT,
                    PROP_SILK_TOUCH,
                    PROP_IGNORE_REPLACABLE,
                    PROP_BREAK_ON_NO_DROPS,
                    PROP_MATCH_BLOCK,
                    TunnelAspectWriteBuilders.Item.PROP_NBT_SUBSET,
                    TunnelAspectWriteBuilders.Item.PROP_NBT_SUPERSET,
                    TunnelAspectWriteBuilders.Item.PROP_NBT_REQUIRE,
                    TunnelAspectWriteBuilders.Item.PROP_NBT_RECURSIVE
            ));
            public static final IAspectProperties PROPERTIES_BLOCK_PLACE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLOCK_UPDATE,
                    PROP_HAND_RIGHT,
                    PROP_IGNORE_REPLACABLE
            ));
            public static final IAspectProperties PROPERTIES_BLOCK_PICK_UP = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                    PROP_CHANNEL,
                    PROP_ROUNDROBIN,
                    PROP_BLOCK_UPDATE,
                    PROP_HAND_RIGHT,
                    PROP_SILK_TOUCH,
                    PROP_IGNORE_REPLACABLE,
                    PROP_BREAK_ON_NO_DROPS,
                    PROP_MATCH_BLOCK
            ));

            static {
                PROPERTIES_ITEM_PLACE_NOCHECKS.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ITEM_PLACE_NOCHECKS.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PLACE_NOCHECKS.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PLACE_NOCHECKS.setValue(PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PLACE_NOCHECKS.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_ITEMCRAFT_PLACE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ITEMCRAFT_PLACE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEMCRAFT_PLACE.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEMCRAFT_PLACE.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEMCRAFT_PLACE.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEMCRAFT_PLACE.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEMCRAFT_PLACE.setValue(PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEMCRAFT_PLACE.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEMCRAFT_PLACE.setValue(PROP_CRAFT, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_ITEM_PLACE_NBT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ITEM_PLACE_NBT.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PLACE_NBT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PLACE_NBT.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PLACE_NBT.setValue(PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PLACE_NBT.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PLACE_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PLACE_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PLACE_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PLACE_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));

                PROPERTIES_ITEM_PICK_UP_NOCHECKS.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ITEM_PICK_UP_NOCHECKS.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP_NOCHECKS.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP_NOCHECKS.setValue(PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PICK_UP_NOCHECKS.setValue(PROP_SILK_TOUCH, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP_NOCHECKS.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP_NOCHECKS.setValue(PROP_BREAK_ON_NO_DROPS, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PICK_UP_NOCHECKS.setValue(PROP_MATCH_BLOCK, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_ITEM_PICK_UP.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ITEM_PICK_UP.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP.setValue(TunnelAspectWriteBuilders.Item.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PICK_UP.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP.setValue(PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PICK_UP.setValue(PROP_SILK_TOUCH, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP.setValue(PROP_BREAK_ON_NO_DROPS, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PICK_UP.setValue(PROP_MATCH_BLOCK, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_ITEM_PICK_UP_NBT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(PROP_SILK_TOUCH, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(PROP_BREAK_ON_NO_DROPS, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(PROP_MATCH_BLOCK, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_ITEM_PICK_UP_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));

                PROPERTIES_BLOCK_PLACE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_BLOCK_PLACE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_BLOCK_PLACE.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_BLOCK_PLACE.setValue(PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_BLOCK_PLACE.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_BLOCK_PICK_UP.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
                PROPERTIES_BLOCK_PICK_UP.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_BLOCK_PICK_UP.setValue(PROP_BLOCK_UPDATE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_BLOCK_PICK_UP.setValue(PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_BLOCK_PICK_UP.setValue(PROP_SILK_TOUCH, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_BLOCK_PICK_UP.setValue(PROP_IGNORE_REPLACABLE, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_BLOCK_PICK_UP.setValue(PROP_BREAK_ON_NO_DROPS, ValueTypeBoolean.ValueBoolean.of(true));
                PROPERTIES_BLOCK_PICK_UP.setValue(PROP_MATCH_BLOCK, ValueTypeBoolean.ValueBoolean.of(false));
            }
            public static final IAspectProperties PROPERTIES_ITEM_PLACELIST = PROPERTIES_ITEMCRAFT_PLACE.clone();
            public static final IAspectProperties PROPERTIES_ITEM_PICK_UPLIST = PROPERTIES_ITEM_PICK_UP.clone();
            public static final IAspectProperties PROPERTIES_BLOCK_PLACELIST = PROPERTIES_BLOCK_PLACE.clone();
            public static final IAspectProperties PROPERTIES_BLOCK_PICK_UPLIST = PROPERTIES_BLOCK_PICK_UP.clone();
            public static final IAspectProperties PROPERTIES_BLOCKCRAFT_PLACEBLOCK = PROPERTIES_BLOCK_PLACE.clone();
            public static final IAspectProperties PROPERTIES_BLOCK_PICK_UPBLOCK = PROPERTIES_BLOCK_PICK_UP.clone();
            static {
                PROPERTIES_ITEM_PLACELIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_ITEM_PICK_UPLIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_BLOCK_PLACELIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_BLOCK_PICK_UPLIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_BLOCKCRAFT_PLACEBLOCK.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_BLOCKCRAFT_PLACEBLOCK.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_BLOCKCRAFT_PLACEBLOCK.setValue(PROP_CRAFT, ValueTypeBoolean.ValueBoolean.of(false));

                PROPERTIES_BLOCK_PICK_UPBLOCK.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));
                PROPERTIES_BLOCK_PICK_UPBLOCK.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
            }

            public static final IAspectValuePropagator<IItemTarget, Void>
                    PROP_ITEMBLOCK_EXPORT = input -> {
                PartPos target = input.getPartTarget().getTarget();
                IItemNetwork itemNetwork = input.getChanneledNetwork();
                if (target.getPos().isLoaded() && itemNetwork != null) {
                    InteractionHand hand = input.getProperties().getValue(PROP_HAND_RIGHT).getRawValue()
                            ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                    boolean blockUpdate = input.getProperties().getValue(PROP_BLOCK_UPDATE).getRawValue();
                    boolean ignoreReplacable = input.getProperties().getValue(PROP_IGNORE_REPLACABLE).getRawValue();
                    TunnelItemHelpers.placeItems(
                            input.getNetwork(),
                            input.getChanneledNetwork(),
                            input.getChannel(),
                            input.getConnection(),
                            input.getItemChannel(),
                            target.getPos().getLevel(true),
                            target.getPos().getBlockPos(),
                            target.getSide(),
                            input.getItemStackMatcher(),
                            hand,
                            blockUpdate,
                            ignoreReplacable,
                            input.isCraftIfFailed()
                    );
                }
                return null;

            };

            public static final IAspectValuePropagator<IItemTarget, Void>
                    PROP_ITEMBLOCK_IMPORT = input -> {
                PartPos target = input.getPartTarget().getTarget();
                IItemNetwork itemNetwork = input.getChanneledNetwork();
                if (target.getPos().isLoaded() && itemNetwork != null) {
                    InteractionHand hand = input.getProperties().getValue(PROP_HAND_RIGHT).getRawValue()
                            ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                    boolean blockUpdate = input.getProperties().getValue(PROP_BLOCK_UPDATE).getRawValue();
                    boolean ignoreReplacable = input.getProperties().getValue(PROP_IGNORE_REPLACABLE).getRawValue();
                    int fortune = 0;
                    boolean silkTouch = input.getProperties().getValue(PROP_SILK_TOUCH).getRawValue();
                    boolean breakOnNoDrops = input.getProperties().getValue(PROP_BREAK_ON_NO_DROPS).getRawValue();
                    boolean matchBlock = input.getProperties().getValue(PROP_MATCH_BLOCK).getRawValue();
                    TunnelItemHelpers.pickUpItems(
                            input.getNetwork(),
                            input.getChanneledNetwork(),
                            input.getChannel(),
                            input.getConnection(),
                            target.getPos().getLevel(true),
                            target.getPos().getBlockPos(),
                            target.getSide(),
                            input.getItemChannel(),
                            input.getItemStackMatcher(),
                            hand,
                            blockUpdate,
                            ignoreReplacable,
                            fortune,
                            silkTouch,
                            breakOnNoDrops,
                            matchBlock
                    );
                }
                return null;

            };

        }

    }

    public static final class Player {

        public static final AspectBuilder<ValueTypeBoolean.ValueBoolean, ValueTypeBoolean, Triple<PartTarget, IAspectProperties, Boolean>>
                BUILDER_BOOLEAN = AspectWriteBuilders.BUILDER_BOOLEAN.byMod(Reference.MOD_ID)
                .appendKind("player").handle(AspectWriteBuilders.PROP_GET_BOOLEAN).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeInteger.ValueInteger, ValueTypeInteger, Triple<PartTarget, IAspectProperties, Integer>>
                BUILDER_INTEGER = AspectWriteBuilders.BUILDER_INTEGER.byMod(Reference.MOD_ID)
                .appendKind("player").handle(AspectWriteBuilders.PROP_GET_INTEGER).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueObjectTypeItemStack.ValueItemStack, ValueObjectTypeItemStack, Triple<PartTarget, IAspectProperties, ItemStack>>
                BUILDER_ITEMSTACK = AspectWriteBuilders.BUILDER_ITEMSTACK.byMod(Reference.MOD_ID)
                .appendKind("player").handle(AspectWriteBuilders.PROP_GET_ITEMSTACK).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueObjectTypeFluidStack.ValueFluidStack, ValueObjectTypeFluidStack, Triple<PartTarget, IAspectProperties, FluidStack>>
                BUILDER_FLUIDSTACK = AspectWriteBuilders.BUILDER_FLUIDSTACK.byMod(Reference.MOD_ID)
                .appendKind("player").handle(AspectWriteBuilders.PROP_GET_FLUIDSTACK).withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeList.ValueList, ValueTypeList, Triple<PartTarget, IAspectProperties, ValueTypeList.ValueList>>
                BUILDER_LIST = AspectWriteBuilders.BUILDER_LIST.byMod(Reference.MOD_ID)
                .appendKind("player").withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeOperator.ValueOperator, ValueTypeOperator, Triple<PartTarget, IAspectProperties, ValueTypeOperator.ValueOperator>>
                BUILDER_OPERATOR = AspectWriteBuilders.BUILDER_OPERATOR.byMod(Reference.MOD_ID)
                .appendKind("player").withProperties(PROPERTIES_CHANNEL);
        public static final AspectBuilder<ValueTypeNbt.ValueNbt, ValueTypeNbt, Triple<PartTarget, IAspectProperties, Optional<Tag>>>
                BUILDER_NBT = AspectWriteBuilders.BUILDER_NBT.byMod(Reference.MOD_ID)
                .appendKind("player").handle(AspectWriteBuilders.PROP_GET_NBT).withProperties(PROPERTIES_CHANNEL);

        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_RIGHT_CLICK =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.player.rightclick");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_CONTINUOUS_CLICK =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.player.continuousclick");
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_SNEAK =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.player.sneak");
        public static final IAspectPropertyTypeInstance<ValueTypeInteger, ValueTypeInteger.ValueInteger> PROP_RIGHT_CLICK_DURATION =
                new AspectPropertyTypeInstance<>(ValueTypes.INTEGER, "aspect.aspecttypes.integratedtunnels.integer.player.rightclickduration",
                        AspectReadBuilders.VALIDATOR_INTEGER_POSITIVE);
        public static final IAspectPropertyTypeInstance<ValueTypeBoolean, ValueTypeBoolean.ValueBoolean> PROP_NETWORK_INVENTORY =
                new AspectPropertyTypeInstance<>(ValueTypes.BOOLEAN, "aspect.aspecttypes.integratedtunnels.boolean.player.networkinventory");

        public static final IAspectProperties PROPERTIES_CLICK_EMPTY = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_RIGHT_CLICK,
                World.PROP_HAND_RIGHT,
                PROP_CONTINUOUS_CLICK,
                PROP_SNEAK,
                PROP_RIGHT_CLICK_DURATION,
                PROP_NETWORK_INVENTORY,
                World.PROPERTY_ENTITYINDEX,
                World.PROP_OFFSET_X,
                World.PROP_OFFSET_Y,
                World.PROP_OFFSET_Z
        ));
        public static final IAspectProperties PROPERTIES_CLICK_SIMPLE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_RIGHT_CLICK,
                World.PROP_HAND_RIGHT,
                PROP_CONTINUOUS_CLICK,
                PROP_SNEAK,
                PROP_RIGHT_CLICK_DURATION,
                PROP_NETWORK_INVENTORY,
                Item.PROP_RATE,
                World.PROPERTY_ENTITYINDEX,
                World.PROP_OFFSET_X,
                World.PROP_OFFSET_Y,
                World.PROP_OFFSET_Z
        ));
        public static final IAspectProperties PROPERTIES_CLICK_NORATE = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_RIGHT_CLICK,
                World.PROP_HAND_RIGHT,
                PROP_CONTINUOUS_CLICK,
                PROP_SNEAK,
                PROP_RIGHT_CLICK_DURATION,
                PROP_NETWORK_INVENTORY,
                World.PROPERTY_ENTITYINDEX,
                World.PROP_OFFSET_X,
                World.PROP_OFFSET_Y,
                World.PROP_OFFSET_Z
        ));
        public static final IAspectProperties PROPERTIES_CLICK = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_BLACKLIST,
                PROP_RIGHT_CLICK,
                PROP_EMPTYISANY,
                World.PROP_HAND_RIGHT,
                PROP_CONTINUOUS_CLICK,
                PROP_SNEAK,
                PROP_RIGHT_CLICK_DURATION,
                PROP_NETWORK_INVENTORY,
                Item.PROP_CHECK_STACKSIZE,
                Item.PROP_CHECK_NBT,
                Item.PROP_RATE,
                World.PROPERTY_ENTITYINDEX,
                World.PROP_OFFSET_X,
                World.PROP_OFFSET_Y,
                World.PROP_OFFSET_Z
        ));
        public static final IAspectProperties PROPERTIES_CLICKCRAFT = new AspectProperties(ImmutableList.<IAspectPropertyTypeInstance>of(
                PROP_CHANNEL,
                PROP_ROUNDROBIN,
                PROP_BLACKLIST,
                PROP_CRAFT,
                PROP_RIGHT_CLICK,
                World.PROP_HAND_RIGHT,
                PROP_CONTINUOUS_CLICK,
                PROP_SNEAK,
                PROP_RIGHT_CLICK_DURATION,
                PROP_NETWORK_INVENTORY,
                Item.PROP_CHECK_STACKSIZE,
                Item.PROP_CHECK_NBT,
                Item.PROP_RATE,
                World.PROPERTY_ENTITYINDEX,
                World.PROP_OFFSET_X,
                World.PROP_OFFSET_Y,
                World.PROP_OFFSET_Z
        ));
        static {
            PROPERTIES_CLICK_EMPTY.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_CLICK_EMPTY.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK_EMPTY.setValue(PROP_RIGHT_CLICK, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_EMPTY.setValue(World.PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_EMPTY.setValue(PROP_CONTINUOUS_CLICK, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_EMPTY.setValue(PROP_SNEAK, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK_EMPTY.setValue(PROP_RIGHT_CLICK_DURATION, ValueTypeInteger.ValueInteger.of(0));
            PROPERTIES_CLICK_EMPTY.setValue(PROP_NETWORK_INVENTORY, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK_EMPTY.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_CLICK_EMPTY.setValue(World.PROP_OFFSET_X, ValueTypeDouble.ValueDouble.of(0.5D));
            PROPERTIES_CLICK_EMPTY.setValue(World.PROP_OFFSET_Y, ValueTypeDouble.ValueDouble.of(0.5D));
            PROPERTIES_CLICK_EMPTY.setValue(World.PROP_OFFSET_Z, ValueTypeDouble.ValueDouble.of(0.5D));

            PROPERTIES_CLICK_SIMPLE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_CLICK_SIMPLE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK_SIMPLE.setValue(PROP_RIGHT_CLICK, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_SIMPLE.setValue(World.PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_SIMPLE.setValue(PROP_CONTINUOUS_CLICK, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_SIMPLE.setValue(PROP_SNEAK, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK_SIMPLE.setValue(PROP_RIGHT_CLICK_DURATION, ValueTypeInteger.ValueInteger.of(0));
            PROPERTIES_CLICK_SIMPLE.setValue(PROP_NETWORK_INVENTORY, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK_SIMPLE.setValue(Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(1));
            PROPERTIES_CLICK_SIMPLE.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_CLICK_SIMPLE.setValue(World.PROP_OFFSET_X, ValueTypeDouble.ValueDouble.of(0.5D));
            PROPERTIES_CLICK_SIMPLE.setValue(World.PROP_OFFSET_Y, ValueTypeDouble.ValueDouble.of(0.5D));
            PROPERTIES_CLICK_SIMPLE.setValue(World.PROP_OFFSET_Z, ValueTypeDouble.ValueDouble.of(0.5D));

            PROPERTIES_CLICK_NORATE.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_CLICK_NORATE.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK_NORATE.setValue(PROP_RIGHT_CLICK, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_NORATE.setValue(World.PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_NORATE.setValue(PROP_CONTINUOUS_CLICK, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_NORATE.setValue(PROP_SNEAK, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK_NORATE.setValue(PROP_RIGHT_CLICK_DURATION, ValueTypeInteger.ValueInteger.of(0));
            PROPERTIES_CLICK_NORATE.setValue(PROP_NETWORK_INVENTORY, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK_NORATE.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_CLICK_NORATE.setValue(World.PROP_OFFSET_X, ValueTypeDouble.ValueDouble.of(0.5D));
            PROPERTIES_CLICK_NORATE.setValue(World.PROP_OFFSET_Y, ValueTypeDouble.ValueDouble.of(0.5D));
            PROPERTIES_CLICK_NORATE.setValue(World.PROP_OFFSET_Z, ValueTypeDouble.ValueDouble.of(0.5D));

            PROPERTIES_CLICK.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_CLICK.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK.setValue(PROP_RIGHT_CLICK, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK.setValue(PROP_EMPTYISANY, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK.setValue(World.PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK.setValue(PROP_CONTINUOUS_CLICK, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK.setValue(PROP_SNEAK, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK.setValue(PROP_RIGHT_CLICK_DURATION, ValueTypeInteger.ValueInteger.of(0));
            PROPERTIES_CLICK.setValue(PROP_NETWORK_INVENTORY, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK.setValue(Item.PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICK.setValue(Item.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK.setValue(Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(1));
            PROPERTIES_CLICK.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_CLICK.setValue(World.PROP_OFFSET_X, ValueTypeDouble.ValueDouble.of(0.5D));
            PROPERTIES_CLICK.setValue(World.PROP_OFFSET_Y, ValueTypeDouble.ValueDouble.of(0.5D));
            PROPERTIES_CLICK.setValue(World.PROP_OFFSET_Z, ValueTypeDouble.ValueDouble.of(0.5D));

            PROPERTIES_CLICKCRAFT.setValue(PROP_CHANNEL, ValueTypeInteger.ValueInteger.of(IPositionedAddonsNetworkIngredients.DEFAULT_CHANNEL));
            PROPERTIES_CLICKCRAFT.setValue(PROP_ROUNDROBIN, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICKCRAFT.setValue(PROP_CRAFT, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICKCRAFT.setValue(PROP_RIGHT_CLICK, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICKCRAFT.setValue(World.PROP_HAND_RIGHT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICKCRAFT.setValue(PROP_CONTINUOUS_CLICK, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICKCRAFT.setValue(PROP_SNEAK, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICKCRAFT.setValue(PROP_RIGHT_CLICK_DURATION, ValueTypeInteger.ValueInteger.of(0));
            PROPERTIES_CLICKCRAFT.setValue(PROP_NETWORK_INVENTORY, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICKCRAFT.setValue(Item.PROP_CHECK_STACKSIZE, ValueTypeBoolean.ValueBoolean.of(false));
            PROPERTIES_CLICKCRAFT.setValue(Item.PROP_CHECK_NBT, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICKCRAFT.setValue(Item.PROP_RATE, ValueTypeInteger.ValueInteger.of(1));
            PROPERTIES_CLICKCRAFT.setValue(World.PROPERTY_ENTITYINDEX, ValueTypeInteger.ValueInteger.of(-1));
            PROPERTIES_CLICKCRAFT.setValue(World.PROP_OFFSET_X, ValueTypeDouble.ValueDouble.of(0.5D));
            PROPERTIES_CLICKCRAFT.setValue(World.PROP_OFFSET_Y, ValueTypeDouble.ValueDouble.of(0.5D));
            PROPERTIES_CLICKCRAFT.setValue(World.PROP_OFFSET_Z, ValueTypeDouble.ValueDouble.of(0.5D));
        }
        public static final IAspectProperties PROPERTIES_CLICKLIST = PROPERTIES_CLICK.clone();
        public static final IAspectProperties PROPERTIES_CLICK_NBT = PROPERTIES_CLICK_SIMPLE.clone();
        static {
            PROPERTIES_CLICKLIST.setValue(PROP_BLACKLIST, ValueTypeBoolean.ValueBoolean.of(false));

            PROPERTIES_CLICK_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_SUBSET, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_SUPERSET, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_REQUIRE, ValueTypeBoolean.ValueBoolean.of(true));
            PROPERTIES_CLICK_NBT.setValue(TunnelAspectWriteBuilders.Item.PROP_NBT_RECURSIVE, ValueTypeBoolean.ValueBoolean.of(true));
        }

        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, Boolean>, Void>
                PROP_CLICK_EMPTY = input -> {
            if (input.getRight()) {
                PartTarget partTarget = input.getLeft();
                IAspectProperties properties = input.getMiddle();
                InteractionHand hand = properties.getValue(World.PROP_HAND_RIGHT).getRawValue()
                        ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                boolean rightClick = properties.getValue(PROP_RIGHT_CLICK).getRawValue();
                boolean continuousClick = properties.getValue(PROP_CONTINUOUS_CLICK).getRawValue();
                boolean sneak = properties.getValue(PROP_SNEAK).getRawValue();
                int rightClickDuration = properties.getValue(PROP_RIGHT_CLICK_DURATION).getRawValue();
                boolean networkInventory = properties.getValue(PROP_NETWORK_INVENTORY).getRawValue();
                int entityIndex = properties.getValue(World.PROPERTY_ENTITYINDEX).getRawValue();
                double offsetX = properties.getValue(World.PROP_OFFSET_X).getRawValue();
                double offsetY = properties.getValue(World.PROP_OFFSET_Y).getRawValue();
                double offsetZ = properties.getValue(World.PROP_OFFSET_Z).getRawValue();
                int channel = properties.getValue(PROP_CHANNEL).getRawValue();

                PartPos center = partTarget.getCenter();
                PartPos target = partTarget.getTarget();
                INetwork network = IChanneledTarget.getNetworkChecked(center);
                PartStatePlayerSimulator partState = (PartStatePlayerSimulator) PartHelpers.getPart(center).getState();

                IIngredientComponentStorage<ItemStack, Integer> storage = new ItemStoragePlayerWrapper(partState.getPlayer(),
                        (ServerLevel) target.getPos().getLevel(true), target.getPos().getBlockPos(),
                        offsetX, offsetY, offsetZ, target.getSide(), hand,
                        rightClick, sneak, continuousClick, entityIndex, rightClickDuration, networkInventory,
                        network.getCapability(Capabilities.ItemNetwork.NETWORK).orElse(null).getChannel(channel));
                storage.insert(ItemStack.EMPTY, false);
            }
            return null;
        };

        public static final IAspectValuePropagator<Triple<PartTarget, IAspectProperties, ChanneledTargetInformation<ItemStack, Integer>>, IItemTarget>
                PROP_ITEMTARGET_CLICK = input -> {
            PartTarget partTarget = input.getLeft();
            IAspectProperties properties = input.getMiddle();
            IngredientPredicate<ItemStack, Integer> itemStackMatcher = input.getRight().getIngredientPredicate();
            InteractionHand hand = input.getMiddle().getValue(World.PROP_HAND_RIGHT).getRawValue()
                    ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            boolean rightClick = input.getMiddle().getValue(PROP_RIGHT_CLICK).getRawValue();
            boolean continuousClick = properties.getValue(PROP_CONTINUOUS_CLICK).getRawValue();
            boolean sneak = properties.getValue(PROP_SNEAK).getRawValue();
            int rightClickDuration = properties.getValue(PROP_RIGHT_CLICK_DURATION).getRawValue();
            boolean networkInventory = properties.getValue(PROP_NETWORK_INVENTORY).getRawValue();
            int entityIndex = properties.getValue(World.PROPERTY_ENTITYINDEX).getRawValue();
            double offsetX = properties.getValue(World.PROP_OFFSET_X).getRawValue();
            double offsetY = properties.getValue(World.PROP_OFFSET_Y).getRawValue();
            double offsetZ = properties.getValue(World.PROP_OFFSET_Z).getRawValue();
            int channel = properties.getValue(PROP_CHANNEL).getRawValue();

            PartPos center = partTarget.getCenter();
            PartPos target = partTarget.getTarget();
            INetwork network = IChanneledTarget.getNetworkChecked(center);
            PartStatePlayerSimulator partState = (PartStatePlayerSimulator) PartHelpers.getPart(center).getState();

            IIngredientComponentStorage<ItemStack, Integer> storage = new ItemStoragePlayerWrapper(partState.getPlayer(),
                    (ServerLevel) target.getPos().getLevel(true), target.getPos().getBlockPos(),
                    offsetX, offsetY, offsetZ, target.getSide(), hand,
                    rightClick, sneak, continuousClick, entityIndex, rightClickDuration, networkInventory,
                    network.getCapability(Capabilities.ItemNetwork.NETWORK).orElse(null).getChannel(channel));
            ITunnelTransfer transfer = input.getRight().getTransfer();
            return IItemTarget.ofStorage(transfer, network, partTarget, properties,
                    itemStackMatcher, storage, input.getRight().getSlot());
        };

        public static <T> IAspectValuePropagator<Triple<PartTarget, IAspectProperties, T>, Triple<PartTarget, IAspectProperties, T>> clearSlotProperty() {
            return e -> {
                e.getMiddle().setValue(TunnelAspectWriteBuilders.Item.PROP_SLOT, ValueTypeInteger.ValueInteger.of(-1));
                return e;
            };
        }

    }

    // TODO: do these actually do anything? Because PartState's such as PartStateFluid always implement these caps, and have priority over these volatile caps. Add some tests, and remove if guaranteed to still work.
    public static <N extends IPositionedAddonsNetwork, T> IAspectWriteActivator
    createPositionedNetworkAddonActivator(final NetworkCapability<N> networkCapability, final PartCapability<T> targetCapability) {
        return new IAspectWriteActivator() {
            @Override
            public <P extends IPartTypeWriter<P, S>, S extends IPartStateWriter<P>> void onActivate(P partType, PartTarget target, S state) {
                state.addVolatileCapability(targetCapability, Optional.of((T) state));
                DimPos pos = target.getCenter().getPos();
                NetworkHelpers.getNetwork(pos.getLevel(true), pos.getBlockPos(), target.getCenter().getSide())
                        .ifPresent(network -> network.getCapability(networkCapability)
                                .ifPresent(positionedAddonsNetwork -> {
                                    if (state instanceof IPartTypeInterfacePositionedAddon.IState) {
                                        ((IPartTypeInterfacePositionedAddon.IState<N, ?, ?, ?>) state).setPositionedAddonsNetwork(positionedAddonsNetwork);
                                    }
                                    if (state instanceof PartStatePositionedAddon) {
                                        ((PartStatePositionedAddon<?, N, ?>) state).setPositionedAddonsNetwork(positionedAddonsNetwork);
                                        ((PartStatePositionedAddon<?, ?, ?>) state).setStorageFilter(null);
                                    }

                                    // Notify target neighbour
                                    DimPos originPos = target.getCenter().getPos();
                                    DimPos targetPos = target.getTarget().getPos();
                                    Orientation orientation = null;
                                    if (target.getTarget().getSide() != null && originPos.getBlockPos().equals(targetPos.getBlockPos().relative(target.getTarget().getSide().getOpposite()))) {
                                        orientation = ExperimentalRedstoneUtils.initialOrientation(targetPos.getLevel(true), target.getTarget().getSide(), null);
                                    }
                                    targetPos.getLevel(true).neighborChanged(targetPos.getBlockPos(),
                                            targetPos.getLevel(true).getBlockState(targetPos.getBlockPos()).getBlock(), orientation);
                                }));
            }
        };
    }

    public static <N extends IPositionedAddonsNetwork, T> IAspectWriteDeactivator
    createPositionedNetworkAddonDeactivator(final NetworkCapability<N> networkCapability, final PartCapability<T> targetCapability) {
        return new IAspectWriteDeactivator() {
            @Override
            public <P extends IPartTypeWriter<P, S>, S extends IPartStateWriter<P>> void onDeactivate(P partType, PartTarget target, S state) {
                state.removeVolatileCapability(targetCapability);
                DimPos pos = target.getCenter().getPos();
                NetworkHelpers.getNetwork(pos.getLevel(true), pos.getBlockPos(), target.getCenter().getSide())
                        .ifPresent(network -> network.getCapability(networkCapability)
                                .ifPresent(positionedAddonsNetwork -> {
                                    if (state instanceof IPartTypeInterfacePositionedAddon.IState) {
                                        ((IPartTypeInterfacePositionedAddon.IState<N, ?, ?, ?>) state).setPositionedAddonsNetwork(positionedAddonsNetwork);
                                    }
                                    if (state instanceof PartStatePositionedAddon) {
                                        ((PartStatePositionedAddon<?, N, ?>) state).setPositionedAddonsNetwork(positionedAddonsNetwork);
                                        ((PartStatePositionedAddon<?, ?, ?>) state).setStorageFilter(null);
                                    }

                                    // Notify target neighbour
                                    DimPos originPos = target.getCenter().getPos();
                                    DimPos targetPos = target.getTarget().getPos();
                                    Orientation orientation = null;
                                    if (target.getTarget().getSide() != null && originPos.getBlockPos().equals(targetPos.getBlockPos().relative(target.getTarget().getSide().getOpposite()))) {
                                        orientation = ExperimentalRedstoneUtils.initialOrientation(targetPos.getLevel(true), target.getTarget().getSide(), null);
                                    }
                                    targetPos.getLevel(true).neighborChanged(targetPos.getBlockPos(),
                                            targetPos.getLevel(true).getBlockState(targetPos.getBlockPos()).getBlock(), orientation);
                                }));
            }
        };
    }

}
