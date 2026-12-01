# Linux build and one-file AppImage packaging for Unreal Engine 5.6.
PROJECT := GTA6Prototype
PROJECT_FILE := $(CURDIR)/$(PROJECT).uproject
UE_ROOT ?= $(HOME)/UnrealEngine
UE_BUILD := $(UE_ROOT)/Engine/Build/BatchFiles/Linux/Build.sh
UE_UAT := $(UE_ROOT)/Engine/Build/BatchFiles/RunUAT.sh
UE_EDITOR := $(UE_ROOT)/Engine/Binaries/Linux/UnrealEditor
OUT := $(CURDIR)/Build/Linux
APPIMAGE := $(CURDIR)/$(PROJECT)-Linux.AppImage

.PHONY: help check build package appimage run editor clean
help:
	@echo "build | package | appimage | run | editor | clean"
	@echo "UE_ROOT=$(UE_ROOT)"

check:
	@test -f "$(PROJECT_FILE)" || { echo "Project file missing"; exit 1; }
	@test -x "$(UE_BUILD)" || { echo "UE_ROOT is not a valid UE install: $(UE_ROOT)"; exit 1; }
	@test -x "$(UE_UAT)" || { echo "RunUAT missing under UE_ROOT"; exit 1; }

build: check
	"$(UE_BUILD)" $(PROJECT) Linux Development "$(PROJECT_FILE)" -WaitMutex

package: check
	"$(UE_UAT)" BuildCookRun -project="$(PROJECT_FILE)" -platform=Linux -clientconfig=Shipping -build -cook -stage -pak -archive -archivedirectory="$(OUT)"

appimage: package
	./Scripts/make-appimage.sh "$(OUT)" "$(APPIMAGE)"

run:
	@GAME="$$(find "$(OUT)" -type f -path '*/Binaries/Linux/$(PROJECT)' -perm -111 -print -quit)"; \
	if [ -z "$$GAME" ]; then echo "Packaged executable not found; run make package first"; exit 1; fi; \
	"$$GAME"

editor: check
	"$(UE_EDITOR)" "$(PROJECT_FILE)"

clean:
	rm -rf Build
