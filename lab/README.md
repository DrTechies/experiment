# Lab

This folder is the isolated workspace for experiments in this repository.

## Neon Coast — Unreal Engine 5 starter

Project: [NeonCoast](./NeonCoast/NeonCoast.uproject)

An original third-person open-world coastal-city foundation. It is not a copy of GTA VI and contains no Rockstar code, characters, maps, or assets.

### Included
- UE 5.6 C++ project skeleton
- Third-person character with spring-arm camera
- Walking, jumping, mouse look, and gamepad axis mappings
- Starter rendering and game-mode configuration

### Open it
1. Install Unreal Engine 5.6 through the Epic Games Launcher.
2. Download or clone this repository.
3. Open `lab/NeonCoast/NeonCoast.uproject`.
4. Allow Unreal to generate project files and compile the C++ module.
5. Create a level, add lighting and a Player Start, then set it as the editor startup map.

### Current scope
This is a compilable foundation, not a finished open-world game. It does not yet include a city map, vehicle system, traffic, missions, weather controller, or packaged game binary. Those need to be built and tested in the Unreal Editor with the engine installed.

The GitHub Actions workflow creates a source ZIP artifact; it does not compile Unreal Engine or package a runnable game.
