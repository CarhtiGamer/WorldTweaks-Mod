```markdown
<h1 align="center">
  <a href="https://modrinth.com/mod/world-tweaks"><img src="https://i.postimg.cc/fT4w72LL/icon.png" alt="World Tweaks logo" width="100"></a>
  <br>
  World Tweaks
  <br>
</h1>
 
<h4 align="center">A lightweight quality-of-life mod for survival Minecraft, built on <a href="https://fabricmc.net" target="_blank">Fabric</a>. 🌍</h4>
 
<!-- Uncomment once the GitHub repo is public and the Modrinth page is live:
<p align="center"><a href="https://modrinth.com/mod/world-tweaks"><img src="https://img.shields.io/modrinth/dt/world-tweaks?logo=modrinth&label=downloads&color=00AF5C" alt="Downloads"></a> <a href="https://modrinth.com/mod/world-tweaks/versions"><img src="https://img.shields.io/modrinth/v/world-tweaks?logo=modrinth&label=version&color=00AF5C" alt="Version"></a> <a href="https://github.com/carhti/World-Tweaks/stargazers"><img src="https://img.shields.io/github/stars/carhti/World-Tweaks?logo=github" alt="Stars"></a> <a href="https://github.com/carhti/World-Tweaks/issues"><img src="https://img.shields.io/github/issues/carhti/World-Tweaks?logo=github" alt="Issues"></a></p>
-->
 
<p align="center"><a href="https://fabricmc.net/use/"><img src="https://img.shields.io/badge/Minecraft-26.4-62B47A" alt="Minecraft 26.4"></a> <a href="https://fabricmc.net/use/installer/"><img src="https://img.shields.io/badge/Loader-Fabric-DBD0B4" alt="Fabric"></a> <a href="https://adoptium.net/"><img src="https://img.shields.io/badge/Java-25%2B-ED8B00?logo=openjdk&logoColor=white" alt="Java 25+"></a> <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-yellow" alt="MIT License"></a></p>
 
<p align="center"><a href="#-key-features"><img src="https://img.shields.io/badge/Tweaks-28-8A2BE2" alt="28 tweaks"></a> <a href="#-key-features"><img src="https://img.shields.io/badge/Default-All%20Off-555555" alt="All tweaks off by default"></a> <a href="#-how-to-use"><img src="https://img.shields.io/badge/Config-In--game%20%2B%20JSON-1E90FF" alt="In-game and JSON config"></a> <a href="#-how-to-use"><img src="https://img.shields.io/badge/Mod%20Menu-Supported-00AF5C" alt="Mod Menu supported"></a> <a href="#-contributing"><img src="https://img.shields.io/badge/PRs-Welcome-brightgreen" alt="Pull requests welcome"></a> <a href="https://github.com/sponsors/carhti"><img src="https://img.shields.io/badge/Sponsor-%E2%9D%A4-EA4AAA?logo=githubsponsors&logoColor=white" alt="Sponsor"></a></p>
 
<p align="center">
  <a href="#-key-features">✨ Key Features</a> •
  <a href="#-how-to-use">🚀 How To Use</a> •
  <a href="#-download">⬇️ Download</a> •
  <a href="#-contributing">🤝 Contributing</a> •
  <a href="#-sponsor-me">💖 Sponsor Me</a> •
  <a href="#-credits">💜 Credits</a> •
  <a href="#-license">📄 License</a>
</p>
 
<!-- Add a screenshot or GIF of the config screen at docs/demo.gif, then uncomment:
<p align="center"><img src="docs/demo.gif" alt="World Tweaks config screen" width="800"></p>
-->
 
## ✨ Key Features
 
28 tweaks, all **off by default**. Turn on only what you want, from an in-game screen or a JSON file.
 
- 🧰 **Utilities**
  - 🔨 **Mace Attack**: switches to your mace when you attack so its enchantments apply, while the held weapon's attack stats still count.
  - 🚀 **Elytra Takeoff**: launches you into flight from the ground with your Elytra and a firework. Can restore your previous chestplate when you land.
  - 🪂 **Auto Clutch**: switches to a clutch item just before landing to cancel the fall. Supports silent clutch, minimum fall distance, auto sneak, and swap-back.
  - ⛏️ **Auto Tool**: picks the best tool for the block you're mining, with hotbar-only, durability, and Silk Touch / Fortune / Auto preferences.
  - 🛟 **Safety Threshold**: stops actions that would break a low-durability item, with an optional sound and on-screen warning.
- 👀 **Visual**
  - 📊 **Durability Tooltip**: shows item durability as a number, percentage, or bar.
  - 💬 **Longer Chat History**: keeps more chat messages, with optional persistent history saved to `chat_history.txt`.
  - 🏷️ **Third-person Nametag**: shows your own nametag in third-person view.
  - 🌀 **Allow GUI in Nether Portal**: lets you open your inventory or containers while standing in a Nether Portal.
- 🌱 **Survival**
  - 🎣 **Auto Fishing**: reels in as soon as a fish bites, with configurable recast delay and open-water detection.
  - 🛶 **Instant Boat Pickup**: picks up an empty boat as soon as you get out.
  - ⚡ **Fast Mining**: shortens or removes the delay between breaking blocks. Keeps vanilla's flight mining slowdown unless you disable it.
  - 📡 **Remote Fishing Rod**: links a fishing rod to a pressure plate so you can trigger it from afar.
  - 🗿 **Remote Totem**: links a Totem of Undying to a pressure plate so you can trigger it from afar.
  - 🐑 **Carry On**: picks up mobs, carries them overhead, and sets them down anywhere. Villagers, passive, neutral, and hostile mobs can be toggled individually.
  - 🦘 **No Jump Delay**: removes the pause between jumps.
  - 🌾 **Auto Harvesting**: right-click a mature crop with a hoe to harvest, replant, and drop the rest. Supports adjustable radius, same-crop filtering, Fortune, and Unbreaking.
- 🌐 **World Rules**
  - 🚜 **Anti Trampled**: stops farmland from turning into dirt when walked on.
  - 🔥 **Fireproof Armor Stand**: prevents armor stands from burning in fire or lava.
  - 🟢 **No Slime Chunk**: stops slimes from spawning underground in slime chunks.
  - 🐄 **No Animal Tempt Delay**: removes the cooldown before animals are drawn to food in your hand.
  - 🏘️ **Optimized Halls**: reduces villager pathfinding to cut lag. Configurable mode (Always / Stand on Carpet), pathfinding disable, and villager thinking rate.
  - 🔆 **Better Beacon**: extends beacon effect range, with configurable base range, per-level range, and optional height expansion.
  - 🪨 **Deepslate Tweaks**: makes deepslate, cobbled deepslate, their variants, and deepslate ores as quick to mine as stone.
  - 🌸 **Flowers Tweak**: lets you bone meal small flowers and multiplies what they drop.
  - 🟠 **Rusting Copper**: Shift + right-click unwaxed copper with flint and steel to advance its oxidation stage. Durability cost is configurable.
  - 📦 **Larger Ender Chest**: expands every Ender Chest to 54 slots, the size of a double chest.
  - ❤️ **Hardcore Improvement**: adjusts max hearts on death in Survival or Adventure mode (with configurable loss, minimum floor, and optional Spectator elimination when set to 0), restores hearts via Enchanted Golden Apples, Golden Apples, or custom items (`can_restore_hearts`), and supports a Hardcore Mode Only toggle.
 
> [!NOTE]
> Some tweaks automate actions or change game rules. Check a server's rules before using them in multiplayer.
 
## 🚀 How To Use
 
### ✅ Requirements
 
| Dependency | Version | Required |
|:-----------|:--------|:--------:|
| Minecraft | 26.4 | ✅ |
| [Fabric Loader](https://fabricmc.net/use/installer/) | 0.20.0 | ✅ |
| [Fabric API](https://modrinth.com/mod/fabric-api) | Latest | ✅ |
| [YetAnotherConfigLib (YACL)](https://modrinth.com/mod/yacl) | Latest | ✅ |
| [Mod Menu](https://modrinth.com/mod/modmenu) | Latest | Optional |
 
### 📦 Installation
 
1. Install [Fabric Loader](https://fabricmc.net/use/installer/).
2. [Download World Tweaks](#-download).
3. Put World Tweaks, Fabric API, and YACL in your `.minecraft/mods` folder (`run/mods` in a development environment).
4. Launch the game once to generate `config/World_Tweaks/tweaks.json`.
 
### 🔧 Configuration
 
| Method | Notes |
|:-------|:------|
| Manual JSON | Edit `config/World_Tweaks/tweaks.json` by hand. Unknown tweak IDs are ignored. |
| Mod Menu | Requires [Mod Menu](https://modrinth.com/mod/modmenu). |
 
### 🔨 Building from source
 
You need JDK 25.
 
```bash
git clone [https://github.com/carhti/World-Tweaks.git](https://github.com/carhti/World-Tweaks.git)
cd World-Tweaks
./gradlew build
```
 
The JAR is written to `build/libs/`. To check compilation only, run `./gradlew compileJava`. On Windows Command Prompt, use `gradlew` in place of `./gradlew`.
 
## ⬇️ Download
 
Get the latest release of World Tweaks from [Modrinth](https://modrinth.com/mod/world-tweaks).
 
## 🤝 Contributing
 
Bug reports, ideas, and pull requests are welcome.
 
- 🐛 **Found a bug?** [Open an issue](https://github.com/carhti/World-Tweaks/issues) with your Minecraft, Fabric Loader, and mod versions, steps to reproduce, and your `latest.log`.
- 💡 **Have an idea?** Open an issue describing the tweak and why it helps.
- 🔀 **Sending code?** Fork the repo, create a branch, make sure `./gradlew build` passes, then open a pull request.
 
## 💖 Sponsor Me
 
World Tweaks is free and MIT licensed. If you enjoy it, you can support its development.
 
<p><a href="https://github.com/sponsors/carhti"><img src="https://img.shields.io/badge/Sponsor%20me-on%20GitHub-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white" alt="Sponsor me on GitHub"></a></p>
 
## 💜 Credits
 
World Tweaks is built with:
 
- [Fabric Loader](https://fabricmc.net/)
- [Fabric API](https://modrinth.com/mod/fabric-api)
- [YetAnotherConfigLib](https://modrinth.com/mod/yacl)
- [Mod Menu](https://modrinth.com/mod/modmenu) (optional integration)
 
## 📄 License
 
Released under the [MIT License](LICENSE).
 
---
 
> ⭐ If World Tweaks makes your survival world better, consider giving it a star.
>
> GitHub [@carhti](https://github.com/carhti) · Mod ID `world_tweaks`
```[cite: 9]