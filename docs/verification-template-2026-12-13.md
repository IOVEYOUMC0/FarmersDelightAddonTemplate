# FDAddonTemplate verification record (2026-12-13)

Status: current for the 1.2.0 working tree. Evidence covers Gradle tests, the template self-check, source-level lifecycle contracts, and standalone compilation against the pinned public FarmersDelight source without a sibling checkout or local Maven API artifact. The template plugin was not installed on a Paper or Folia server.

## Container drop persistence

`StoredContents.dropAllWithResult` reports both whether all stacks were delivered and whether any stored slot changed. The controller marks CraftEngine block-entity data dirty whenever a confirmed drop clears a slot, even when another slot's spawn is refused. The break listener still cancels removal when not every stack was delivered.

Regression coverage includes a two-slot partial drop where the first item is confirmed and the second is refused. It asserts the first slot is cleared, the second remains, and the controller marks the persisted state changed before returning the incomplete result.

## Results

| Check | Result |
|---|---|
| `gradlew.bat --offline --console=plain test` | Passed, 28 tests, 0 failures, 0 errors, 0 skipped |
| `gradlew.bat --offline --console=plain addonCheck` | Not rerun for this record |
| Paper/Folia server | Not run. Chunk unload/reload after a cancelled second `ItemSpawnEvent` remains unverified in CraftEngine |

## Standalone API pin

The standalone build compiled the template and the pinned source revision `ad7a5a927638cab343fa1e1b6026b1e8bbb33c03` in an isolated temporary project. The revision lacks the delivery-receipt method used by current FD builds, so the container example invokes it reflectively only after the `item-delivery-receipts` feature probe. When unavailable, the stored item is restored. This keeps compile linkage compatible with the pin while requiring the runtime capability for the example path.

| `./gradlew.bat --console=plain build` in isolated copy with empty Maven home | Passed, no sibling checkout or Maven FD artifact |
| `./gradlew.bat --offline --console=plain test` | Passed, 28 tests, 0 failures, 0 errors, 0 skipped |

This record supersedes the 2026-11-28 test-count summary for the current working tree. That dated record remains as a historical snapshot.
