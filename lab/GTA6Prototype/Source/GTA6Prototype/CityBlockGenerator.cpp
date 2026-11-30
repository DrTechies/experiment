#include "CityBlockGenerator.h"
#include "Components/StaticMeshComponent.h"
#include "Engine/StaticMesh.h"
#include "Materials/MaterialInstanceDynamic.h"

ACityBlockGenerator::ACityBlockGenerator()
{
    PrimaryActorTick.bCanEverTick = false;
    SetActorHiddenInGame(false);
}

void ACityBlockGenerator::OnConstruction(const FTransform& Transform)
{
    Super::OnConstruction(Transform);
    for (UStaticMeshComponent* C : Generated) if (C) C->DestroyComponent();
    Generated.Reset();
    UStaticMesh* Cube = LoadObject<UStaticMesh>(nullptr, TEXT("/Engine/BasicShapes/Cube.Cube"));
    if (!Cube) return;
    const float Pitch = BlockSize + RoadWidth;
    const float Half = (Blocks - 1) * Pitch * 0.5f;
    AddBox(Cube, FVector(0,0,-35), FVector((Blocks*Pitch+RoadWidth)/100.0f,(Blocks*Pitch+RoadWidth)/100.0f,0.7f), FLinearColor(0.045f,0.052f,0.06f));
    for (int32 X=0; X<Blocks; ++X)
    for (int32 Y=0; Y<Blocks; ++Y)
    {
        const float CX = X*Pitch-Half;
        const float CY = Y*Pitch-Half;
        const float H = FMath::FRandRange(MinBuildingHeight, FMath::Max(MinBuildingHeight+100.0f,MaxBuildingHeight));
        const float W = BlockSize*FMath::FRandRange(0.42f,0.78f);
        const float D = BlockSize*FMath::FRandRange(0.42f,0.78f);
        const FLinearColor Facade = FLinearColor::LerpUsingHSV(FLinearColor(0.08f,0.12f,0.17f),FLinearColor(0.34f,0.22f,0.17f),FMath::FRand());
        AddBox(Cube,FVector(CX, CY, H*0.5f),FVector(W/100.0f,D/100.0f,H/100.0f),Facade);
        AddBox(Cube,FVector(CX, CY, 14.0f),FVector((W+90)/100.0f,(D+90)/100.0f,0.28f),FLinearColor(0.18f,0.18f,0.17f));
    }
    // Thin pale road markings create a readable street grid.
    for (int32 I=0; I<=Blocks; ++I)
    {
        const float P = I*Pitch-Half-Pitch*0.5f;
        AddBox(Cube,FVector(P,0,1),FVector(0.045f,(Blocks*Pitch+RoadWidth)/100.0f,0.025f),FLinearColor(0.72f,0.67f,0.48f));
        AddBox(Cube,FVector(0,P,1),FVector((Blocks*Pitch+RoadWidth)/100.0f,0.045f,0.025f),FLinearColor(0.72f,0.67f,0.48f));
    }
}

void ACityBlockGenerator::AddBox(UStaticMesh* Mesh,const FVector& Location,const FVector& Scale,const FLinearColor& Tint)
{
    UStaticMeshComponent* C=NewObject<UStaticMeshComponent>(this);
    C->SetStaticMesh(Mesh); C->SetMobility(EComponentMobility::Movable); C->SetupAttachment(GetRootComponent());
    if (!GetRootComponent()) { USceneComponent* Root=NewObject<USceneComponent>(this,TEXT("GeneratedRoot")); SetRootComponent(Root); Root->RegisterComponent(); C->SetupAttachment(Root); }
    C->SetRelativeLocation(Location); C->SetRelativeScale3D(Scale); C->RegisterComponent();
    if (UMaterialInterface* Base=C->GetMaterial(0)) { UMaterialInstanceDynamic* M=UMaterialInstanceDynamic::Create(Base,this); M->SetVectorParameterValue(TEXT("Color"),Tint); M->SetVectorParameterValue(TEXT("BaseColor"),Tint); C->SetMaterial(0,M); }
    Generated.Add(C);
}
