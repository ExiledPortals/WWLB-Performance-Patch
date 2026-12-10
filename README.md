# What We Left Behind Performance Patch

A drop-in replacement for the jar of [What We Left Behind](https://github.com/nikothedude/MorePlanetaryConditions) (More Planetary Conditions) 4.5.3 by Niko, with two campaign frame time fixes. Download the zip from the Releases page.

## What it changes

1. Derelict escorts. An uninhabited market with the derelict escort condition only ever escorts the player's fleet, but every half to one day it still spawned every unspawned route fleet in its system (scavengers, patrols from other mods) just to look at them, and those fleets were then despawned again. Uninhabited markets now skip that step. Inhabited markets behave exactly as before.
2. Bipartisan hypercloud terrain. While you are in a different location, the storm simulation of these clouds is paused. Their effects on fleets in that system still apply. Storms there die down while you are away and start up again when you arrive.

In a heavily modded campaign, profiled at 4x speed in hyperspace, this took the hypercloud terrain from 68 samples to 13 and the escort spawns from 77 to 1.

No saved data changes, so saves load with or without the patch.

## Install

Extract the zip into your Starsector `mods` folder and let it overwrite `What We Left Behind/jars/niko_morePlanetaryConditions.jar`. Only use it with What We Left Behind 4.5.3; updating What We Left Behind removes the patch. To remove it, reinstall What We Left Behind 4.5.3.

## Building

`build.ps1` patches the official 4.5.3 jar (it checks the SHA-256) with the bytecode patcher in `patcher/`, adds the helper classes in `src/`, runs the checks in `test/`, loads every patched class against the Starsector API, and writes `dist/WWLB-Performance-Patch-4.5.3.zip`.

```powershell
.\build.ps1 -MpcJar <path to niko_morePlanetaryConditions.jar> -StarsectorCore <starsector-core folder> -KotlinJar <LazyLib-Kotlin.jar>
```

## License and credit

What We Left Behind is by Niko, with sprites by Khepht, and is licensed under [CC BY-NC 4.0](https://creativecommons.org/licenses/by-nc/4.0/). The modified jar and this repository are released under the same license (see `LICENSE`). This patch is not made or endorsed by Niko; please report problems you see with it installed here, not to What We Left Behind.
