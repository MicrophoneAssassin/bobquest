"""Builds the Bobquest modpack for the Modrinth App, Prism Launcher and other launchers that read .mrpack files.

    .\\gradlew.bat build
    python tools/modpack.py

Writes build/modpack/Bobquest-<version>.mrpack. Other mods are only linked: the launcher downloads them from
Modrinth, so their jars are not redistributed. Bobquest's own jar is inside the pack, and so are the mods in
BUNDLED, which aren't on Modrinth and whose licenses allow it. Everything in modpack/ (the other mods' settings)
is copied into the game folder; the world layout there comes from tools/world_layout.py.

MODS is the pack's mod list. Keep the versions the same as in docs/INSTALL.md and gradle.properties.
"""
import hashlib
import json
import sys
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
API = "https://api.modrinth.com/v2/versions?ids="

BOTH = {"client": "required", "server": "required"}
CLIENT_OPTIONAL = {"client": "optional", "server": "unsupported"}

# Modrinth version id (the last part of the version page's address), expected file name, who needs it.
# Structure mods are needed on the client too, for single player.
MODS = [
    ("Gzh2DpBL", "irons_spellbooks-1.21.1-3.16.4.jar", BOTH),
    ("LCz9eJnc", "irons_lib-1.21.1-2.1.1.jar", BOTH),
    ("k7D9pAsm", "geckolib-neoforge-1.21.1-4.9.6.jar", BOTH),
    ("yohfFbgD", "curios-neoforge-9.5.1+1.21.1.jar", BOTH),
    ("q60QWuOK", "player-animation-lib-forge-2.0.1+1.21.1.jar", BOTH),
    ("D6aZn0Em", "YungsBetterDungeons-1.21.1-NeoForge-5.1.4.jar", BOTH),
    ("2prKITKh", "YungsApi-1.21.1-NeoForge-5.1.9.jar", BOTH),
    ("MXU49bpN", "Structory_1.21.x_v1.3.14.jar", BOTH),
    ("lefqbuOP", "Structory_Towers_1.21.x_v1.0.15.jar", BOTH),
    ("BYUUUeZA", "dungeons-and-taverns-v4.4.4.jar", BOTH),
    ("DZxwgj6V", "t_and_t-fabric-neoforge-1.13.11.jar", BOTH),
    ("Sduz0AWP", "cristellib-neoforge-1.21.1-3.1.7.jar", BOTH),  # Towns and Towers needs it
    ("izKINKFg", "cloth-config-15.0.140-neoforge.jar", BOTH),  # Cristel Lib needs it
    ("6UOBpZOC", "ModernMinecarts_1.3.1_NeoForge_1.21-1.21.1.jar", BOTH),
    ("BQsbvbcs", "friendsandfoes-neoforge-5.0.7+mc1.21.1.jar", BOTH),
    ("Efvt97uC", "variantsandventures-neoforge-1.0.30+mc1.21.1.jar", BOTH),
    ("HNrAYCLH", "CreeperOverhaul-neoforge-1.21.1-4.0.6.jar", BOTH),
    ("x99nCLTm", "resourcefullib-neoforge-1.21-3.0.12.jar", BOTH),  # the two above need it
    ("lSbyRD6v", "resourcefulconfig-neoforge-1.21-3.0.11.jar", BOTH),  # Creeper Overhaul needs it
    ("U6kExSSz", "cosmeticarmorreworkedforked-neoforge-1.21.1-0.0.4.jar", BOTH),
    ("xGfBrBzj", "architectury-13.0.12-neoforge.jar", BOTH),  # Cosmetic Armor Reworked Forked and Critters and Companions need it
    ("cugGiMKt", "another_furniture-neoforge-4.0.3.jar", BOTH),
    ("JtPCk233", "astikorcartsredux-1.2.4.jar", BOTH),
    ("DIRZhymX", "horseman-neoforge-1.21.1-1.5.15.jar", BOTH),
    ("oMjJlMk8", "callablehorses-neoforge-1.21.1-2.0.0.jar", BOTH),
    ("2iLK0Wz6", "smallships-neoforge-1.21.1-2.0.2.jar", BOTH),
    ("IY93YaEe", "Terralith_1.21.1_v2.6.2_Neoforge.jar", BOTH),
    ("cZu4cHY3", "lithostitched-1.8.1-neoforge-21.1.jar", BOTH),  # Terralith needs it
    ("XTVZDOol", "FarmersDelight-1.21.1-1.3.4.jar", BOTH),
    ("MbcR48Ou", "BrewinAndChewin-neoforge-4.5.0+1.21.1.jar", BOTH),
    ("lMfuK0o7", "artifacts-neoforge-13.2.5.jar", BOTH),
    ("9Yn8ig4c", "naturalist-2.0.7-neoforge-1.21.1.jar", BOTH),
    ("zEJAY7PW", "crittersandcompanions-neoforge-1.21.1-2.7.1.jar", BOTH),
    ("7TVdVtxF", "yet_another_config_lib_v3-3.8.2+1.21.1-neoforge.jar", BOTH),  # Critters and Companions needs it
    ("Tm7MSuJT", "ModernCompanions-4.45.jar", BOTH),
    ("a2kHLUMF", "easy_npc-neoforge-1.21.1-7.22.2.jar", BOTH),  # townspeople
    ("qolm27Hq", "journeymap-neoforge-1.21.1-6.0.11.jar", CLIENT_OPTIONAL),
    ("eYz2YBGT", "Jade-1.21.1-NeoForge-15.10.6.jar", BOTH),
    ("3kpPjcTc", "comforts-neoforge-9.0.5+1.21.1.jar", BOTH),
    ("SElnDbg1", "corpse-neoforge-1.21.1-1.1.22.jar", BOTH),
    ("IktklYWh", "enchdesc-neoforge-1.21.1-21.1.11.jar", BOTH),
    ("EE1FHDyD", "prickle-neoforge-1.21.1-21.1.11.jar", BOTH),  # Enchantment Descriptions needs it
    ("1sdJl7J1", "bookshelf-neoforge-1.21.1-21.1.81.jar", BOTH),  # Enchantment Descriptions needs it
    ("vjuNnHLv", "InventoryProfilesNext-neoforge-1.21.1-2.2.5.jar", CLIENT_OPTIONAL),
    ("BGe4KMlE", "libIPN-neoforge-1.21.1-6.6.3.jar", CLIENT_OPTIONAL),  # Inventory Profiles Next needs it
    ("9ZlVvei8", "kotlinforforge-5.13.0-all.jar", CLIENT_OPTIONAL),  # Inventory Profiles Next and libIPN need it
    ("vhkbiwCN", "sophisticatedbackpacks-1.21.1-3.26.27.2292.jar", BOTH),
    ("SK3rLYCp", "sophisticatedcore-1.21.1-1.5.49.2524.jar", BOTH),  # Sophisticated Backpacks needs it
]

# Address, file name, sha256. Only mods that aren't on Modrinth and may be shared in a modpack.
BUNDLED = [
    # CC BY-NC-SA 4.0 with a permission for modpacks; the license is inside the jar. github.com/CappleApple/boundednotfree
    ("https://edge.forgecdn.net/files/8859/916/boundednotfree-1.3.5.jar", "boundednotfree-1.3.5.jar",
     "0f7544ba9a9d4a3a49ee4a1a2a71fdd9093fb984d18754e930ee895924315f81"),
]


def properties():
    lines = (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
    return dict(line.split("=", 1) for line in lines if "=" in line and not line.startswith("#"))


def linked_files():
    ids = json.dumps([version for version, _, _ in MODS])
    request = urllib.request.Request(API + urllib.parse.quote(ids), headers={"User-Agent": "modpack-builder"})
    with urllib.request.urlopen(request, timeout=30) as response:
        versions = {version["id"]: version for version in json.load(response)}
    files = []
    for version_id, name, env in MODS:
        if version_id not in versions:
            sys.exit(f"Modrinth has no version {version_id} ({name})")
        file = next((f for f in versions[version_id]["files"] if f["filename"] == name), None)
        if file is None:
            sys.exit(f"Modrinth version {version_id} has no file called {name}")
        files.append({
            "path": f"mods/{name}",
            "hashes": {"sha1": file["hashes"]["sha1"], "sha512": file["hashes"]["sha512"]},
            "env": env,
            "downloads": [file["url"]],
            "fileSize": file["size"],
        })
    return files


def bundled_files():
    files = {}
    for url, name, sha256 in BUNDLED:
        request = urllib.request.Request(url, headers={"User-Agent": "modpack-builder"})
        with urllib.request.urlopen(request, timeout=60) as response:
            data = response.read()
        if hashlib.sha256(data).hexdigest() != sha256:
            sys.exit(f"{name} isn't the file it was when it was added to the pack")
        files[name] = data
    return files


def main():
    props = properties()
    version = props["mod_version"]
    jar = ROOT / "build" / "libs" / f"bobquest-{version}.jar"
    if not jar.exists():
        sys.exit(f"{jar} is missing: run gradlew build first")
    index = {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": version,
        "name": "Bobquest",
        "summary": "RPG skills, perks, magic, towns and exploration for a small group of friends.",
        "files": linked_files(),
        "dependencies": {"minecraft": props["minecraft_version"], "neoforge": props["neo_version"]},
    }
    out = ROOT / "build" / "modpack" / f"Bobquest-{version}.mrpack"
    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as pack:
        pack.writestr("modrinth.index.json", json.dumps(index, indent=2))
        pack.write(jar, f"overrides/mods/{jar.name}")
        for name, data in bundled_files().items():
            pack.writestr(f"overrides/mods/{name}", data)
        for file in sorted((ROOT / "modpack").rglob("*")):
            if file.is_file():
                pack.write(file, f"overrides/{file.relative_to(ROOT / 'modpack').as_posix()}")
    print(f"{out.relative_to(ROOT)}: {len(MODS)} linked mods, {len(BUNDLED)} bundled and {jar.name}")
    print(f"{jar.name} sha256 {hashlib.sha256(jar.read_bytes()).hexdigest()}")


if __name__ == "__main__":
    main()
