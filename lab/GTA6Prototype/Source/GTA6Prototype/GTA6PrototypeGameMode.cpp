#include "GTA6PrototypeGameMode.h"
#include "GTA6PrototypeCharacter.h"
#include "CityBlockGenerator.h"
#include "Engine/World.h"
#include "Engine/DirectionalLight.h"
#include "Engine/SkyLight.h"
#include "Components/DirectionalLightComponent.h"
#include "Components/SkyLightComponent.h"

AGTA6PrototypeGameMode::AGTA6PrototypeGameMode()
{
    DefaultPawnClass = AGTA6PrototypeCharacter::StaticClass();
}

void AGTA6PrototypeGameMode::BeginPlay()
{
    Super::BeginPlay();

    UWorld* World = GetWorld();
    if (!World || !HasAuthority())
    {
        return;
    }

    // The project intentionally boots into a generated playable city, so it does
    // not depend on a binary .umap asset being present in the source repository.
    FActorSpawnParameters SpawnParameters;
    SpawnParameters.SpawnCollisionHandlingOverride = ESpawnActorCollisionHandlingMethod::AlwaysSpawn;
    World->SpawnActor<ACityBlockGenerator>(ACityBlockGenerator::StaticClass(),
                                           FTransform::Identity, SpawnParameters);

    ADirectionalLight* Sun = World->SpawnActor<ADirectionalLight>(
        ADirectionalLight::StaticClass(), FTransform(FRotator(-42.0f, -35.0f, 0.0f),
        FVector::ZeroVector, FVector::OneVector), SpawnParameters);
    if (Sun && Sun->GetLightComponent())
    {
        Sun->GetLightComponent()->SetIntensity(12.0f);
        Sun->GetLightComponent()->SetLightColor(FLinearColor(1.0f, 0.86f, 0.72f));
    }

    ASkyLight* Sky = World->SpawnActor<ASkyLight>(
        ASkyLight::StaticClass(), FTransform::Identity, SpawnParameters);
    if (Sky && Sky->GetLightComponent())
    {
        Sky->GetLightComponent()->SetIntensity(1.15f);
        Sky->GetLightComponent()->RecaptureSky();
    }
}
