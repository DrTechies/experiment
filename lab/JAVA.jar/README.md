# Strawberry + PlayMe5 (Minecraft 26.3 / Fabric)

This workspace builds three deliverables:

- `Strawberry.jar`: Fabric gameplay preview. It slows the day clock to roughly a seven-hour cycle and turns connected trunk logs into falling-block entities when a tree is cut.
- `Strawberry.zip`: Iris shader-pack prototype. It adds post-process colour grading, restrained screen-space sun rays and vignette.
- `PlayMe5.jar`: Fabric mod with E (power on), G (sofa/TV mode), arrow navigation, Enter and Escape. It creates a small living-room near each player once and scans local `.psp` archives.

## Dependencies

- Minecraft Java 26.3
- Fabric Loader 0.19.5 or newer
- Fabric API 0.170.0+26.3 or newer
- GeckoLib 5.5.6+ (required by Strawberry)

The build uses Java 25, Fabric Loom 1.17 and Gradle 9.6.

## Game package folder

The scanner checks the user-specified Windows path first, then the standard Minecraft path:

- `%APPDATA%\roaming\.minecraft\PlayStation5\Games`
- `%APPDATA%\.minecraft\PlayStation5\Games`

A `.psp` is opened as a ZIP archive. The scanner reads `settings.ini`, locates a nested `.g` ZIP and counts any `.psl2` files inside it.

**Runtime limitation:** this defines package discovery and validation only. PSSL2 is not a defined executable game format in this project yet, so arbitrary games cannot be run or emulated by this preview.

## Scope notes

A shader pack cannot modify Minecraft's collision, mining, block geometry, entity models, player hair, world time or tree physics; those need mod code. This preview implements the slower clock and connected-log fall behavior only. The house builder clears just its small footprint rather than erasing a 100x100 strip of a saved world. Red injury visuals, explicit bleeding, and graphic death effects are intentionally not included.

The shader archive contains a top-level `shaders/` directory, with `shaders.properties` inside it, as required by Iris. The composite pass uses Iris' documented input UVs, output target declaration, and built-in screen/world uniforms.

## Build

Run from this directory:

```bash
gradle :Strawberry:build :Strawberry:shaderZip :PlayMe5:build
```

The GitHub Actions workflow uploads the three built files as one downloadable artifact.
