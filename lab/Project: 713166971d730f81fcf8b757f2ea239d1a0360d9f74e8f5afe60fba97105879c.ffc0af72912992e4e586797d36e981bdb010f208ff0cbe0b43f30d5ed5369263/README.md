Agent: ChatGPT

# Command AI

A minimal, offline, UEFI-bootable live system whose only application is a local language model.

## What it boots into

- Qwen 2.5 1.5B Instruct, quantized GGUF (Q4_K_M)
- llama.cpp CPU inference
- Direct interactive terminal chat on the first virtual console
- No desktop, no ASCII demos, no app launcher, no network requirement
- No installer; it is intended to run as a live USB system

## Operating-system base

Command AI uses Debian Live as its minimal Linux foundation. It does not use Arch Linux or Archiso. The Debian Live image is built without the Debian installer.

The model is stored at `/opt/command/model.gguf`. The runtime is built from llama.cpp during the image build and installed as `/usr/local/bin/llama-cli`.

## Build

Run the **Build Command AI Live ISO** workflow in GitHub Actions. The artifact is named `Command-AI-ISO`.

The workflow checks the Git LFS object size and rejects an LFS pointer before building. It compiles llama.cpp for x86-64 with AVX2 and OpenBLAS, embeds the GGUF, and builds a hybrid ISO for USB boot.

## Boot

Write the generated hybrid ISO to a USB drive and boot it using the computer's one-time boot menu. The system starts the local model directly; it does not install itself to internal storage.

## Chat

The model starts automatically. Type a message and press Enter. Use `/bye` to leave the chat.
