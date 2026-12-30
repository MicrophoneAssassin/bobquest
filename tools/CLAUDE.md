# Notes for `tools/`

Run these from the repo root. Never edit what they generate by hand.

```powershell
python tools/perks.py              # regenerate PerkList.java, perk lang entries and docs/PERKS.md
python tools/uniques.py            # redraw the unique items' textures and models
python tools/wands.py              # redraw the wands' textures and models
python tools/artifacts.py          # redraw the artifacts' textures, models and pedestals
python tools/structures.py         # regenerate worldgen JSON, place names and docs/STRUCTURES.md
python tools/world_layout.py       # after changing a biome's danger: the modpack's world layout (Bounded Not Free)
python tools/modpack.py            # after build: the .mrpack modpack in build/modpack; its mod list is in the script, other mods' settings in modpack/
```

- `structures.py`: the single source of truth for generated structures. It writes `data/bobquest/worldgen/{structure,structure_set,template_pool,processor_list}`, the `bobquest:generated_places` and `other_mod_places` tags (parts of `discoverable`; the second lists optional mods' structures), one tag per kind of place (`dungeons`, `taverns`, `towers`, `settlements`, `ocean_structures`; at most one per structure), place names and `docs/STRUCTURES.md`. Builds are `.nbt` files in `data/bobquest/structure/`. Never edit the generated JSON by hand. Places made of saved pieces can use `pools` (jigsaw); the script checks every jigsaw's pool and target names. `tools/nbt.py` reads/writes `.nbt`.

- `perks.py`: the single source of truth for perks. Set a perk's `active` flag to `True` there once its effect is built, then rerun it.

The other drawing scripts are covered where their items are: `gear/CLAUDE.md` (uniques), `magic/CLAUDE.md` (wands) and `artifact/CLAUDE.md` (artifacts), all under `src/main/java/dev/bobquest/`.
