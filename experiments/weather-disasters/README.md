# Weather Disasters (Fabric, Minecraft 26.3, needs Fabric API)

`/disaster true <name>` and `/disaster false <name>`, where name is `flood`, `tornado`, `lightning`, `hail` or `earthquake`.
`/disaster false all` stops everything. Random disasters happen now and then; `/disaster false natural` turns that off.

Tornadoes, earthquakes and lightning can damage builds. `/gamerule mob_griefing false` prevents it (it also stops creeper damage).

Walls now keep disasters out. `examples/Bunker.mlmc` (made by `tools/gen_bunker.py`) is a storm bunker.
