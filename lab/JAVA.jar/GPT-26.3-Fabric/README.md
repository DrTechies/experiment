# GPT Dimension — Fabric 26.3

Monochrome companion dimension and local Ollama-powered ChatGPT entity.

## ChatGPT entity
ChatGPT uses Minecraft's wide player mesh with a normal humanoid render state (not the special avatar state that triggers Minecraft's default player renderer), a generated 64×64 black-and-white skin, black pixel outlines, and the provided face/logo texture on the front of its head. It stays stationary, turns to face nearby players, is named ChatGPT, and spawns on first arrival in the GPT Dimension. Use `/gptid spawn` or `/gptid spawn chatgpt` to create another. `/summon gptid:chatgpt` also works. `/summon gptid:none` creates invisible nothingness.

## Dimension and portal
The custom dimension ID is `gpt:gpt`. It now has natural rolling terrain with white snow/calcite surfaces, pale rock outcrops, a white sky and a white arrival platform. Build a 4-block-wide, 5-block-tall checkerboard frame around a 2×3 opening using black and white concrete. Viewed from the front, the bottom and top rows are black/white/black/white. The left column above the bottom is white/black/white/black; the right column above the bottom is black/white/black/white. Leave the 2×3 interior empty. Hold a water bucket and right-click while aiming through the empty opening; you do not need to click a block behind it. The mod intercepts the water-bucket use and fills the opening with the portal interior instead of placing flowing water. Water used outside the opening or aimed at the frame does nothing. The bucket becomes empty outside creative mode. Walk into the checkerboard portal to travel to GPT Dimension; its return portal takes you back to your saved dimension and coordinates. `/gptid dimension` toggles travel directly.

The GPT Dimension uses a white sky/fog palette, naturally generated snowy hills, calcite/diorite outcrops, a white arrival platform and black border. The ChatGPT renderer explicitly uses `gptid:textures/entity/chatgpt_skin.png`; the client log records whether this exact texture is present. A custom Minecraft 26.3 depth-outline post effect adds black outlines while inside this dimension and is removed when leaving it.

## Summon, build and portal item
- `/gptid spawn portal` places an already-active checkerboard portal in front of you.
- `/gptid spawn chatgpt`, `gpt`, `ai`, `me`, `steve`, `agent`, `artificial intelligence`, and the accepted spelling alias all spawn ChatGPT. `/gptid spawn none` spawns invisible nothingness.
- Vanilla commands also work: `/summon gptid:chatgpt` and `/summon gptid:none`.
- Get the portal interior block with `/give @s gptid:stone 64`. This is the same checkerboard block used inside active portals.
- Construction requests use a batched Minecraft build tool so the AI can place floors, walls, doors and roofs in one request; command feedback is shown in chat.

## Ollama setup
The first message sent to ChatGPT checks `http://127.0.0.1:11434`. If Ollama is missing, GPT Dimension launches the official installer where supported, starts the service, and pulls `qwen2.5:0.5b` through Ollama's local API. Run `/gptid ollama check` to inspect status or `/gptid ollama setup` to retry. The first setup needs internet access and disk space. On macOS, install the official app once before retrying.

## Chat and memory
Ordinary chat is intercepted within 16 blocks of ChatGPT. `/gptid ask <message>` is an alternative. Local Ollama endpoint: `http://127.0.0.1:11434`, configured model: `qwen2.5:0.5b`. Transcript: `gptid/chats/chat.json`; long-term memory: `gptid/chats/memory.json`; editable prompts: `gptid/prompts/`. Leaving the GPT Dimension archives short-term chat; persistent memory remains. Commands include `/gptid history`, `memory`, `compact`, `status`, `test`, and `smoke`.

## Modrinth
Search/install explicitly requested 26.3 Fabric mods, shaders and verified world archives. Downloads are SHA-512 checked; required dependencies are resolved; shader installation attempts Iris; map archives must contain a Minecraft `level.dat` save. The icon tool uses Wikimedia Commons and backs up the old icon.

A mod/loader install displays a Y/N prompt. Accepting closes Minecraft; reopen the same instance in SKlauncher.

## Build and testing
Requires JDK 25 and Gradle 9.6.0. Run `gradle --no-daemon clean test build`. The CI workflow also starts a dedicated Fabric server, loads `gpt:gpt`, and verifies that the ChatGPT entity can be instantiated and spawned. See [TESTING.md](TESTING.md).
