# GPT Dimension — Fabric 26.3

## ChatGPT entity

The mod registers a custom entity at `gptid:chatgpt`.

Spawn it with either:
- `/summon gptid:chatgpt`
- `/gptid spawn`

The entity is a stationary, persistent white block humanoid with black outlines, the provided 32×32 logo on the front of its head, and the visible name `ChatGPT`. Right-clicking it displays a greeting.

The face PNG is in the resource tree and its raw Base64 is embedded in `ChatGptEntityAppearance.java`.

## Build
Requires JDK 25 and Gradle 9.6.0:
`gradle --no-daemon clean build`

The GitHub Actions workflow builds the mod and copies the JAR to `lab/JAVA.jar/GPT-26.3-Fabric.jar`.

## Runtime
- Minecraft 26.3
- Fabric Loader 0.19.5
- Fabric API 0.170.0+26.3
- Ollama at http://127.0.0.1:11434, model qwen2.5:0.5b

See FEATURES.md for the scope of this entity milestone and remaining project work.
