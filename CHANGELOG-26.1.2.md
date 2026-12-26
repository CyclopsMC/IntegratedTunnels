# Changelog for Minecraft 26.1.2
All notable changes to this project will be documented in this file.

<a name="26.1.2-1.13.6"></a>
## [26.1.2-1.13.6](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.13.5...26.1.2-1.13.6) - 2026-12-26 07:50:45


### Added
* Show an error when a chunk claim mod denies world block importing (#418)

### Fixed
* Make importers and exporters sleep depend on tick rate instead of time (#420)

<a name="26.1.2-1.13.5"></a>
## [26.1.2-1.13.5](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.13.4...26.1.2-1.13.5) - 2026-12-21 12:44:02 +0100


### Fixed
* Don't let interfaces add blocks that are already in their network (#411)

<a name="26.1.2-1.13.4"></a>
## [26.1.2-1.13.4](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.13.3...26.1.2-1.13.4) - 2026-12-16 09:57:48 +0100


### Fixed
* Fix crash when changing the offset of an active filtering interface (#408), Closes #407

<a name="26.1.2-1.13.3"></a>
## [26.1.2-1.13.3](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.13.2...26.1.2-1.13.3) - 2026-11-07 16:37:25 +0100


### Added
* Add config option to modify item rate limit (#399), Closes #398

<a name="26.1.2-1.13.2"></a>
## [26.1.2-1.13.2](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.13.1...26.1.2-1.13.2) - 2026-10-16 05:10:02 +0200


### Fixed
* Fix Player Simulator crash on synced attachments (#396), Closes #395

<a name="26.1.2-1.13.1"></a>
## [26.1.2-1.13.1](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.13.0...26.1.2-1.13.1) - 2026-10-10 08:48:29 +0200


### Fixed
* Fix crash when exporting with crafting enabled and item is missing (#394)
  When an exporter with the craft option could not move anything, it
  simulated inserting the crafting result into the target using a new
  root transaction, while the outer transaction was still open. NeoForge
  rejects this with "A root transaction ... is already active on this
  thread", crashing the server tick loop on every world load.
  
  Simulate the insertion in a nested transaction instead, which is
  aborted on close.
  Signed-off-by: Kirill Ilin <stitch14@yandex.ru>

<a name="26.1.2-1.13.0"></a>
## [26.1.2-1.13.0](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.12.0...26.1.2-1.13.0) - 2026-10-03 14:11:53 +0200


### Added
* Add a right click duration option to the Player Simulator (#390), Closes #281
* Allow the Player Simulator to use the network as its inventory (#389), Closes #280

<a name="26.1.2-1.12.0"></a>
## [26.1.2-1.12.0](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.11.1...26.1.2-1.12.0) - 2026-09-11 22:06:37 +0200


### Added
* Support Wrench copy-pasting of the interface channel (#388)

<a name="26.1.2-1.11.1"></a>
## [26.1.2-1.11.1](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.11.0...26.1.2-1.11.1) - 2026-09-07 16:47:48 +0200


### Fixed
* Fix interfaces without filter not being closable with escape (#387), Closes CyclopsMC/IntegratedDynamics#1726

<a name="26.1.2-1.11.0"></a>
## [26.1.2-1.11.0](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.10.0...26.1.2-1.11.0) - 2026-09-05 14:01:46 +0200


### Added
* Add match block option to world block importer aspects (#380), Closes #347

### Changed
* Improve overall performance:
  * Avoid constructing block place contexts for unused replaceability checks
  * Improve ingredient predicate hashing and equality performance
  * Improve interface performance by skipping redundant target capability checks

### Fixed
* Fix server crash when a filtered interface ticks while detached from its network (#385), Closes CyclopsMC/IntegratedDynamics#1711
* Fix interfaces not respecting the target side configuration (#382), Closes #381
* Fix grammar in new matchblock aspect property description (#383)

<a name="26.1.2-1.10.0"></a>
## [26.1.2-1.10.0](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.9.6...26.1.2-1.10.0) - 2026-08-24 19:53:22 +0200


### Added
* Add translations through Crowdin (#375)
* Add option to ignore aspect filter during passive interaction (#377), Closes #310
* Add 'Craft' checkbox to export items aspect (#373), Closes #344
* Add export/import item slot option for world item exporters/importers (#372), Closes CyclopsMC/IntegratedDynamics#1560

### Changed
* Auto-save interface settings when closing the gui (#378), Closes #161

### Fixed
* Fix interface channel text in settings being invisible, Closes #379
* Fix memory leak in per-level FakePlayer cache
* Prevent Player Simulator crashes from fake-player dimension transitions (#366), Closes #365

<a name="26.1.2-1.9.6"></a>
## [26.1.2-1.9.6](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.9.5...26.1.2-1.9.6) - 2026-05-22 11:21:27 +0200


### Changed
* Migrate from simulation to transaction logic in IngredientStorageHelpers

<a name="26.1.2-1.9.5"></a>
## [26.1.2-1.9.5](https://github.com/CyclopsMC/IntegratedTunnels/compare/26.1.2-1.9.4...26.1.2-1.9.5) - 2026-04-25 15:53:07 +0200


### Added
* Add translations through Crowdin (#362)

### Fixed
* Fix crash due to null heldItemTransformedTo during exports, Closes #363

<a name="26.1.2-1.9.4"></a>
## [26.1.2-1.9.4] - 2026-04-21 20:01:27 +0200


Initial 26.1.2 release
