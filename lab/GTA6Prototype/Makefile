PROJECT := GTA6Prototype
APPIMAGE := $(PROJECT)-Linux.AppImage

.PHONY: help appimage run clean
help:
	@echo "make appimage  Build the self-contained Linux AppImage (downloads cached Godot 4 + templates)"
	@echo "make run       Run the Godot project with an available Godot 4 binary"
	@echo "make clean     Remove generated build output"

appimage:
	bash ./make-image.sh

run:
	@command -v godot >/dev/null 2>&1 || command -v godot4 >/dev/null 2>&1 || { echo "Run ./make-image.sh to fetch a private cached Godot build."; exit 1; }
	@if command -v godot4 >/dev/null 2>&1; then godot4 --path .; else godot --path .; fi

clean:
	rm -rf Build .godot
