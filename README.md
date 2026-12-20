<img width="2035" height="574" alt="LOGO_4" src="https://github.com/user-attachments/assets/b9c0afcf-8c61-497f-a1a4-33ad22396f32" />

___
[![YouTube](https://img.shields.io/badge/28-FF0000?style=for-the-badge&logo=youtube&logoColor=white&label=YouTube)](https://www.youtube.com/@tapeqz) [![Discord](https://img.shields.io/badge/JOIN-5865F2?style=for-the-badge&logo=discord&logoColor=white&label=Discord)](https://discord.gg/wX836fj6pz) [![Modrinth](https://img.shields.io/badge/PROFILE-1bd96a?style=for-the-badge&logo=modrinth&logoColor=white&label=Modrinth)](https://modrinth.com/user/tapeQ) [![CurseForge](https://img.shields.io/badge/PROJECTS-F16436?style=for-the-badge&logo=curseforge&logoColor=white&label=CurseForge)](https://www.curseforge.com/members/tapeq/projects) [![GitHub](https://img.shields.io/badge/Shine-181717?style=for-the-badge&logo=github&logoColor=white&label=GitHub)](https://github.com/tapeQz/Shine) 
___
![DESCRIPTION HEADER](https://cdn.modrinth.com/data/cached_images/12610f312c2104ff2e38408d6b52f9824260434d.png)



# What does it do?
Shine adds these features, **without shaders**:
- Selective Bloom
- Colored lighting
- Rim lighting (outline around blocks)
- Optional disabled shading (cartoonish look)

Little to **no performance loss** when enabled, with support for [Sodium](https://modrinth.com/mod/sodium).

**Highly customizable** and **easy to use** config screen. You can change almost everything to your preference.

**No dependencies**
___
![DEMONSTRATION HEADER](https://cdn.modrinth.com/data/cached_images/ffdae0a44fc0bbc0157a3652aca2549b1046befa.png)

<img width="3840" height="2160" alt="huge_2026-05-18_15 39 55" src="https://github.com/user-attachments/assets/7cbc1608-9877-476c-9ce9-f71d80acfd3e" />
<img width="3840" height="2160" alt="2_1" src="https://github.com/user-attachments/assets/bdcf6166-6b54-4beb-8650-17ebd35c96ee" />
<img width="3840" height="2160" alt="colored light demo" src="https://github.com/user-attachments/assets/e57f2649-a86a-4c07-b233-ea5b756ad4bd" />





___
# NeoForge 1.21.1 port

This branch is a port of Shine 1.0.0 (source as published under the PolyForm Shield License 1.0.0) to **NeoForge 1.21.1**.

- Requires NeoForge 21.1+ and [YetAnotherConfigLib](https://modrinth.com/mod/yacl) 3.6+ for NeoForge 1.21.1.
- Optional: Sodium 0.8.x for NeoForge 1.21.1.
- Config screen: Mods → Shine → Config. Toggle bloom with `B`.

Build with Java 21:

```
./gradlew build
```

The jar is written to `build/libs/`. To try it with Sodium in the dev client, put the Sodium jar into `run/mods/` and run `./gradlew runClient`.

___
# **Incompatible mods**

<details>
<summary>Spoiler</summary>

- nvidium
- immersive portals
- vulkanmod
- sodium core shader support

</details>

___
Copyright © 2026 tapeQ

- **You can include this mod in a modpack**, as long as it provides credit and links to the Modrinth or CurseForge page.
