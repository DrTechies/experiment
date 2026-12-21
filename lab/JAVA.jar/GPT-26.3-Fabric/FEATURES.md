# GPT Dimension — feature status

## ChatGPT entity implementation

Implemented in source:
- Registered Fabric entity ID: `gptid:chatgpt`.
- Summonable as `/summon gptid:chatgpt`.
- Convenience command: `/gptid spawn`.
- Fixed visible custom name: `ChatGPT`.
- Persistent, stationary, non-damaging, non-pushable companion entity.
- 3D block humanoid built procedurally from cuboids.
- Pure-white head, torso, arms and legs with black silhouette outlines.
- User-provided 32×32 front-face texture, also embedded as Base64 in `ChatGptEntityAppearance.java`.
- Client-side renderer registration and render-state class.
- Right-click interaction responds with a short greeting.

## Build notes
- Minecraft 26.3 official unobfuscated names are used; no Yarn mapping dependency.
- JDK 25, Fabric Loader 0.19.5, Fabric API 0.170.0+26.3, Loom 1.17.1, Gradle 9.6.0.
- GitHub Actions builds and copies the JAR to `lab/JAVA.jar/GPT-26.3-Fabric.jar`.

## Still separate from this entity milestone
- AI conversation UI and direct chat-to-Ollama integration.
- Full GPT dimension, portal and world-generation implementation.
- Modrinth browser automation, maps, shaderpacks, world-icon management and restart workflow.
- In-game visual test on Minecraft 26.3.
