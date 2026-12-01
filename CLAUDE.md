# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

FlipsDisguises is a Paper (Minecraft 1.20.5 and newer, Java 21) plugin that lets players be disguised either as
another player's skin, or as a mob via raw packet rewriting. It exposes both in-game commands and a
programmatic API for other plugins.

## Build & Test

Maven is the build tool.

```
mvn compile              # compile
mvn test                 # run all unit tests
mvn test -Dtest=DisguiseServiceTest#rateLimitBlocksSecondCommand   # run a single test method
mvn package              # build the shaded plugin jar (shade runs at the `package` phase)
```

There is no linter configured. Tests use JUnit 5 + Mockito (`mockito-junit-jupiter`); keep mocking light —
only mock the ports/collaborators a unit actually needs, don't mock Bukkit/Paper internals beyond that.

`FlipsLoader` is consumed as a `ch.eneas:FlipsLoader:1.0-SNAPSHOT` Maven dependency resolved from the local
repo — it is not publicly published, so a from-scratch build requires that artifact to already be installed
locally.

## Architecture

Hexagonal/clean architecture, organized **by feature**, not by technical layer. The core invariant: domain
and application code never import PacketEvents or an `adapter` package, and never touch a Bukkit *entity*
(`Player`, `LivingEntity`, ...) except through a `port` interface — all framework-specific behaviour lives in
`adapter` packages. Bukkit *value types* (`EntityType`, `DyeColor`, `Pose`) may appear in the domain and ports; wrapping
them would add noise without isolating anything.

```
ch.eneas.PluginMain                        — JavaPlugin entry point
ch.eneas.flipsdisguises/
  api/              — FlipsDisguises (static service-locator accessor), FlipsDisguisesApi (public interface),
                      FlipsDisguisesApiImpl (delegates to DisguiseService)
  command/          — CommandAPI command trees (DisguiseCommands, AdminCommands) and custom Argument types
  disguise/
    application/    — DisguiseService: the orchestrator; DisguiseResult: sealed ok/failure result
    domain/         — framework-free models: MobDisguiseOptions, PlayerLookBackup, SkinSnapshot, SkinProperty
    port/           — interfaces the application layer depends on: DisguiseRenderPort, PlayerAppearancePort, SkinCatalog
    adapter/paper/  — Paper implementations of ports (PaperPlayerAppearance, PaperSkinCatalog w/ Caffeine cache)
    adapter/packet/ — PacketEvents-based implementation of DisguiseRenderPort (PacketDisguiseRenderPort, a thin
                      attach/detach facade) and the collaborators it delegates to; see "Mob disguise mechanism"
    meta/           — small shared enums/annotations describing disguise argument types
  listener/         — Bukkit event listeners (join/quit lifecycle)
  plugin/           — FlipsLoader-managed services: SyncTaskRunner port + PaperSyncTaskRunner, ApiRegistrationService,
                      PacketEventsMobHookService
```

### Multi-version support — one jar

One jar runs on every server from 1.20.5 up. It is compiled against `paper-api` 1.20.6 (Paper never published a
1.20.5 API), so the compiler rejects anything newer. `PluginMain` disables the plugin with a clear message below
`ServerVersions.MINIMUM`. Rules that keep it that way:

- **Never put a Bukkit type that changed shape in a signature or field** (`Cat.Type`, `Cow.Variant`, `Wolf.Variant`,
  `Villager.Profession`, ... were enums, classes and interfaces at different times; a mismatch is a runtime
  `IncompatibleClassChangeError`). Variants and professions are `net.kyori.adventure.key.Key`; the known values live in
  `VariantKeys`. Only stable enums (`DyeColor`, `Pose`, `Horse.Color`, `Axolotl.Variant`) may appear directly.
- **Option that only exists on newer servers:** annotate the `MobDisguiseOptions` field with `@Since("x.y.z")`. The
  command flag disappears on older servers, and the metadata builder guards the write with
  `ServerVersions.atLeast(...)`.
- **Event that only exists on newer servers:** don't write an `@EventHandler` for it (a missing event class breaks the
  whole listener). Register it by name through `OptionalEvents.register(...)` and give older servers a fallback
  (see `DisguiseEventListener.registerOptionalEvents`).
- **Metadata:** mob indices are the same on every supported version; only the player ("avatar") indices moved, at
  1.21.9, and are looked up through `avatarMainHandIndex()` / `avatarSkinPartsIndex()`. Before writing a data type that
  only newer *clients* know, go through `addIfWritable` (an unknown type is written as id -1 and disconnects the client).
- **Tests:** set the version with `ServerVersions.overrideForTesting(...)`; reset it in `@AfterEach`.
- **`ApiCompatibilityTest` runs on every `mvn test`/`package`** and fails the build if any Bukkit/Paper/Adventure
  member the compiled plugin references is missing, or changed between class and interface, on any of the Paper APIs
  listed in the pom's `fetch-compat-apis` execution (1.20.6, 1.21.1, 1.21.4, 1.21.6, 1.21.10, 1.21.11). Its failure
  message names the member and the versions. **To support a newer server, add its `paper-api` there** (destFileName
  `paper-api-<version>.jar`). It needs network on the first build to download those jars. It can't catch a changed
  *behaviour* of an API that still exists, only missing or reshaped members.

### Dependency injection — FlipsLoader

This project uses `FlipsLoader` (a separate first-party library, `ch.eneas.flips.loader.api`) as a small
CDI-like DI/registration framework instead of manual wiring:

- `@Injectable` on a class makes it available for injection and lets FlipsLoader instantiate it.
- `@Inject` on a constructor marks it for constructor injection; `DisguiseService` and most adapters take
  their ports this way.
- Classes implementing `Service` (with `startup(JavaPlugin)` / `shutdown(JavaPlugin)`) are started/stopped
  automatically — this is how the Bukkit `ServicesManager` registration (`ApiRegistrationService`) and the
  PacketEvents packet listener (`PacketEventsMobHookService`) are wired into the plugin lifecycle instead of
  being called directly from `onEnable`/`onDisable`.
- Classes implementing `CommandRegister` (`DisguiseCommands`, `AdminCommands`) return the CommandAPI command
  trees to register via `registerAll()`.
- `PluginMain.onEnable()` bootstraps PacketEvents *first* (it must be loaded/initialized before any
  PacketEvents-dependent `@Injectable` is constructed), then calls `FlipsLoader.getLoader().initPluginClasses(...)`
  to scan and wire everything else. `onDisable()` calls `FlipsLoader.deinitPlugin(this)` before terminating
  PacketEvents, in reverse order.
- When adding a new service/port implementation/command group, follow the existing pattern: annotate the
  class `@Injectable`, inject dependencies via an `@Inject` constructor, and implement `Service`/`CommandRegister`
  only if it needs lifecycle hooks or registers commands — don't wire things manually in `PluginMain`.

### Commands — CommandAPI

All commands are built with CommandAPI's fluent `CommandAPICommand` builder (see `DisguiseCommands`,
`AdminCommands`), not Bukkit's `CommandExecutor`. Custom argument types live under `command/args/` (e.g.
`MobDisguiseOptionsArgument` for parsing `--size`/`--name`/`--variant` style flags via
`FlagSyntax`). Command handlers call into `DisguiseService` and then reply with Adventure
`Component` messages — never raw strings or legacy color codes.

### Mob disguise mechanism (packet rewriting)

The server-side entity stays a real `Player` (so damage, knockback, and collision all work normally), but outgoing
packets are rewritten per-observer so the player appears as a mob. The work is split across `adapter/packet/`:

| Class | Responsibility |
| --- | --- |
| `PacketDisguiseRenderPort` | `DisguiseRenderPort` implementation (attach/detach lifecycle) and the PacketEvents listener facade |
| `DisguiseRegistry` | All per-entity state. One immutable `DisguiseState` per entity, swapped atomically, because packet (netty) threads read it while the main thread writes it. Equipment is immutable snapshots. Never hand out mutable maps |
| `OutboundPacketRewriter` | Rewrites outgoing packets through a per-`PacketType` handler table, including bundle sub-packets |
| `SelfDecoyManager` | The client-side-only mob a disguised player sees of themselves, and hiding their real model |
| `EquipmentTracker`, `DisguiseSounds`, `AttackAnimations` | Equipment cache, sound remapping, attack animations/sounds |
| `ViewerSync` | Re-sending a disguise to viewers (new observer, respawn, world change) |
| `SkinDisguiseAppearance`, `PlayerModelPackets`, `DisguisePackets`, `DragonAngles` | Skin-disguise appearance, player-model packets, packet builders, dragon angle fixes |
| `DisguiseEventListener` | The Bukkit events that keep all of the above correct (respawn, world change, teleport, ...) |

Schedule delayed work through `SyncTaskRunner` (`runSync`/`runLater`/`supplySync`), not `plugin.getServer().getScheduler()`.
How it works:

- PacketEvents is shaded into the plugin jar (relocated under `ch.eneas.flipsdisguises.shaded.pe*` in the
  shade plugin config) and bootstrapped manually in `PluginMain` — do not add a standalone PacketEvents
  plugin alongside this build (double-injector risk).
- An outgoing `PacketListener` intercepts `SPAWN_ENTITY`/`SPAWN_LIVING_ENTITY`/`ENTITY_METADATA`/
  `ENTITY_EQUIPMENT`/player-info packets to replace the entity type and strip player-only metadata for every
  observer except the subject.
- The subject's own client keeps its connection entity as a `Player`, so packets about it are not type-rewritten.
  Instead they get a client-side decoy mob (`SelfDecoyManager`) while the real model is forced invisible.
- `MobDisguiseEntityMapping` defines which Bukkit `EntityType`s are eligible: must be `isAlive()`, have a
  matching PacketEvents `EntityTypes` constant, and not be on the blocklist (`PLAYER`, `UNKNOWN`, display/
  interaction/marker entities, non-living entities like boats/minecarts/arrows).
- `MobDisguiseSyntheticMetadata` builds a safe, small metadata subset (name, variant, size, etc.) so player
  metadata indices are never sent under a mob's metadata schema (mismatches here cause client disconnects).
- Respawn, world change, and new-observer joins require re-syncing entity ids and resending
  spawn/metadata/equipment packets — see `ViewerSync`, `PacketDisguiseRenderPort.detachDisconnected`, and the
  respawn/world-change handlers in `DisguiseEventListener`.

### Player (skin) disguise

`PlayerAppearancePort`/`PaperPlayerAppearance` capture and restore the subject's real profile/skin
(`PlayerLookBackup`), then apply impersonation by copying only the target's **texture properties** (never
their Mojang UUID — the live `Player`'s connection UUID must always remain the real player's own UUID).
`SkinCatalog`/`PaperSkinCatalog` resolve a skin by username (online player profile first, Mojang lookup
otherwise) and cache results with Caffeine.

### Result handling

`DisguiseService` methods return `DisguiseResult` (a sealed ok/failure type carrying an Adventure `Component`
on failure) or a `CompletableFuture<DisguiseResult>` for operations that resolve a skin asynchronously and
then must hop back onto the main thread via `SyncTaskRunner` before touching Bukkit entities.
