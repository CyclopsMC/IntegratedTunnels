# Performance Benchmarking Setup

This document describes the performance benchmarking infrastructure for Integrated Tunnels,
which measures the continuous performance of tunnel operations on Integrated Dynamics networks.
Performance results are tracked in https://github.com/CyclopsMC/cyclops-performance-results

This setup mirrors the one of [Integrated Dynamics](https://github.com/CyclopsMC/IntegratedDynamics/blob/master-26-lts/PERFORMANCE_BENCHMARKING.md),
and reuses its measurement infrastructure.
Where Integrated Dynamics measures the cost of the network graph and variable evaluation,
these benchmarks measure the cost of what Integrated Tunnels adds on top of it:
ingredient observation, ingredient transfer, index querying, and world interaction.

## Overview

The performance benchmarking system consists of three main components:

1. **GitHub Workflow** (`.github/workflows/performance.yml`)
   - Executes on the same triggers as CI (push and pull_request)
   - Runs game tests to measure network performance
   - Uses `benchmark-action/github-action-benchmark` to track performance evolution

2. **Game Tests** (`src/main/java/org/cyclops/integratedtunnels/gametest/GameTestsPerformance.java`)
   - Generates networks with different presets for benchmarking
   - Measures performance metrics for each preset
   - Writes results to `run/logs/benchmark_results.txt`

3. **Network Generation Command** (`src/main/java/org/cyclops/integratedtunnels/command/CommandGenerateTunnels.java`)
   - Provides `/integratedtunnels generatetunnels` command for manual testing
   - Supports all presets that the benchmarks use, plus `clear`
   - Can be used in both single-player and multiplayer environments

## Grid Layout

All presets are built on top of the same grid layout, so that their results are comparable:

- Even Y levels are fully filled with logic cables.
- Odd Y levels alternate between logic cables and free **cells**.

Every cell is a free position that is fully surrounded by cables of a single network.
This means a cell can hold a container that is observed by an interface on the cable below it,
and that is simultaneously targeted by importers or exporters on the cables next to it.
A grid of size 9 (the size used in the benchmarks, which is the largest that fits in the game test template)
contains 569 cables and 160 cells.

## Network Presets

### Storage observation

These presets isolate the cost of the ingredient observers that watch every container
that an interface exposes to the network.
No ingredients are moved: this is the idle cost of simply having storage attached to a network.

| Preset | Description |
| --- | --- |
| `interfaces_item_idle` | Every cell holds a chest with 9 distinct item types, exposed by an item interface |
| `interfaces_fluid_idle` | Every cell holds a filled drying basin, exposed by a fluid interface |
| `interfaces_energy_idle` | Every cell holds a filled energy battery, exposed by an energy interface |
| `interfaces_item_idle_deep` | Only 64 cells, but with completely filled chests, which shifts the cost from the number of observed positions to the number of observed slots: 1728 observed slots across 64 positions, against 1440 slots across 160 positions for `interfaces_item_idle` |

### Active transfer

These presets continuously move ingredients around.
Every other cell is network storage, and the remaining cells run an exporter that pushes
ingredients out of the network into the cell, plus an importer that pulls them back in.

| Preset | Description |
| --- | --- |
| `items_transfer` | Items are continuously exported and imported again |
| `fluids_transfer` | Fluids are continuously exported and imported again |
| `energy_transfer` | Energy is continuously exported and imported again. All energy starts in the battery that networks insert into first, as energy would otherwise move into it out of a number of batteries that depends on the coordinates of the grid |
| `items_transfer_predicate` | As `items_transfer`, but driven by predicate aspects, which additionally measures the cost of evaluating a predicate per candidate ingredient. The predicate matches on the raw item, because itemstack equality also compares stack sizes |
| `items_filtering_interfaces` | As `items_transfer`, but with filtering item interfaces as network storage |

### Index scaling

| Preset | Description |
| --- | --- |
| `items_index_query` | Three quarters of the cells hold chests with distinct item types, resulting in a large network index. The remaining cells continuously query one specific itemstack out of that index and import it back |

### Topology churn

| Preset | Description |
| --- | --- |
| `interfaces_item_append` | Each round starts from a cable-only grid, and adds one item interface with a filled chest per tick, measuring the cost of registering positions in the ingredient networks |
| `interfaces_item_remove` | Each round starts from a fully populated grid, and removes one item interface with its chest per tick, measuring the cost of unregistering positions and splitting networks |

### World-interacting parts

| Preset | Description |
| --- | --- |
| `world_block_churn` | Block exporters continuously place blocks into the cells, while block importers break them again |
| `world_entityitem_churn` | Entity item exporters continuously drop items into the cells, while entity item importers pick them up again |
| `player_simulator` | Player simulators continuously simulate right-clicks |
| `player_simulator_bow` | Player simulators continuously shoot a bow with arrows that they take out of the network through their inventory. All cells except one hold a completely filled chest, and the single remaining cell is the only one holding bows and arrows. Its interface has the highest priority, so both the arrows and the space to put back what is not consumed are found immediately |
| `player_simulator_bow_deep` | As `player_simulator_bow`, but the interface holding the bows and arrows has the lowest priority, so every click has to walk the whole network before it finds an arrow, and again before it can put back what it did not consume. The difference with `player_simulator_bow` is the cost of that walk, as everything else about both presets is identical. Note that searching the network walks its index, which holds one entry per distinct item type, while putting items back walks the containers themselves |

## Performance Metrics

The benchmarks measure the following metrics per server tick, with `TickBenchmark` of CyclopsCore:

- **NETWORK LOAD** (`avgPostTickTime`, ms): The time of the post-tick event at the end of each server tick,
  in which Integrated Dynamics ticks all networks. This is the sum of the time spent in the network's parts
  (which for these benchmarks are mostly Integrated Tunnels parts)
  and the time spent in the ingredient observers of the item, fluid and energy channels.
- **SERVER LOAD** (`avgServerTickTime`, ms): The time of the entire server tick, including the network ticking,
  and the cells that the churn benchmarks add or remove.
- **SERVER ALLOCATION** (`avgServerAllocation`, bytes): The memory that the server thread allocates during a server tick.
  This does not depend on the speed of the machine, so it is the most stable metric across runs.
- **Network Size**: The edge length of the generated grid

These metrics are tracked separately in the benchmark results to distinguish between network-specific
performance and overall server performance impact.

## Methodology

The benchmarks are designed so that two runs of the same commit report nearly the same values:

- **Rounds**: Each benchmark is measured in 5 rounds. The reported value is the median of the rounds,
  and the results also contain the fastest and slowest round (`min...` and `max...`), which the pull request comparison uses.
- **Warmup**: Benchmarks tick 200 times before measuring, so that the network settles and the JIT has compiled the code.
  Churn benchmarks generate their grid anew in each round, and perform an unmeasured round first.
- **Duration**: Benchmarks measure 40 ticks per round, and churn benchmarks one tick per added or removed cell.
  Some presets consume ingredients, such as the arrows of the bow presets,
  so the rounds together last as long as the single measurement of 200 ticks that they replaced.
- **Isolation**: The structures of finished game tests stay in the world, and their networks keep ticking.
  Therefore, all performance tests use the `integratedtunnels_performance` template namespace,
  and benchmark runs only enable that namespace (see `build.gradle`).
  Each benchmark removes everything it created, including spilled items, which would otherwise tick in later rounds.
- **No coverage**: The JaCoCo agent is not attached to benchmark runs, as its instrumentation slows down the measured code.

Even so, separate runs of the same commit can differ more than the rounds within a run, for example when the JIT compiles some code differently.
Results of different machines differ even more, so only compare results that were measured on the same machine in the same job.

## Game Test Execution

The game tests are automatically executed as part of the GitHub workflow:

```bash
PERFORMANCE_BENCHMARK_ENABLED=true ./gradlew runGameTestServer
```

This command:
1. Starts a game test server
2. Runs `GameTestsPerformance` game tests
3. Generates networks with different presets
4. Measures performance metrics
5. Writes results to `run/logs/benchmark_results.txt`

When `PERFORMANCE_BENCHMARK_ENABLED` is not set, all of these game tests succeed immediately without
generating or measuring anything, so that regular `./gradlew runGameTestServer` runs are not slowed down.

## Result Format

Results are written in the following format:
```
preset=interfaces_item_idle size=9 avgPostTickTime=3.250000 minPostTickTime=3.180000 maxPostTickTime=3.410000 avgServerTickTime=3.500000 minServerTickTime=3.420000 maxServerTickTime=3.690000 avgServerAllocation=501195 minServerAllocation=501194 maxServerAllocation=501227
```

Results are then converted to JSON format for the benchmark action by `.github/benchmark_results.py parse`.
Each preset generates three metrics, for the network tick time, the server tick time and the allocation:
```json
[
  {
    "name": "NETWORK LOAD: interfaces_item_idle_size_9",
    "unit": "tick time (ms)",
    "value": 3.25,
    "min": 3.18,
    "max": 3.41
  },
  {
    "name": "SERVER LOAD: interfaces_item_idle_size_9",
    "unit": "tick time (ms)",
    "value": 3.5,
    "min": 3.42,
    "max": 3.69
  },
  ...
]
```

## Benchmark Tracking

The `benchmark-action/github-action-benchmark` GitHub action automatically:
- Stores benchmark results in the `CyclopsMC/IntegratedTunnels/<branch>/benchmarks` directory
  of the `CyclopsMC/cyclops-performance-results` repository
  (note the extra repository name segment compared to Integrated Dynamics,
  which is needed because both mods share branch names)
- Generates historical performance charts
- Alerts when performance degrades beyond 250% of baseline
- Creates comments on commits and PRs when alerts are triggered

## Manual Testing

To manually test tunnel performance in a Minecraft world:

1. **Generate a network of item interfaces**:
   ```
   /integratedtunnels generatetunnels iteminterfaces 9
   ```

2. **Generate a network that continuously transfers items**:
   ```
   /integratedtunnels generatetunnels itemtransfer 9
   ```

3. **Measure network performance** (provided by Integrated Dynamics):
   ```
   /integrateddynamics networkdiagnostics measure 10
   ```

4. **Clear generated networks**:
   ```
   /integratedtunnels generatetunnels clear 50
   ```

Note that the generation is `O(size^3)`, and that every cell adds a container that is observed every tick,
so sizes much larger than 9 will quickly become very heavy.

## Pull Request Comparison

On every pull request, the `Benchmark Comparison` job of `.github/workflows/performance.yml`
checks out both the merge commit of the pull request and its first parent, the base branch commit it was merged onto,
and runs the benchmarks of both on the same runner.
Results of different runners can not be compared, as their speed differs too much.
The benchmarks of base and head run alternately, three times each (`BENCHMARK_RUNS`),
and the comparison uses the median of their runs.
Their results are never stored.

The `Performance Comparison` job then renders a comparison with `.github/benchmark_results.py compare`,
which is shown in the summary of the workflow run.
The `Performance Comment` workflow (`.github/workflows/performance-comment.yml`) posts it as a comment on the pull request,
and updates that comment on later pushes.
It is a separate workflow, as workflows of pull requests from forks can not comment.
GitHub only runs `workflow_run` workflows from the default branch,
so comments are only posted once that workflow exists on the default branch.

A difference is only listed as slower or faster when it exceeds both a factor and an absolute difference of its metric (see `THRESHOLDS` in `.github/benchmark_results.py`),
and when no round of any run of base overlaps with a round of any run of head.
All other differences are noise, which is shown in the full table.
The comparison warns when a pull request changes the benchmarks themselves, as base and head then measure different things.
It then lists differences as higher or lower instead of slower or faster, since they do not show whether performance changed.
The ticks are timed by `TickBenchmark` of CyclopsCore, so a change to it arrives with a new CyclopsCore version, which the comparison does not warn about.

### Calibrating the thresholds

The thresholds must exceed the differences between two runs of the same commit on the same runner.
These can be measured by running the `Performance` workflow manually (`workflow_dispatch`) without a `base` input,
which compares a commit against itself.
Run this several times (manual runs do not cancel each other), and set each threshold above the largest differences of its metric.
The thresholds are those of Integrated Dynamics, except for:

- the absolute difference of `SERVER LOAD`, which is 0.5 ms, as the server load of the idle benchmarks varied up to 0.37 ms between runs of the same commit on the same runner.
- the tick times of `energy_transfer`, which still vary up to 2x between runs, even though each run does the same work.

The `base` input can also be set to another commit, branch or tag, to compare against it without a pull request.

## Integration with CI/CD

The performance workflow runs on:
- Every push to any `master*` or `feature*` branch, of which the results are stored
- Every pull request, which is compared against its base branch (see above)

Performance degradation is tracked across commits and branches, helping to identify performance regressions
early in the development cycle.

## Adding New Benchmarks

To add new network presets or benchmarks:

1. Add a new preset enum value in `CommandGenerateTunnels.TunnelsPreset`
2. Add a corresponding generation method in `CommandGenerateTunnels.TunnelsGenerationHelper`,
   and dispatch to it from `TunnelsGenerationHelper.generate`
3. Add a new `@GameTest` method in `GameTestsPerformance`, with a unique `environment` name,
   so that the benchmark runs in isolation from the other benchmarks
4. Add a test environment definition for that environment name in
   `src/main/resources/data/integratedtunnels/test_environment/`
5. The workflow will automatically execute and track the new benchmark
