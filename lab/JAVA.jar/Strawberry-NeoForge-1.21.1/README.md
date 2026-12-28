# Strawberry NeoForge 1.21.1 — 2.6.0 port

This project adapts the current Strawberry source branch to Minecraft 1.21.1 and NeoForge 21.1.172 / Java 21.

## Source baseline

- Upstream source: https://github.com/DrTechies/experiment/tree/strawberry-full/lab/StrawberryFull
- Upstream commit: 2060826992ef50d79283950b0fd12b50e99257e4
- Target: NeoForge 21.1.172, Minecraft 1.21.1, Java 21

The latest upstream branch targets Minecraft 26.3, Java 25 and Fabric. Its game-facing logic therefore required adaptation; its newer Fabric classes are not copied wholesale into a 1.21.1 NeoForge build.

## Ported in this build

- Roundling entity, GeckoLib model, animation and renderer retained from the existing Strawberry entity source.
- Existing 1.21.1 player hair layer retained.
- Natural-leaf-aware connected-tree detection and falling log entities.
- One-click punch progression: four clicks for logs, two for glass, hardness-scaled progress for other blocks.
- Inventory mass, movement slowdown, per-item weight tooltip; bedrock is automatically dropped.
- Latest slow clock pacing: four real hours of daylight and three real hours of night.

## Compatibility notes

The 26.3-only rendering and mixin hooks for detailed fluid effects, fully animated single-piece tree falls, skin-derived strand hair/finger rendering, procedural HD resource-pack generation and rounded mob model replacement are not enabled in this 1.21.1 port. They need separate NeoForge 1.21.1 implementations. The existing Iris shaderpack remains a separate optional artifact.
