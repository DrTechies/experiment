# GPT Dimension — live test checklist

## Automated checks already run in CI
- Gradle `clean test build bundleFullModpack` succeeds on JDK 25 / Gradle 9.6.
- JUnit checks validate the generated 64×64 Steve skin, 8×8 user-supplied black-and-white face artwork, the exact 4×5 checkerboard portal border and 2×3 opening, spawn aliases, the noise-based dimension generator and the `gptid:stone` item definition, Modrinth compatibility and archive-path safety, transcript archival, 20-step compaction, persistent memory and post-effect resources.
- The workflow validates all JSON resources and verifies that the built JAR includes the dimension, biome, ChatGPT entity, Modrinth integration, checkerboard portal texture and outline shaders.
- Required mod metadata tests verify `ollama_api`, `remote_map_build_api`, YACL and GeckoLib dependencies. CI checks that the full bundle includes the main mod, both custom APIs, YACL and GeckoLib.
- CI starts a real Fabric 26.3 dedicated server, loads `gpt:gpt`, runs `gptid smoke`, and confirms the ChatGPT and invisible nothingness entity factories can spawn their entities. It also rejects the special `AvatarRenderState` in ChatGPT's renderer: Minecraft 26.3 routes that state to its vanilla player renderer, so the mod uses a normal `HumanoidRenderState` with the wide player model layer.

## Install
1. Close Minecraft. Remove every older `GPT-26.3-Fabric*.jar` / `gpt-dimension-*.jar` copy from this instance's `mods/` folder, then put the new `GPT-26.3-Fabric.jar` there. Do not leave two versions installed.
2. Extract `GPT-26.3-Fabric-Full-Mods.zip` and put every JAR inside its `mods/` folder into the same SKlauncher instance. Launch Minecraft 26.3 with Fabric Loader 0.19.5+.
3. Start a single-player world with cheats enabled or join a server where you have permission to use the mod commands.

## In-game checks
1. Run `/gptid test`. Confirm the dimension and portal are registered and see whether the local Ollama and Modrinth APIs respond.
2. To build the portal, make a 4×5 checkerboard frame from black and white concrete around a clear 2×3 opening. Viewed from the front:
   - Bottom row: black, white, black, white.
   - Left column above the bottom: white, black, white, black.
   - Right column above the bottom: black, white, black, white.
   - Top row: black, white, black, white.
3. Hold a water bucket, aim through the empty 2×3 opening, and right-click (you can right-click the air opening itself; you do not need a block behind it). The mod should fill the opening with `gptid:stone` and consume the water bucket outside creative mode. Water used outside the opening or aimed at a frame block must not activate it. Walk into the checkerboard portal.
4. Run `/gptid dimension` to enter GPT Dimension. Confirm that natural rolling hills and pale rock outcrops are covered in white snow/calcite, and visible geometry has black depth outlines. Run the command again or use the return portal to leave; the outline should disappear.
5. Confirm ChatGPT's GeckoLib rig appears beside the arrival platform and faces you. Test idle, thinking, executing and hit-reaction animations in the client. Test `/summon gptid:chatgpt`, `/summon gptid:none`, `/gptid spawn portal`, `/gptid spawn artificial intelligence`, and `/give @s gptid:stone 64`. Check `latest.log` for `[GPTID] Registered gptid:chatgpt client renderer`, `ChatGPT renderer constructed`, and `ChatGPT texture is present in the active resource manager`. These prove the custom renderer was selected and the dedicated texture was found. The renderer uses a normal humanoid state; the special avatar state would be handled by Minecraft's default player renderer. Use `/gptid spawn` to create another in the current world.
6. Run `/gptid-config`. Confirm the provider is initially `None`, then select one you are authorized to use, enter its model/path/key as applicable, and Save. Check that a remote endpoint is rejected until explicit opt-in. Confirm that planner summaries go into `gptid/chats/planning.json` and player-facing replies/tools remain in `chat.json`. Stand within 16 blocks of ChatGPT and send ordinary chat. Ask it to build a small house 20 blocks ahead; verify several block-placement commands run, Minecraft feedback is visible, and the AI reports results. Check that user messages, assistant replies, tool calls and tool results are recorded in `gptid/chats/chat.json`.
7. Use `/gptid history`, `/gptid memory` and `/gptid compact`. Compaction should show 20 stages from 5% through 100%; leaving GPT Dimension archives short-term chat while long-term memory remains.
8. Ask ChatGPT to search Modrinth for a Minecraft 26.3 Fabric mod or shader. Install only after you explicitly ask. Test `/gptid N` and `/gptid Y`; accepting closes Minecraft, then reopen the same instance in SKlauncher.
9. Test the world-icon tool and confirm that it writes a 64×64 `icon.png` and backs up the previous icon.

## Important limits
CI verifies dedicated-server startup and server-side entity construction, and checks that the compiled renderer points to a packaged 64×64 monochrome texture. It does not run the SKlauncher client or inspect client-side rendering on your GPU. CI compiles the GeckoLib model/renderer and validates required mod metadata and bundle contents, but does not run the graphical client. Actual animations and the YACL screen require an in-game client test. Ollama installation/pulls and remote-provider billing are not simulated by CI. The final visual, shader, chat and restart checks above must therefore be run in the installed client.

Modrinth search uses its API directly rather than opening Chrome/Playwright. World search uses Modrinth modpack projects and only accepts archives containing an actual Minecraft `level.dat` save; a standard MRPACK profile that has no world save is correctly rejected.
