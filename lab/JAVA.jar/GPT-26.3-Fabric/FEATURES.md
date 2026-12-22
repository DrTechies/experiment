# GPT Dimension — feature status

## ChatGPT entity appearance

Implemented:
- Registered entity ID: `gptid:chatgpt`.
- Summonable as `/summon gptid:chatgpt`.
- Convenience command: `/gptid spawn`.
- Uses Minecraft's vanilla `PlayerModel` with the standard wide/Steve proportions and standard 64x64 skin UV layout.
- The entity is a normal living mob (`PathfinderMob`) so it follows the usual living-entity rendering pipeline.
- Custom 64x64 white skin with black pixel outlines and the supplied ChatGPT face artwork on the front of the head.
- No hand-built cuboids or custom mesh geometry.
- Stationary, no AI, persistent, non-damaging and non-pushable.
- Client renderer uses `HumanoidMobRenderer` and the vanilla `ModelLayers.PLAYER` layer.

## Build notes
- Minecraft 26.3 official unobfuscated names are used.
- JDK 25, Fabric Loader 0.19.5, Fabric API 0.170.0+26.3, Loom 1.17.1, Gradle 9.6.0.
- GitHub Actions builds and copies the JAR to `lab/JAVA.jar/GPT-26.3-Fabric.jar`.

## Other implementation status
- AI chat, prompt loading, tool dispatch, compaction progress and typewriter output are implemented in source and have passed the GitHub Actions compile/package workflow.
- Actual in-game visual testing is still required.
- Full GPT dimension, portal, world generation and Modrinth automation remain separate work.
