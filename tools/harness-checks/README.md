# AGC Harness Checks

A test-only mod that checks Advanced Gunnery Control's combat behaviour inside the real game. It is not part of the
AGC release (the release workflow skips `tools/`).

It runs in the refit simulator during a run of Exiled Sector's game harness
(`ExiledSector/tools/harness/run-harness.ps1`), and only when the harness scenario contains `"agcChecks"`. In any other
game session it does nothing. Each check spawns its own ships, drives AGC's tags, ship modes or helpers, and logs one line to
`starsector.log`:

```
[AGC-CHECK] PASS enemy-side: enemy-side shooter never aimed at its own side, ...
[AGC-CHECK] DONE 23 passed, 0 failed, 1 skipped
```

## Build and install

1. Build AGC's jar (`gradlew jar`, with `STARSECTOR_DIRECTORY` set). This rewrites the tracked jar under `jars/agc`;
   revert it afterwards if you don't mean to commit it.
2. Build the test mod against it and install it into a game's `mods` folder:

```powershell
.\tools\harness-checks\build.ps1 -GameDir E:\Dev\Starsector-0.98.5a-RC9
```

3. Add `agc_harness_checks` to that game's `mods/enabled_mods.json`, next to AGC, LazyLib, MagicLib and LunaLib.

`mod/data/config/settings.json` turns on dev mode, which the new-game scenario needs for the vanilla `ngcDevStart` start.

## Run

```powershell
E:\Dev\ExiledSector\tools\harness\run-harness.ps1 -Scenario tools\harness-checks\scenarios\all-checks-new-game.json -GameDir E:\Dev\Starsector-0.98.5a-RC9 -TimeoutSeconds 900
```

- `all-checks-new-game.json` starts a dev new game, so it needs no save. Use it on installs without the harness fixture.
- `all-checks-save.json` loads the harness fixture save instead (it needs Exiled Sector's fixture and its mods).
- `one-check.json` runs a single check, named by `"agcOnly"`.
- `merge-paused.json` presses the merge key K with the game running and paused. With `"agcWatch"` in a scenario, the
  mod logs `[AGC-WATCH]` lines whenever the player ship's selected weapon group or the pause changes; a merge shows
  as the selection going to -1 and back.

Results are in `<GameDir>\harness-runs\<timestamp>\starsector.log`; search for `[AGC-CHECK]`.

## Pitfalls

- Don't use the harness `expectLog` step for these lines: it passes at once, because the harness logs each step's own
  text, which contains the searched string. The scenarios wait a fixed time instead.
- The simulator orders every allied ship to retreat as soon as it spawns, so `retreat-ally` is skipped.
- Idle test targets still autofire; checks that care disable their weapons.

## Adding a check

Subclass `Check` (see `Checks.java`, `Checks2.java`, `Checks3.java`), return `null` from `tick` while it runs and a
`Result` when done, put ships you spawn through `spawn` so `cleanup` removes them, and add it to the `all()` list.
