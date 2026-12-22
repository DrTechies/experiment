# GPT Dimension — implementation status

## Companion entity
- Registered as `gptid:chatgpt`, summonable with `/summon gptid:chatgpt`.
- Convenience spawn command: `/gptid spawn`.
- Vanilla wide/Steve player model and 64x64 white-and-black custom skin.
- Stationary, persistent, no AI, non-damaging and non-pushable.

## AI conversation and persistent memory
- Normal player chat is captured when the ChatGPT entity is within 16 blocks.
- `/gptid ask <message>` provides an explicit alternative.
- Each player's messages are queued in order to prevent overlapping requests from scrambling the transcript.
- `gptid/chats/chat.json` persists user messages, assistant replies, tool requests and tool results with timestamps, player UUID, player name, dimension, source and sequence number.
- Only that player's transcript is replayed to Ollama for subsequent messages; old entries without a player UUID remain available as legacy context.
- Ollama uses the `/api/chat` endpoint and receives recent chronological transcript, the three prompt files, and that player's persistent memory.
- `gptid/chats/memory.json` stores long-term facts separately per player UUID.
- Memory tools: `memory_remember`, `memory_recall`, and `memory_forget`.
- Existing default prompt files are upgraded to the detailed v2 prompts. User-customized prompt files are preserved.
- Tool request JSON and tool results are persisted, replayed to the AI, and hidden from normal player chat.
- Tools: `player_info`, `minecraft_command`, `memory_remember`, `memory_recall`, `memory_forget`.

## Other systems
- Typewriter output uses the action bar and then posts the completed response in chat.
- `/gptid compact` writes `chat.zip.json`, keeps active `chat.json` usable, and backs up the previous transcript.
- Compaction preserves per-player summary context and the 80 newest entries.
- The restart Y/N decision state is present but still requires a connected client/launcher restart controller.
- The full custom GPT dimension, portal, world generation, Modrinth installation automation, shader/map handling and world icon management are not yet implemented.

## Build and testing
- Build target: Minecraft 26.3, Fabric Loader 0.19.5, Fabric API 0.170.0+26.3, Java 25, Loom 1.17.1, Gradle 9.6.0.
- GitHub Actions compiles and packages the mod. In-game runtime behavior still requires testing in Minecraft 26.3 with the configured Ollama model installed.
