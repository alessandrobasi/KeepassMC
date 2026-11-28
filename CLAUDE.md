# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Client-side Fabric mod for Minecraft **26.3** (Java 25, Mojang mappings) that integrates KeePassXC through its Browser Integration protocol (`org.purejava:keepassxc-proxy-access`) to log in / register on servers. It supports two server flows:
- **chat**: the server prints a `/login` or `/register` hint in chat, the mod replies with the command;
- **dialog**: the server shows a `DialogScreen` with 1–2 text inputs, the mod fills (and optionally submits) it.

Config UI via YACL + Mod Menu. Lombok is used (`@Getter`, `@AllArgsConstructor`).

## Commands

- Compile check (fastest): `./gradlew compileClientJava -q`
- Build jar: `./gradlew build` (output in `build/libs`)
- Run the game in dev: `./gradlew runClient`
- There are no tests.
- Bundled runtime deps: `include` is not transitive, verify with `./gradlew dependencies --configuration clientRuntimeClasspath` when changing the keepass library.

Decompiled Minecraft sources (to check vanilla APIs, field names for accessors): `.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-clientOnly-*/26.3/*-sources.jar` and `minecraft-common-*` in the same folder.

## Architecture

All logic lives in the `client` source set (`src/client/java`); `src/main` only holds `fabric.mod.json` (client-only mod: no `main` entrypoint, no datagen, no common mixins). `KeepassmcClient` only registers the event handlers in `client/event/` and the `/keepassmc` command.

- **`KeepassConnection`** (singleton): the only class that talks to KeePassXC. Entries are keyed by URL `minecraft://<server ip>` and login = player name (one server can hold several accounts). The association id/key is stored in the mod config (`keepassmc_config.json5`), not in the library's `%AppData%` file — done by overriding `propertyChange` of `KeepassProxyAccess`. `associate()` is async: the user has ~5s to accept in KeePassXC.
- **Current server resolution** (`currentServer()`): `Minecraft.getCurrentServer()` is null during the configuration phase, where servers may already show the login dialog. The fallback uses the `Connection`/`ServerData` that `ClientCommonPacketListenerImplMixin` records each time a listener is created (`KeepassConnection.trackConnection`). `Minecraft.pendingConnection` is not usable here because vanilla sets it only for singleplayer.
- **Chat flow**: `ServerJoinEvent` opens an 8s window after join (`newlyjoined`); `ChatReceiveMsgEvent` matches words against `Config.loginCommand` / `registerCommand` only inside that window, then closes it with `ServerJoinEvent.cancel()`. It replies with the command word the server printed (e.g. `/l`), not a fixed `login`. For register it infers from the hint whether the server wants 1 or 2 password args (`StrArgChecker`).
- **Dialog flow**: `AfterInitScreenEvents` intercepts `DialogScreen` (dialog read via `DialogScreenMixin`): 1 input = login (falls back to register if no saved password), 2 inputs = register. It calls `ServerJoinEvent.dialogHandled()`, which remembers the `Connection` so the chat flow stays disabled for that connection even if the dialog came before `onPlayReady`. `afterInit` fires again on resize, hence `handledDialog`.
- **Commands** (`client/command/`): `KeepassmcCommand` registers `/keepassmc` and scans its own package at startup (through `FabricLoader` mod root paths, works in dev folders and in the jar) for classes annotated `@FabricAnnotationCommand` that implement `KeepassmcFabricCommand`; each needs a no-arg constructor. `help` is built from the annotations' `name`/`usage`/`description`. `login`/`register [single|double]` reuse the chat flow and send the first command of the config lists.
- **Password generation** (`createPassword`): generates, saves and returns the password (`Optional`, empty on error/rejection with the toast already shown); every flow uses it. One at a time (`generating` flag, a second call fails with a toast). It opens the pause menu while KeePassXC's generator is open, only if no screen is already shown (a login `DialogScreen` must stay).
- **Threading**: KeePassXC calls block (access confirmation, password generator waits for the user), so they run on daemon threads; anything touching the game/UI goes back through `Minecraft.getInstance().execute(...)`. Errors are reported to the user as `SystemToast`.
- **Config UI**: `ModMenuIntegration` builds the YACL screen lazily each time it opens. Categories are the `CategorySection` enum; option groups extend `AbstGroup`, are annotated with `@CategoryAnnotation`/`@GroupAnnotation`, and must be added to `CategorySection.GROUPS`. YACL `ListOption`s are groups themselves: put them in the group's `lists`, not `options`.

## Conventions

- New mixins must be listed in `src/client/resources/keepassmc.client.mixins.json`; accessor methods use the `keepassmc$` prefix.
- `shortcut:` comments mark known limitations deliberately left in place.
- User-facing text lives in `src/client/resources/assets/keepassmc/lang/en_us.json` and is shown with `Component.translatable(key)`: no literal text in code. `KeepassConnection.toast(key)` reads `<key>.title`/`<key>.description`; `@FabricAnnotationCommand.description` and `@GroupAnnotation.name` hold keys. Command names/usage and log messages stay in English in code.
