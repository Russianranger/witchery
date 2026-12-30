# Witchery expansion handoff

## Working agreement

Work in Russianranger/witchery on `feature/supernatural-progression`, based on Auram 1.0.8 at `08fb43c3`. The baseline is Forge 1.20.1, Java 17. Keep Witchery playable in single-player without a network or an RPG pack. A user who keeps their existing world should be able to ignore the new progression.

## First pass

- Build an optional grimoire with seven supernatural paths, familiar training and night encounters. Connect progression to survival actions that the server can verify.
- Read the Mine and Slash character slot and level for pack play. Keep the new data independent of prior transformation ranks. Provide separate pack overrides and a player guide.
- Use the [DoomCat 0.1.69 notes](https://www.curseforge.com/minecraft/mc-mods/witchery-unofficial-port/files/10705793) as a behavior checklist. No third-party port source, JAR or assets are included. MCA’s 1.20.1 VillagerEntityMCA extends Villager. Review exact entity-type comparisons separately from inheritance checks.
- Confirm the build locally. Follow the repository’s Java 17 instructions. Avoid the machine-specific deploy task. Record unfinished checks here before handing off.

## Pack evidence

The [2.1.4 client export](https://www.curseforge.com/minecraft/modpacks/craft-to-exile-2/files/8853074) specifies Forge 47.4.23 and Mine and Slash file 8852784 (6.4.13). Its defaultconfigs/mine_and_slash_compatibility-server.toml selects ORIGINAL_MODE with DAMAGE_OVERRIDE. Keep Mine and Slash responsible for damage and loot. Its public 1.20-Forge source branch is older than this pack. Recheck optional APIs against the pinned file when updating.

## Release scope

No release is requested at this stage. Do not infer a right to redistribute an upstream binary from repository access. Record provenance and any permissions separately before distributing a modified build. Keep original saves and launcher instances backed up. Use disposable worlds for the first compatibility tests.
