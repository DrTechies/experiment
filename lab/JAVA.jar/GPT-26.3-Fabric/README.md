# GPT Dimension — Fabric 26.3

Monochrome companion dimension and local Ollama-powered ChatGPT entity.

## Portal
Build a standard 2×3 opening inside an obsidian frame. Right-click an obsidian frame block with a lava bucket to activate the checkerboard portal. It travels to `gpt:gpt`; a return portal there sends you back to your saved dimension and coordinates. `/gptid dimension` toggles travel directly.

## ChatGPT entity and AI
Spawn with `/gptid spawn` or `/summon gptid:chatgpt`. Ordinary chat is intercepted within 16 blocks. `/gptid ask <message>` is an alternative. Local Ollama: `http://127.0.0.1:11434`, configured model `qwen2.5:0.5b`. Transcript: `gptid/chats/chat.json`; long-term memory: `gptid/chats/memory.json`; editable prompts: `gptid/prompts/`. Leaving the GPT Dimension archives the short-term transcript but preserves long-term memory.

## Modrinth tools
Search/install explicitly requested 26.3 Fabric mods, shaders and verified world archives. Mod files are SHA-512 checked; dependencies are resolved; shader installation attempts Iris; world archives must contain `level.dat`. World icon update uses Wikimedia Commons and backs up the previous icon.

A mod/loader install displays a Y/N prompt. Accepting closes Minecraft, then reopen the same instance in SKlauncher.

## Commands and build
Commands: `/gptid status`, `test`, `spawn`, `dimension`, `ask`, `history`, `memory`, `compact`, `Y`, `N`.

Build with JDK 25 and Gradle 9.6.0: `gradle --no-daemon clean test build`.
See [TESTING.md](TESTING.md) for the in-game checklist.
