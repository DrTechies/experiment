# Southside Stories

A Godot 4 third-person open-world prototype. This is an original project in the requested `lab/GTASA` location, not an official Rockstar product or a complete one-to-one remake.

## Current build

- Third-person movement, sprint, jump and mouse camera
- Procedural low-poly city blocks, roads and solid building collisions
- Driveable vehicles with enter/exit, steering, acceleration, braking and collision response
- Basic moving traffic and pedestrian population
- Police pursuit, wanted level and stop/fine loop
- Five multi-checkpoint story missions with cash rewards
- Mission marker, health/money HUD and saved progress

## Controls

- WASD: move / drive
- SHIFT: sprint
- SPACE: jump
- F: enter / exit vehicle
- H: horn
- Mouse: camera
- ESC: release mouse
- F6: debug wanted level
- CTRL+F5: save

## Build

Install Godot 4.3+ and the matching Windows Desktop export template, then run `build_windows.bat`. GitHub Actions also exports a Windows build and uploads it as an artifact; when successful, the workflow commits `SouthsideStories.exe` into this directory.

## Character asset

The uploaded archive is not embedded in this repository commit because the connected GitHub file-writing interface accepts text content only. Until the supplied model is added under `assets/cj.obj`, the project uses an original procedural placeholder character. The game still runs without the model.

This is an early playable prototype, not a finished commercial-scale game. It has not yet been validated through a local Godot run in this environment.
