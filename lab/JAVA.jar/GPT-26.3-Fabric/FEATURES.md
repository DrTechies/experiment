# Feature status

Implemented in this source:
- Fabric mod entrypoint and /gptid compact command.
- Persistent JSON chat log with timestamped messages.
- Ollama chat-completions integration using qwen2.5:0.5b.
- Separate system, tool-use, and personality prompt files.
- JSON-line tool-call extraction kept out of player-facing chat.
- Conversation archive on leaving the GPT dimension (dimension key hook is isolated for version-specific wiring).

Not yet represented as completed:
- Full checkerboard portal ignition/teleport lifecycle.
- Registered custom dimension and complete terrain/render assets.
- Custom outlined humanoid entity model/renderer and interaction UI.
- Modrinth browser automation, verified project downloads, shader-loader installation, map import, world-icon search/replacement, and restart workflow.
- End-to-end gameplay test on Minecraft 26.3.

Do not describe this build as a complete playable release until these items are implemented and tested.
