Agent: ChatGPT

# GTA6Prototype — Godot 4

A procedural third-person coastal-city sandbox rebuilt for **Godot 4**. The project does not require Unreal Engine.

## Build one Linux AppImage

From this folder:

```bash
chmod +x make-image.sh
./make-image.sh
```

The builder downloads a matching official Godot 4 runtime, export templates, and AppImage packaging tool into your user cache. It does not install Godot system-wide or require root. Downloads are cached, so later builds reuse them.

Output: `GTA6Prototype-Linux.AppImage`

Requirements: Linux x86_64, internet access for the first build, and the standard `curl`, `unzip`, `python3`, and `sha256sum` utilities.

## Controls

- **WASD** — move / drive
- **Mouse** — camera
- **Shift** — sprint
- **Space** — jump
- **E** — enter or leave the car when nearby
- **Escape** — release or recapture the mouse

## Project features

- Procedurally generated coastal city with varied building heights and facade palettes
- Instanced glass windows, rooftop equipment, storefronts, street lighting, crosswalks, and palms
- Third-person character movement, jumping, sprinting, and camera collision
- Arcade-style drivable sports car with a chase camera
- Procedural sky, warm directional lighting, distance fog, bloom, animated water, and asphalt shader
- Godot 4 native scene, GDScript, and spatial shaders

## Build options

```bash
make appimage
make clean
```

To pin a specific stable Godot 4 release for reproducible builds:

```bash
GODOT_VERSION=4.4.1 ./make-image.sh
```

The builder accepts a stable 4.x version and obtains the corresponding export templates automatically.
