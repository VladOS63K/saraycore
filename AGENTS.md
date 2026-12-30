# SarayCore — agent notes

Minecraft 1.21.1 / NeoForge 21.1 mod. Optional deep integration with
OpenComputers (dev.429, shaded Scala under `li.cil.oc.internal.scalalib.*`)
lives in `src/main/java/org/raspizdai/saraycore/oc/`.

## Conventions

- Versioning: `MAJOR.MINOR.FPATCH` in `gradle.properties` (`mod_version`),
  where FPATCH is a fix/patch number: `1.31`, `1.31.1` — never `1.31.0`.
  Bump on every update. `./gradlew build` archives the jar into `releases/`
  via the `archiveRelease` task — keep old versions.
- The user tests in-game manually. Do NOT run the Minecraft client; prefer
  headless verification (GameTest) and keep timeouts short.
- OpenComputers is vendored as `libs/opencomputers-1.9.4-dev.429.jar`
  (committed: the published 1.9.4-5 predates the tape drive / DFPWM helpers we
  mix into). Without it every `li.cil.oc.*` import fails to compile.
- All OC-targeting mixins use `remap = false` (no refmap), including
  `@Shadow`/`@Inject` members — mixin 0.16.4 fails validation otherwise.
- Never `@Overwrite` an OC method that carries `@Callback`. Mixin's overwrite
  path removes the target method and adds the mixin's one in its place, so the
  annotation disappears with it; OC builds the component's Lua API solely from
  `@Callback` methods (`Callbacks.staticAnalyze`). That is how
  `HTTPRequest.read` fell out of the internet card's Lua API and `req.read()`
  died with "attempt to call a nil value (field 'read')". Inject at
  `HEAD` + `cancellable = true` and `setReturnValue(...)` instead.
- `@EventBusSubscriber` default bus is GAME. Mod-bus events
  (`RegisterCapabilitiesEvent`, `RegisterPayloadHandlersEvent`, ...) need
  `bus = EventBusSubscriber.Bus.MOD`. Payload handlers touching client code
  must live in a `value = Dist.CLIENT` subscriber.

## Headless verification

- `./gradlew runGameTestServer --no-daemon` runs the GameTest suite (exit 0
  = pass). Tests: `org.raspizdai.saraycore.oc.gametest.*`.
- GameTest structure templates: gzipped NBT at
  `src/main/resources/data/saraycore/structure/<lowercaseclassname>.<template>.nbt`
  (NeoForge prefixes the template with the test class name; 1.21.1 uses the
  singular `structure/` datapack folder).

## Hard-won OC facts

- `BlockEntityType.create` is used on chunk load; `EntityBlock.newBlockEntity`
  only on fresh placement. OC-types reused by SarayCore blocks need
  `MixinBlockEntityType` (isValid + create dispatch).
- NeoForge `RegisterCapabilitiesEvent.registerBlockEntity` expands
  `BlockEntityType.getValidBlocks()` AT REGISTRATION TIME and keys providers
  by Block. Blocks validated onto OC types by mixin (raid_t2, max_case)
  therefore inherit NO capabilities; register them per Block in
  `SarayCoreOCCapabilities` — without this the RAID fs node never joins any
  network (analyzer shows "0/0 energy", OS never sees the RAID).
- Tape audio is streamed from the drive BE itself (`TapeAudioStream` +
  `MixinTapeDrive`), not via `AudioRouter.outputs` (audio card is removed,
  so that list is empty). Seek (rewind/forward) sound = client-side loop
  driven by `SarayCorePackets.TapeSeek` packets on server state transitions.
- A tape's label is OC's `oc:tapeLabel` inside `minecraft:custom_data`.
  Vanilla registers `DataComponents.CUSTOM_DATA` persistent-only (no
  `networkSynchronized`), so it is never sent to clients: any stack arriving
  through a container sync has no label and the tape-drive GUI title drops to
  "Unnamed Tape" until a chunk reload (chunk NBT uses the persistent codec).
  SarayCore mirrors it into its own synced `saraycore:tape_label` component
  (`SarayCoreOCDataComponents`, filled in by `MixinTapeData`/`MixinTapeDrive`,
  read back by `MixinTapeDriveGui` + the tape tooltip line).
