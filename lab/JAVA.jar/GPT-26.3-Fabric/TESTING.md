# GPT Dimension test checklist

CI runs JUnit tests, validates JSON resources, compiles the mod and checks required JAR entries.

1. Put `lab/JAVA.jar/GPT-26.3-Fabric.jar` in the SKlauncher instance's `mods/` folder.
2. Launch Minecraft 26.3 with Fabric Loader 0.19.5+ and Fabric API 0.170.0+26.3.
3. Run `/gptid test`. Confirm dimension/portal are loaded and Ollama/Modrinth checks are reported.
4. Run `/gptid dimension` to enter GPT Dimension, then use the return portal or run the command again.
5. In the source world, build a 4×5 obsidian frame around a 2×3 opening. Right-click an obsidian frame block with a lava bucket.
6. Run `/gptid spawn`, stand within 16 blocks and send ordinary chat. Check transcript logging, AI response, internal tools and typewriter.
7. Test `/gptid history`, `/gptid memory` and `/gptid compact`. Leaving GPT Dimension should archive short-term chat and preserve long-term memory.
8. Search Modrinth for a 26.3 Fabric mod or shader. Install only after explicit approval. Test both `/gptid N` and `/gptid Y`; Y closes Minecraft so the same instance can be reopened from SKlauncher.
9. Test world icon update and ensure the prior icon backup is created.

CI cannot start SKlauncher, access local Ollama or verify live rendering; complete those checks in the game. Modrinth's world search uses modpack releases and accepts only archives containing a valid world save.
