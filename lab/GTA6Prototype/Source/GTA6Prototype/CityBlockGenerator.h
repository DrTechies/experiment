#pragma once
#include "CoreMinimal.h"
#include "GameFramework/Actor.h"
#include "Components/StaticMeshComponent.h"
#include "Engine/StaticMesh.h"
#include "CityBlockGenerator.generated.h"

UCLASS()
class GTA6PROTOTYPE_API ACityBlockGenerator : public AActor
{
    GENERATED_BODY()

public:
    ACityBlockGenerator();
    virtual void OnConstruction(const FTransform& Transform) override;

    UPROPERTY(EditAnywhere, Category="City", meta=(ClampMin="1", ClampMax="12"))
    int32 Blocks = 5;

    UPROPERTY(EditAnywhere, Category="City", meta=(ClampMin="500.0"))
    float BlockSize = 1100.0f;

    UPROPERTY(EditAnywhere, Category="City", meta=(ClampMin="100.0"))
    float RoadWidth = 260.0f;

    UPROPERTY(EditAnywhere, Category="City", meta=(ClampMin="200.0"))
    float MinBuildingHeight = 500.0f;

    UPROPERTY(EditAnywhere, Category="City", meta=(ClampMin="300.0"))
    float MaxBuildingHeight = 2200.0f;

    UPROPERTY(EditAnywhere, Category="City", meta=(ClampMin="0"))
    int32 Seed = 7351;

private:
    void AddMesh(UStaticMesh* Mesh, const FVector& Location, const FVector& Scale,
                 const FLinearColor& Tint, const FRotator& Rotation = FRotator::ZeroRotator);
    void AddBox(UStaticMesh* Mesh, const FVector& Location, const FVector& Scale,
                const FLinearColor& Tint);

    UPROPERTY()
    TArray<TObjectPtr<UStaticMeshComponent>> Generated;
};
