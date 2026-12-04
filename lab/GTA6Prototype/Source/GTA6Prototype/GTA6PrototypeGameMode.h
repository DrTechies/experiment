#pragma once
#include "CoreMinimal.h"
#include "GameFramework/GameModeBase.h"
#include "GTA6PrototypeGameMode.generated.h"

UCLASS()
class GTA6PROTOTYPE_API AGTA6PrototypeGameMode : public AGameModeBase
{
    GENERATED_BODY()

public:
    AGTA6PrototypeGameMode();
    virtual void BeginPlay() override;
};
