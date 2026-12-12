# RaindanceMC/minions

- **`minions-module`**: Rain's Flexible Modules, Minions. Small helpers that work real farms in the world: a farmer harvests and replants crops, a harvester cuts melons, pumpkins, cane, bamboo and cactus, a lumberjack fells grown trees and replants them, a shepherd shears, collects eggs and breeds animals. What they gather goes into a chest beside them or into their own storage.
- **`minions-standalone`**: Rain's Minions as a plugin of its own.

Bought and upgraded with Drachma along Core's rarity ladder (common to mythic), never with real money. `/minions` lists your minions and sells common ones and slots; `/give <player> minions:<job>-<tier>` hands out any job at any tier.

A minion works only while its chunk is loaded and never loads one. Asleep, it makes up for the time on waking, capped by its tier. It touches only blocks its owner may break, changes them directly (no break events, so no job pay and no skill experience) and never fakes a player.

Part of [RaindanceMC](https://github.com/RaindanceMC); built on RainsCore and the shared parent in `framework`.

## Looks

`art/pack.py` writes one item model per bone and job into the module's pack (`rainsminions` namespace), with the joint at each model's centre. `MinionBody` holds the matching skeleton; `MinionsPackTest` checks every bone, star and badge ships.

## Bedrock

Geyser draws no display entities, so for Bedrock players Core's `Figure.forBedrock` adds one small invisible armor stand per bone. Only Bedrock players are sent them. Each stand wears its bone's look as a helmet and turns its head the way the bone turns. A carried harvest is held in a stand's hand. `art/pack.py` also writes the Bedrock pack (geometry plus attachable per look) and the Geyser mapping.

On start the plugin writes both to `plugins/RainsMinions/bedrock/`. To set it up, copy `rainsminions.mcpack` into Geyser's `packs/` and `rainsminions.json` into its `custom_mappings/`. Geyser needs `enable-custom-content: true`, and only reads both files when it restarts. Without them, Bedrock players see the minion's hitbox and nothing else. The setting `bedrock` switches the stand-ins off.

## Build

```
mvn clean install
```

Needs Java 25 and read access to `packages.tstieh.de`.
