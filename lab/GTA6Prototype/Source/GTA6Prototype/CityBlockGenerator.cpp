#include "CityBlockGenerator.h"
#include "Components/SceneComponent.h"
#include "Materials/MaterialInstanceDynamic.h"
#include "Engine/StaticMesh.h"

ACityBlockGenerator::ACityBlockGenerator()
{
    PrimaryActorTick.bCanEverTick = false;
    SetRootComponent(CreateDefaultSubobject<USceneComponent>(TEXT("CityRoot")));
}

void ACityBlockGenerator::OnConstruction(const FTransform& Transform)
{
    Super::OnConstruction(Transform);

    for (UStaticMeshComponent* Component : Generated)
    {
        if (IsValid(Component))
        {
            Component->DestroyComponent();
        }
    }
    Generated.Reset();

    UStaticMesh* Cube = LoadObject<UStaticMesh>(nullptr, TEXT("/Engine/BasicShapes/Cube.Cube"));
    UStaticMesh* Cylinder = LoadObject<UStaticMesh>(nullptr, TEXT("/Engine/BasicShapes/Cylinder.Cylinder"));
    UStaticMesh* Sphere = LoadObject<UStaticMesh>(nullptr, TEXT("/Engine/BasicShapes/Sphere.Sphere"));
    if (!Cube || !Cylinder || !Sphere)
    {
        return;
    }

    FRandomStream Random(Seed);
    const float Pitch = BlockSize + RoadWidth;
    const float Half = (Blocks - 1) * Pitch * 0.5f;
    const float Span = Blocks * Pitch + RoadWidth;

    // Continuous asphalt base and raised sidewalks.
    AddBox(Cube, FVector(0, 0, -55), FVector(Span / 100, Span / 100, 0.8f),
           FLinearColor(0.018f, 0.025f, 0.032f));
    for (int32 I = 0; I <= Blocks; ++I)
    {
        const float P = I * Pitch - Half - Pitch * 0.5f;
        AddBox(Cube, FVector(P, 0, -8), FVector((RoadWidth + 90) / 100, Span / 100, 0.16f),
               FLinearColor(0.34f, 0.32f, 0.27f));
        AddBox(Cube, FVector(0, P, -8), FVector(Span / 100, (RoadWidth + 90) / 100, 0.16f),
               FLinearColor(0.34f, 0.32f, 0.27f));
        AddBox(Cube, FVector(P, 0, 1), FVector(RoadWidth / 100, Span / 100, 0.08f),
               FLinearColor(0.045f, 0.052f, 0.06f));
        AddBox(Cube, FVector(0, P, 1), FVector(Span / 100, RoadWidth / 100, 0.08f),
               FLinearColor(0.045f, 0.052f, 0.06f));

        // Broken lane lines.
        for (int32 Segment = 0; Segment < Blocks * 3; ++Segment)
        {
            const float Along = Segment * (Pitch / 3.0f) - Half;
            AddBox(Cube, FVector(P, Along, 5), FVector(0.045f, 1.0f, 0.018f),
                   FLinearColor(0.88f, 0.78f, 0.52f));
            AddBox(Cube, FVector(Along, P, 5), FVector(1.0f, 0.045f, 0.018f),
                   FLinearColor(0.88f, 0.78f, 0.52f));
        }

        // Crosswalk bars at every intersection.
        for (int32 Stripe = -3; Stripe <= 3; ++Stripe)
        {
            const float Offset = Stripe * 28.0f;
            AddBox(Cube, FVector(P + Offset, P - RoadWidth * 0.34f, 6),
                   FVector(0.13f, 0.34f, 0.018f), FLinearColor(0.78f, 0.8f, 0.77f));
            AddBox(Cube, FVector(P - RoadWidth * 0.34f, P + Offset, 6),
                   FVector(0.34f, 0.13f, 0.018f), FLinearColor(0.78f, 0.8f, 0.77f));
        }
    }

    for (int32 X = 0; X < Blocks; ++X)
    {
        for (int32 Y = 0; Y < Blocks; ++Y)
        {
            const float CX = X * Pitch - Half;
            const float CY = Y * Pitch - Half;
            const float Height = Random.FRandRange(
                MinBuildingHeight, FMath::Max(MinBuildingHeight + 100.0f, MaxBuildingHeight));
            const float Width = BlockSize * Random.FRandRange(0.52f, 0.82f);
            const float Depth = BlockSize * Random.FRandRange(0.52f, 0.82f);
            const FLinearColor Facade = FLinearColor::LerpUsingHSV(
                FLinearColor(0.055f, 0.09f, 0.13f),
                FLinearColor(0.38f, 0.27f, 0.19f), Random.FRand());

            // Ground-floor podium, tower, roof cap, and parapet.
            AddBox(Cube, FVector(CX, CY, 95), FVector(Width / 100, Depth / 100, 1.9f),
                   FLinearColor(0.12f, 0.14f, 0.15f));
            AddBox(Cube, FVector(CX, CY, Height * 0.5f + 150),
                   FVector(Width / 100, Depth / 100, Height / 100), Facade);
            AddBox(Cube, FVector(CX, CY, Height + 175),
                   FVector((Width + 35) / 100, (Depth + 35) / 100, 0.28f), Facade * 0.72f);

            // Recessed-looking glass windows on front, rear, and side elevations.
            const int32 Floors = FMath::Clamp(FMath::RoundToInt(Height / 300.0f), 2, 18);
            const int32 Across = FMath::Clamp(FMath::RoundToInt(Width / 145.0f), 3, 10);
            const int32 Along = FMath::Clamp(FMath::RoundToInt(Depth / 145.0f), 3, 10);
            for (int32 Floor = 1; Floor < Floors; ++Floor)
            {
                const float Z = 150.0f + Floor * (Height / Floors);
                for (int32 N = 0; N < Across; ++N)
                {
                    const float WX = CX - Width * 0.40f + N * (Width * 0.80f / FMath::Max(1, Across - 1));
                    const bool bLit = Random.RandRange(0, 100) < 34;
                    const FLinearColor Glass = bLit
                        ? FLinearColor(0.95f, 0.63f, 0.29f)
                        : FLinearColor(0.035f, 0.16f, 0.23f);
                    AddBox(Cube, FVector(WX, CY - Depth * 0.505f, Z),
                           FVector(0.075f, 0.025f, 0.13f), Glass);
                    AddBox(Cube, FVector(WX, CY + Depth * 0.505f, Z),
                           FVector(0.075f, 0.025f, 0.13f), Glass);
                }
                for (int32 N = 0; N < Along; ++N)
                {
                    const float WY = CY - Depth * 0.40f + N * (Depth * 0.80f / FMath::Max(1, Along - 1));
                    const FLinearColor Glass = Random.RandRange(0, 100) < 34
                        ? FLinearColor(0.95f, 0.63f, 0.29f)
                        : FLinearColor(0.035f, 0.16f, 0.23f);
                    AddBox(Cube, FVector(CX - Width * 0.505f, WY, Z),
                           FVector(0.025f, 0.075f, 0.13f), Glass);
                    AddBox(Cube, FVector(CX + Width * 0.505f, WY, Z),
                           FVector(0.025f, 0.075f, 0.13f), Glass);
                }
            }

            // Storefront glazing and colored awnings make the street level less repetitive.
            for (int32 Shop = 0; Shop < 4; ++Shop)
            {
                const float SX = CX - Width * 0.36f + Shop * Width * 0.24f;
                AddBox(Cube, FVector(SX, CY - Depth * 0.515f, 115),
                       FVector(0.19f, 0.025f, 1.45f), FLinearColor(0.025f, 0.12f, 0.16f));
                AddBox(Cube, FVector(SX, CY - Depth * 0.57f, 205),
                       FVector(0.23f, 0.18f, 0.07f),
                       FLinearColor(0.82f, 0.28f + Random.FRand() * 0.25f, 0.12f));
            }

            // Rooftop machinery, vents, and water tanks.
            for (int32 Unit = 0; Unit < 3; ++Unit)
            {
                const float RX = CX - Width * 0.30f + Unit * Width * 0.30f;
                AddBox(Cube, FVector(RX, CY, Height + 225),
                       FVector(0.9f, 0.7f, 0.42f), FLinearColor(0.19f, 0.21f, 0.22f));
                AddBox(Cube, FVector(RX, CY, Height + 255),
                       FVector(0.58f, 0.42f, 0.08f), FLinearColor(0.34f, 0.37f, 0.38f));
            }
            AddMesh(Cylinder, FVector(CX + Width * 0.24f, CY + Depth * 0.22f, Height + 300),
                    FVector(0.48f, 0.48f, 0.75f), FLinearColor(0.26f, 0.3f, 0.31f));

            // Pocket gardens with palm trunks and layered fronds.
            if ((X + Y) % 2 == 0)
            {
                const float PX = CX + Width * 0.55f;
                const float PY = CY + Depth * 0.55f;
                AddBox(Cube, FVector(PX, PY, 25), FVector(0.58f, 0.58f, 0.22f),
                       FLinearColor(0.19f, 0.15f, 0.10f));
                AddMesh(Cylinder, FVector(PX, PY, 245), FVector(0.16f, 0.16f, 2.4f),
                        FLinearColor(0.28f, 0.17f, 0.09f));
                for (int32 Frond = 0; Frond < 7; ++Frond)
                {
                    const float Angle = Frond * (360.0f / 7.0f);
                    const FRotator LeafRotation(0.0f, Angle, -24.0f);
                    AddMesh(Sphere, FVector(PX, PY, 470), FVector(1.05f, 0.22f, 0.10f),
                            FLinearColor(0.08f, 0.29f, 0.13f), LeafRotation);
                }
            }
        }
    }

    // Repeated streetlights, with warm lamp heads.
    for (int32 I = 0; I <= Blocks; ++I)
    {
        for (int32 J = 0; J < Blocks; ++J)
        {
            const float P = I * Pitch - Half - Pitch * 0.5f;
            const float Along = J * Pitch - Half;
            for (int32 Side : {-1, 1})
            {
                const float LX = P + RoadWidth * 0.37f * Side;
                AddMesh(Cylinder, FVector(LX, Along, 260), FVector(0.055f, 0.055f, 2.6f),
                        FLinearColor(0.12f, 0.14f, 0.15f));
                AddBox(Cube, FVector(LX + 70 * Side, Along, 510),
                       FVector(1.0f, 0.07f, 0.07f), FLinearColor(0.12f, 0.14f, 0.15f));
                AddBox(Cube, FVector(LX + 110 * Side, Along, 510),
                       FVector(0.22f, 0.16f, 0.08f), FLinearColor(1.0f, 0.68f, 0.30f));
            }
        }
    }
}

void ACityBlockGenerator::AddMesh(UStaticMesh* Mesh, const FVector& Location,
                                  const FVector& Scale, const FLinearColor& Tint,
                                  const FRotator& Rotation)
{
    if (!Mesh || !GetRootComponent())
    {
        return;
    }

    UStaticMeshComponent* Component = NewObject<UStaticMeshComponent>(this);
    if (!Component)
    {
        return;
    }

    Component->SetStaticMesh(Mesh);
    Component->SetMobility(EComponentMobility::Static);
    Component->SetupAttachment(GetRootComponent());
    Component->SetRelativeLocation(Location);
    Component->SetRelativeRotation(Rotation);
    Component->SetRelativeScale3D(Scale);
    Component->SetCastShadow(true);
    Component->SetGenerateOverlapEvents(false);

    if (UMaterialInterface* BaseMaterial = Component->GetMaterial(0))
    {
        UMaterialInstanceDynamic* Material = UMaterialInstanceDynamic::Create(BaseMaterial, this);
        if (Material)
        {
            Material->SetVectorParameterValue(TEXT("Color"), Tint);
            Material->SetVectorParameterValue(TEXT("BaseColor"), Tint);
            Material->SetVectorParameterValue(TEXT("EmissiveColor"), Tint * 0.12f);
            Material->SetScalarParameterValue(TEXT("Roughness"), 0.48f);
            Component->SetMaterial(0, Material);
        }
    }

    Component->RegisterComponent();
    Generated.Add(Component);
}

void ACityBlockGenerator::AddBox(UStaticMesh* Mesh, const FVector& Location,
                                 const FVector& Scale, const FLinearColor& Tint)
{
    AddMesh(Mesh, Location, Scale, Tint);
}
