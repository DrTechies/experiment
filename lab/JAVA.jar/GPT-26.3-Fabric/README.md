# GPT Dimension — Fabric 26.3

This is the V1 source/build workspace for GPT Dimension.

## Build
Requires JDK 25 and Gradle 9.6:
`gradle build`

The GitHub Actions workflow builds the mod and publishes the JAR as a workflow artifact. It also copies the build to `lab/JAVA.jar/GPT-26.3-Fabric.jar` on successful builds.

## Runtime
- Minecraft 26.3, Fabric Loader, Fabric API
- Ollama at http://127.0.0.1:11434, model qwen2.5:0.5b
- Persistent chat under .minecraft/gptid/chats/
- Prompt files under .minecraft/gptid/prompts/

## Status
The repository build pipeline and core integration are being established. A successful CI build verifies compilation, not every gameplay feature. See FEATURES.md for the implemented scope and known limitations.
