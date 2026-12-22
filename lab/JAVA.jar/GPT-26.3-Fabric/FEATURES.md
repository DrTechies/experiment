# GPT Dimension implementation

- Adds data-driven dimension `gpt:gpt` with a flat void-like generator and white sky/fog/water biome attributes.
- Portal frame is a 4×5 black/white concrete checkerboard around a 2×3 opening. Bottom/top rows are black-white-black-white; left side above the bottom is white-black-white-black; right side above the bottom is black-white-black-white.
- Water-bucket activation only succeeds when the player's use ray passes through the empty 2×3 opening of the exact checkerboard frame and hits a block behind it. Water used elsewhere or aimed at the frame does not activate it. Outside creative mode the water bucket is replaced with an empty bucket.
- Portal contact supports two-way travel. The GPT world gets a white arrival platform, black perimeter and checkerboard return portal. Original dimension and coordinates are persisted.
- ChatGPT uses the vanilla wide Steve model and a generated 64×64 white skin with black pixel edges; the provided processed face artwork is mapped onto the front head UV. It visibly names itself ChatGPT, stays in place, and turns toward nearby players. It spawns on the GPT arrival platform and via `/gptid spawn`.
- A dimension-only 26.3 depth-outline post effect uses the player's depth buffer to draw black outlines around visible depth boundaries. It is added on entry to `gpt:gpt` and removed on exit; it does not alter normal-world rendering.
- Plain chat is routed to ChatGPT within 16 blocks; `/gptid ask` remains available. Chat messages, assistant replies, internal tool calls and tool results are persisted and replayed to Ollama.
- Leaving GPT Dimension or disconnecting there archives only that player's short-term transcript to a random 24-character mixed-case `#.json.bak`. Late asynchronous replies are invalidated so they cannot re-create an archived session. Per-player long-term memory remains in `memory.json` across restarts.
- Editable prompts remain in `gptid/prompts`; integration tools append without overwriting custom files.
- Modrinth search/install supports exact 26.3 releases and Fabric-only mods; downloads are size-limited, HTTPS-host-checked and SHA-512 verified. Required dependencies are resolved. Mods go to `mods/`, shader packs to `shaderpacks/`, and world archives only install if extraction is safe and includes `level.dat`.
- Modrinth has no dedicated world-map project type; world search queries modpack releases and only accepts actual world saves inside archives.
- Shader installation attempts to install compatible Fabric Iris when missing. Installing a mod/loader requests confirmation; /gptid Y closes Minecraft, and the user reopens the instance in SKlauncher. /gptid N declines.
- World icon management searches 100 Wikimedia Commons results, chooses the smallest qualifying original PNG/JPEG by byte size, creates a 64×64 icon and backs up an existing icon.
- `/gptid test` checks dimension, portal, local data paths, Ollama and Modrinth. `/gptid smoke` validates dedicated-server world loading and entity construction.
- CI runs JUnit, including exact portal frame pattern tests, JSON validation, JAR-content validation, and a dedicated-server startup/entity smoke test.
