# GPT Dimension implementation

- Adds data-driven dimension `gpt:gpt` with a flat void-like generator and white sky/fog/water biome attributes.
- Lava-bucket activation: a vanilla-minimum 2×3 clear opening inside an obsidian frame becomes a black/white checkerboard portal.
- Portal contact supports two-way travel. The GPT world gets a white arrival platform, black perimeter and return portal. Original dimension and coordinates are persisted.
- ChatGPT remains the vanilla Steve-proportioned white player model with black detail/logo.
- Plain chat is routed to ChatGPT within 16 blocks; `/gptid ask` remains available. Chat messages, assistant replies, internal tool calls and tool results are persisted and replayed to Ollama.
- Leaving GPT Dimension or disconnecting there archives only that player's short-term transcript to a random 24-character mixed-case `#.json.bak`. Per-player long-term memory remains in `memory.json` across restarts.
- Editable prompts remain in `gptid/prompts`; integration tools append without overwriting custom files.
- Modrinth search/install supports exact 26.3 releases and Fabric-only mods; downloads are size-limited, HTTPS-host-checked and SHA-512 verified. Required dependencies are resolved. Mods go to `mods/`, shader packs to `shaderpacks/`, and world archives only install if extraction is safe and includes `level.dat`.
- Modrinth has no dedicated world-map project type; the world search searches modpack releases and only accepts actual world saves inside an archive.
- Shader installation attempts to install compatible Fabric Iris when missing. Installing a mod/loader requests confirmation; /gptid Y closes Minecraft, and the user reopens the instance in SKlauncher. /gptid N declines.
- World icon management searches 100 Wikimedia Commons results, chooses the smallest qualifying original PNG/JPEG by byte size, creates a 64×64 icon and backs up an existing icon.
- `/gptid test` checks the dimension, portal, local data paths, Ollama and Modrinth. CI runs JUnit, JSON validation, Gradle build and packaged-JAR checks.
- Remaining runtime boundary: CI cannot run SKlauncher or the user's local Ollama. A global post-processing outline shader for all blocks/entities still needs a real client rendering implementation and is not claimed complete.
