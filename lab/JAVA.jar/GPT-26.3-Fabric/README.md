# GPT Dimension — Fabric 26.3

Monochrome companion dimension and local Ollama-powered ChatGPT entity.

## ChatGPT entity
ChatGPT uses Minecraft's wide player mesh with a normal humanoid render state (not the special avatar state that triggers Minecraft's default player renderer), a generated 64×64 black-and-white skin, black pixel outlines, and the provided face/logo texture on the front of its head. It stays stationary, turns to face nearby players, is named ChatGPT, and spawns on first arrival in the GPT Dimension. Use `/gptid spawn` to create another companion in the current world.

## Dimension and portal
The custom dimension ID is `gpt:gpt`. Build a 4-block-wide, 5-block-tall checkerboard frame around a 2×3 opening using black and white concrete. Viewed from the front, the bottom and top rows are black/white/black/white. The left column above the bottom is white/black/white/black; the right column above the bottom is black/white/black/white. Leave the 2×3 interior empty. Aim through the opening at a block behind it and right-click with a water bucket. The portal activates only when the ray passes through the opening of the exact checkerboard frame; using water elsewhere or aiming at the frame does nothing. The water bucket is consumed outside creative mode. Walk into the checkerboard portal to travel to GPT Dimension; its return portal takes you back to your saved dimension and coordinates. `/gptid dimension` toggles travel directly.

The GPT Dimension uses a white sky/fog palette, white arrival platform and black border. The ChatGPT renderer explicitly uses `gptid:textures/entity/chatgpt_skin.png`; the client log records whether this exact texture is present. A custom Minecraft 26.3 depth-outline post effect adds black outlines while inside this dimension and is removed when leaving it.

## Chat and memory
Ordinary chat is intercepted within 16 blocks of ChatGPT. `/gptid ask <message>` is an alternative. Local Ollama endpoint: `http://127.0.0.1:11434`, configured model: `qwen2.5:0.5b`. Transcript: `gptid/chats/chat.json`; long-term memory: `gptid/chats/memory.json`; editable prompts: `gptid/prompts/`. Leaving the GPT Dimension archives short-term chat; persistent memory remains. Commands include `/gptid history`, `memory`, `compact`, `status`, `test`, and `smoke`.

## Modrinth
Search/install explicitly requested 26.3 Fabric mods, shaders and verified world archives. Downloads are SHA-512 checked; required dependencies are resolved; shader installation attempts Iris; map archives must contain a Minecraft `level.dat` save. The icon tool uses Wikimedia Commons and backs up the old icon.

A mod/loader install displays a Y/N prompt. Accepting closes Minecraft; reopen the same instance in SKlauncher.

## Build and testing
Requires JDK 25 and Gradle 9.6.0. Run `gradle --no-daemon clean test build`. The CI workflow also starts a dedicated Fabric server, loads `gpt:gpt`, and verifies that the ChatGPT entity can be instantiated and spawned. See [TESTING.md](TESTING.md).
