# SmartBuilder for Fabric 26.3

SmartBuilder is a **standalone mod**. It does not depend on GPT Dimension, Ollama API, Remote Map Build API, GeckoLib, or any other companion mod.

## Requirements
- Minecraft 26.3
- Fabric Loader 0.19.5+
- Fabric API 0.170.0+26.3
- Java 25+
- Ollama running at http://127.0.0.1:11434

The default Ollama model is `qwen:4b`. Pull it with `ollama pull qwen:4b` before use.

## Commands
- `/smartbuilder build <description>` — generate and place a structure.
- `/smartbuilder model <name>` — change the Ollama model (example: `/smartbuilder model qwen:4b`).
- `/smartbuilder status` — show endpoint and active model.

Build plans are returned as structured JSON and validated before placement. Placement is bounded to a 65×25×65 region around the player, limited to 2048 blocks, restricted to vanilla block IDs, and skips non-replaceable existing blocks.
