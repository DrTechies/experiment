# GPT Dimension — live test checklist

## Automated checks already run in CI
- Gradle `clean test build` succeeds on JDK 25 / Gradle 9.6.
- JUnit checks validate the generated 64×64 Steve skin, 16×16 pure-black-and-white face artwork, the exact 4×5 checkerboard portal border and 2×3 opening, Modrinth compatibility and archive-path safety, transcript archival, 20-step compaction, persistent memory and post-effect resources.
- The workflow validates all JSON resources and verifies that the built JAR includes the dimension, biome, ChatGPT entity, Modrinth integration, checkerboard portal texture and outline shaders.
- CI starts a real Fabric 26.3 dedicated server, loads `gpt:gpt`, runs `gptid smoke`, and confirms the ChatGPT entity factory can create and spawn the entity.

## Install
1. Put `lab/JAVA.jar/GPT-26.3-Fabric.jar` in the SKlauncher instance's `mods/` folder.
2. Launch Minecraft 26.3 with Fabric Loader 0.19.5+ and Fabric API 0.170.0+26.3.
3. Start a single-player world with cheats enabled or join a server where you have permission to use the mod commands.

## In-game checks
1. Run `/gptid test`. Confirm the dimension and portal are registered and see whether the local Ollama and Modrinth APIs respond.
2. To build the portal, make a 4×5 checkerboard frame from black and white concrete around a clear 2×3 opening. Viewed from the front:
   - Bottom row: black, white, black, white.
   - Left column above the bottom: white, black, white, black.
   - Right column above the bottom: black, white, black, white.
   - Top row: black, white, black, white.
3. Aim through the 2×3 opening at a block behind the frame and right-click with a water bucket. Water used outside the opening, or aimed at a frame block, must not activate it. Outside creative mode, the water bucket becomes an empty bucket. Walk into the checkerboard portal.
4. Run `/gptid dimension` to enter GPT Dimension. Confirm the environment is white and visible geometry has black depth outlines. Run the command again or use the return portal to leave; the outline should disappear.
5. Confirm a stationary Steve-proportioned ChatGPT entity with the white/black skin and logo appears beside the arrival platform and faces you. Use `/gptid spawn` to create another in the current world.
6. Stand within 16 blocks of ChatGPT and send ordinary chat. Check the reply and typewriter output. Check that user messages, assistant replies, tool calls and tool results are recorded in `gptid/chats/chat.json`.
7. Use `/gptid history`, `/gptid memory` and `/gptid compact`. Compaction should show 20 stages from 5% through 100%; leaving GPT Dimension archives short-term chat while long-term memory remains.
8. Ask ChatGPT to search Modrinth for a Minecraft 26.3 Fabric mod or shader. Install only after you explicitly ask. Test `/gptid N` and `/gptid Y`; accepting closes Minecraft, then reopen the same instance in SKlauncher.
9. Test the world-icon tool and confirm that it writes a 64×64 `icon.png` and backs up the previous icon.

## Important limits
CI verifies dedicated-server startup and server-side entity construction. It does not run the SKlauncher client, inspect client-side rendering on your GPU, or access your local Ollama process. The final visual, shader, chat and restart checks above must therefore be run in the installed client.

Modrinth search uses its API directly rather than opening Chrome/Playwright. World search uses Modrinth modpack projects and only accepts archives containing an actual Minecraft `level.dat` save; a standard MRPACK profile that has no world save is correctly rejected.
