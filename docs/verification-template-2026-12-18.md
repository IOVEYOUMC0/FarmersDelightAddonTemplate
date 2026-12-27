# FDAddonTemplate verification record (2026-12-18)

Working-tree snapshot for template 1.2.0. This check covers the build, class linkage, the runtime capability probe in an isolated JVM and inventory tests with proxies. Paper and Folia were not started for this check.

## Build paths

Both builds ran `./gradlew --offline --console=plain --max-workers=2 clean build addonCheck` with Gradle 9.0.0, JDK 21.0.9, Paper API 1.21.5 and CraftEngine 26.9.1.

| Path | Result |
| --- | --- |
| Sibling FarmersDelight checkout | 31 JUnit tests passed, zero failures, errors or skips. All five addon checks passed. |
| Isolated template checkout | 31 JUnit tests passed, zero failures, errors or skips. All five addon checks passed. |

The isolated directory started without a sibling FD checkout, a cached source checkout or a local Maven dependency. The Maven repository was redirected to an empty directory. The settings script fetched [fb4301db](https://github.com/IOVEYOUMC0/Farmersdelight-Plugin/commit/fb4301dbd62b843b4a8a2e0df8e5cd8ecc9de384) from GitHub. Both `FETCH_HEAD` and `HEAD` matched the full pinned revision. The online build then received HTTP 502 for Paper's snapshot metadata. The successful build used the fetched source and cached Gradle dependencies. A build with an empty Gradle dependency cache remains unverified.

Both builds produced the same `fdaddontemplate-1.2.0.jar`, SHA-256 `b33ed8cb44a73544884cb0852da53be312e9352c1422c46fbeb52a84cf4e4388`. The isolated classpath used the included build's API JAR, SHA-256 `2c17e7719f6438fa138d7c20df96bc31e634aa8a85b0543ee675fcfb2954977d`.

## Delivery and startup checks

- `javap -c` on the example container showed a direct `invokestatic ItemDelivery.tryGiveOrDrop`. Compiling the same class against the former `ad7a5a92` build failed at that method.
- A JVM harness ran the template's `TemplateApiProbe.supportsRequiredApi()` against full plugin JARs built separately from the two revisions. It accepted `fb4301db` and rejected `ad7a5a92`. Both report revision 4 and `compat-ce`. Only the new pin reports `item-delivery-receipts`. The API-only JAR omits internal classes such as `HeatSourceConfig` that reflective lookup on the facade resolves. JUnit checks the resolved API's revision and features directly.
- `StoredContentsTest` exercised the real delivery method with a proxy inventory that mutates a slot and then throws. The receipt was false and the slot was restored. Returning the item to storage and retrying delivered exactly one item. The controller's dirty flag and early return on refusal are checked by source-level wiring tests. Cancellation of a real `ItemSpawnEvent`, chunk persistence and player interaction remain unverified in this build.

The [previous startup record](archive/verification-template-2026-12-15.md) applies to an earlier artifact.
