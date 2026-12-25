package org.cyclops.integratedtunnels.gametest;

import com.google.common.collect.Lists;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import org.apache.logging.log4j.Level;
import org.cyclops.cyclopscore.gametest.GameTest;
import org.cyclops.cyclopscore.gametest.TickBenchmark;
import org.cyclops.integratedtunnels.IntegratedTunnels;
import org.cyclops.integratedtunnels.Reference;
import org.cyclops.integratedtunnels.command.CommandGenerateTunnels;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Game tests for performance benchmarking of tunnel operations.
 * These tests generate networks with different presets and measure their performance.
 * Results are written to run/logs/benchmark_results.txt for CI processing.
 *
 * These tests only do actual work when the PERFORMANCE_BENCHMARK_ENABLED environment variable is set,
 * so that regular game test runs are not slowed down by them.
 *
 * @author rubensworks
 */
public class GameTestsPerformance {


    /**
     * The number of unmeasured ticks after generating a network, to let it settle and to warm up the JIT.
     */
    public static final int WARMUP_TICKS = 200;
    /**
     * The number of measured rounds, of which the median is reported.
     */
    public static final int ROUNDS = 5;
    /**
     * The number of ticks of each measured round.
     * Some presets consume ingredients, so all rounds together do not last longer than the original 10 seconds.
     */
    public static final int ROUND_TICKS = 40;
    public static final int TIMEOUT_TICKS = WARMUP_TICKS + ROUNDS * ROUND_TICKS + 200;
    public static final int SIZE = 9; // Max 9, as the grid would otherwise leak out of the template.
    public static final String TEMPLATE_EMPTY = Reference.MOD_ID + ":empty10";
    public static final BlockPos START_POS = BlockPos.ZERO;

    /**
     * The number of cells that are added or removed in each round of the churn benchmarks, one per tick.
     */
    public static final int CHURN_CELLS = 50;
    // Churn benchmarks start with an unmeasured round
    public static final int CHURN_TIMEOUT_TICKS = (ROUNDS + 1) * (WARMUP_TICKS + CHURN_CELLS) + 200;

    private static final String RESULTS_FILE = "logs/benchmark_results.txt";

    /**
     * Check if performance benchmarking is enabled via environment variable.
     *
     * @return true if PERFORMANCE_BENCHMARK_ENABLED environment variable is set to "true"
     */
    private static boolean isBenchmarkingEnabled() {
        // Check environment variable first
        String envVar = System.getenv("PERFORMANCE_BENCHMARK_ENABLED");
        if (envVar != null && "true".equalsIgnoreCase(envVar)) {
            return true;
        }

        // Check system property as fallback
        String sysProp = System.getProperty("PERFORMANCE_BENCHMARK_ENABLED");
        return sysProp != null && "true".equalsIgnoreCase(sysProp);
    }

    static {
        if (isBenchmarkingEnabled()) {
            // Initialize empty file
            writeResults(new ArrayList<>(), false);
        }
    }

    /*
     * Storage observation: the cost of the ingredient observers that watch the containers
     * that interfaces expose to the network.
     */

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_interfaces_item_idle")
    public void testPerformanceItemInterfaces(GameTestHelper helper) {
        benchmarkSteadyState(helper, "interfaces_item_idle", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateItemInterfaces(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_interfaces_fluid_idle")
    public void testPerformanceFluidInterfaces(GameTestHelper helper) {
        benchmarkSteadyState(helper, "interfaces_fluid_idle", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateFluidInterfaces(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_interfaces_energy_idle")
    public void testPerformanceEnergyInterfaces(GameTestHelper helper) {
        benchmarkSteadyState(helper, "interfaces_energy_idle", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateEnergyInterfaces(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_interfaces_item_idle_deep")
    public void testPerformanceItemInterfacesDeep(GameTestHelper helper) {
        benchmarkSteadyState(helper, "interfaces_item_idle_deep", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateItemInterfacesDeep(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    /*
     * Active transfer: the cost of continuously moving ingredients between the network and the world.
     */

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_items_transfer")
    public void testPerformanceItemTransfer(GameTestHelper helper) {
        benchmarkSteadyState(helper, "items_transfer", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateItemTransfer(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_fluids_transfer")
    public void testPerformanceFluidTransfer(GameTestHelper helper) {
        benchmarkSteadyState(helper, "fluids_transfer", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateFluidTransfer(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_energy_transfer")
    public void testPerformanceEnergyTransfer(GameTestHelper helper) {
        benchmarkSteadyState(helper, "energy_transfer", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateEnergyTransfer(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_items_transfer_predicate")
    public void testPerformanceItemTransferPredicate(GameTestHelper helper) {
        benchmarkSteadyState(helper, "items_transfer_predicate", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateItemTransferPredicate(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_items_filtering_interfaces")
    public void testPerformanceItemFilteringInterfaces(GameTestHelper helper) {
        benchmarkSteadyState(helper, "items_filtering_interfaces", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateItemFilteringInterfaces(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    /*
     * Index scaling: the cost of querying the network's ingredient index as it grows.
     */

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_items_index_query")
    public void testPerformanceItemIndexQuery(GameTestHelper helper) {
        benchmarkSteadyState(helper, "items_index_query", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateItemIndexQuery(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    /*
     * Topology churn: the cost of registering and unregistering positions in the ingredient networks.
     */

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = CHURN_TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_interfaces_item_append")
    public void testPerformanceItemInterfacesAppend(GameTestHelper helper) {
        List<BlockPos> cells = CommandGenerateTunnels.TunnelsGenerationHelper.getCells(helper.absolutePos(START_POS), SIZE);
        benchmarkChurn(helper, "interfaces_item_append",
                () -> CommandGenerateTunnels.TunnelsGenerationHelper.generateEmptyGrid(helper.getLevel(), helper.absolutePos(START_POS), SIZE),
                index -> CommandGenerateTunnels.TunnelsGenerationHelper.addItemInterfaceCell(helper.getLevel(), cells.get(index),
                        index * CommandGenerateTunnels.TunnelsGenerationHelper.DEFAULT_VARIETY));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = CHURN_TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_interfaces_item_remove")
    public void testPerformanceItemInterfacesRemove(GameTestHelper helper) {
        List<BlockPos> cells = CommandGenerateTunnels.TunnelsGenerationHelper.getCells(helper.absolutePos(START_POS), SIZE);
        benchmarkChurn(helper, "interfaces_item_remove",
                () -> CommandGenerateTunnels.TunnelsGenerationHelper.generateItemInterfaces(helper.getLevel(), helper.absolutePos(START_POS), SIZE),
                index -> CommandGenerateTunnels.TunnelsGenerationHelper.removeCell(helper.getLevel(), cells.get(index)));
    }

    /*
     * World-interacting parts: the cost of parts that mutate the world instead of a container.
     */

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_world_block_churn")
    public void testPerformanceWorldBlockChurn(GameTestHelper helper) {
        benchmarkSteadyState(helper, "world_block_churn", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateWorldBlockChurn(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_world_entityitem_churn")
    public void testPerformanceWorldEntityItemChurn(GameTestHelper helper) {
        benchmarkSteadyState(helper, "world_entityitem_churn", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generateWorldEntityItemChurn(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_player_simulator")
    public void testPerformancePlayerSimulators(GameTestHelper helper) {
        benchmarkSteadyState(helper, "player_simulator", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generatePlayerSimulators(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_player_simulator_bow")
    public void testPerformancePlayerSimulatorsBow(GameTestHelper helper) {
        benchmarkSteadyState(helper, "player_simulator_bow", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generatePlayerSimulatorsBow(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    @GameTest(template = TEMPLATE_EMPTY, timeoutTicks = TIMEOUT_TICKS, environment = Reference.MOD_ID + ":performance_player_simulator_bow_deep")
    public void testPerformancePlayerSimulatorsBowDeep(GameTestHelper helper) {
        benchmarkSteadyState(helper, "player_simulator_bow_deep", () ->
                CommandGenerateTunnels.TunnelsGenerationHelper.generatePlayerSimulatorsBowDeep(helper.getLevel(), helper.absolutePos(START_POS), SIZE));
    }

    /**
     * Measure a network that does not change, over several rounds after a warmup.
     * @param helper The game test helper.
     * @param preset The benchmark preset.
     * @param setup Generates the network.
     */
    public static void benchmarkSteadyState(GameTestHelper helper, String preset, Runnable setup) {
        if (!isBenchmarkingEnabled()) {
            IntegratedTunnels.clog(Level.INFO, "Performance benchmarking disabled (PERFORMANCE_BENCHMARK_ENABLED not set)");
            helper.succeed();
            return;
        }

        setup.run();
        List<TickBenchmark.Phase> phases = Lists.newArrayList(TickBenchmark.Phase.unmeasured(WARMUP_TICKS));
        for (int round = 0; round < ROUNDS; round++) {
            phases.add(TickBenchmark.Phase.measured(ROUND_TICKS));
        }
        succeedWhenDone(helper, TickBenchmark.start(phases), preset, () -> clearGrid(helper));
    }

    /**
     * Measure the ticks in which a network is modified, by adding or removing a cell in each tick.
     * Each round starts from a newly generated network, of which the first round is not measured.
     * @param helper The game test helper.
     * @param preset The benchmark preset.
     * @param setup Generates the network.
     * @param modification Modifies the network, taking the index of the modification within the round.
     */
    public static void benchmarkChurn(GameTestHelper helper, String preset, Runnable setup, IntConsumer modification) {
        if (!isBenchmarkingEnabled()) {
            IntegratedTunnels.clog(Level.INFO, "Performance benchmarking disabled (PERFORMANCE_BENCHMARK_ENABLED not set)");
            helper.succeed();
            return;
        }

        List<TickBenchmark.Phase> phases = Lists.newArrayList();
        for (int round = 0; round <= ROUNDS; round++) {
            phases.add(new TickBenchmark.Phase(WARMUP_TICKS, false, setup, tick -> {}, () -> {}));
            phases.add(new TickBenchmark.Phase(CHURN_CELLS, round > 0, () -> {}, modification, () -> clearGrid(helper)));
        }
        succeedWhenDone(helper, TickBenchmark.start(phases), preset, () -> {});
    }

    private static void succeedWhenDone(GameTestHelper helper, TickBenchmark benchmark, String preset, Runnable cleanup) {
        helper.succeedWhen(() -> {
            if (!benchmark.isDone()) {
                throw new GameTestAssertException(Component.literal("Benchmark did not complete in time: " + preset), (int) helper.getTick());
            }

            ensureResultsDirectory();
            writeResults(List.of(benchmark.formatResults(preset, SIZE)), true);
            cleanup.run();
        });
    }

    private static void clearGrid(GameTestHelper helper) {
        CommandGenerateTunnels.TunnelsGenerationHelper.clearGrid(helper.getLevel(), helper.absolutePos(START_POS), SIZE);
        // Removed containers spill their contents, which would otherwise keep ticking in later rounds and tests
        helper.killAllEntitiesOfClass(ItemEntity.class);
    }

    private static void ensureResultsDirectory() {
        try {
            Files.createDirectories(Paths.get("logs"));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static synchronized void writeResults(List<String> results, boolean append) {
        try {
            String content = String.join("\n", results);
            if (append && Files.exists(Paths.get(RESULTS_FILE))) {
                String existingString = Files.readString(Paths.get(RESULTS_FILE));
                content = (existingString.isEmpty() ? content : existingString + content) + "\n";
            }
            Files.write(Paths.get(RESULTS_FILE), content.getBytes());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
