# FDAddonTemplate verification record (2026-12-15)

This record covers the final template source and the 1.2.0 jar used for the isolated server checks.

| Check | Result |
|---|---|
| Gradle build with the sibling FD source | Passed. 29 tests, zero failures, errors or skips. |
| Standalone Gradle build | Passed against the cached public pin `ad7a5a927638cab343fa1e1b6026b1e8bbb33c03`. The isolated directory had no sibling FD checkout and an empty Maven home. The build used cached Gradle and dependencies. |
| Paper 26.2-121 and Folia 26.2-7 | Both enabled the template, installed the example recipe with `minecraft:cooked_rabbit`, reported no `example_stew` loading error and shut down cleanly. |

The container regression injects a decoder that mutates its input and fails. Saving the container preserves the original item tag and data version. Player interaction, cancelled world drops and chunk unload/reload remain unverified on the servers.

The template jar used for both server checks has SHA-256 `fd7e49033db41689dceb605c59b024fb79f90b421466202b38dcc93c554a534e`.
