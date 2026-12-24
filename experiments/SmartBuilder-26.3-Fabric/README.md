# SmartBuilder for Fabric 26.3

SmartBuilder is a **standalone mod**. It does not depend on GPT Dimension, Ollama API, Remote Map Build API, GeckoLib, or any other companion mod.

## Requirements
- Minecraft 26.3
- Fabric Loader 0.19.5+
- Fabric API 0.170.0+26.3
- Java 25+
- Ollama running at http://127.0.0.1:11434
- The exact Ollama model tag `qwen:4b` installed locally

SmartBuilder is hard-locked to `qwen:4b`. There is no model-changing command or in-game model setting. Install the model with `ollama pull qwen:4b`.

## Commands
- `/smartbuilder build <description>` — generate and place a structure.
- `/smartbuilder status` — show endpoint and fixed model.

Build plans are returned as structured JSON and validated before placement. Placement is bounded to a 65×25×65 region around the player, limited to 2048 blocks, restricted to vanilla block IDs, and skips non-replaceable existing blocks.
