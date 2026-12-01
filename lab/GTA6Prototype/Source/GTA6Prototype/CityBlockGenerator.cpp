#include "CityBlockGenerator.h"
#include "Components/StaticMeshComponent.h"
#include "Engine/StaticMesh.h"
#include "Materials/MaterialInstanceDynamic.h"

ACityBlockGenerator::ACityBlockGenerator(){PrimaryActorTick.bCanEverTick=false;}
void ACityBlockGenerator::OnConstruction(const FTransform& Transform)
{
    Super::OnConstruction(Transform);
    for(UStaticMeshComponent* C:Generated) if(C) C->DestroyComponent();
    Generated.Reset();
    UStaticMesh* Cube=LoadObject<UStaticMesh>(nullptr,TEXT("/Engine/BasicShapes/Cube.Cube")); if(!Cube)return;
    FRandomStream R(Seed);
    const float Pitch=BlockSize+RoadWidth,Half=(Blocks-1)*Pitch*0.5f,Span=Blocks*Pitch+RoadWidth;
    AddBox(Cube,FVector(0,0,-35),FVector(Span/100,Span/100,0.7f),FLinearColor(0.025f,0.035f,0.045f));
    for(int32 I=0;I<=Blocks;++I){
        const float P=I*Pitch-Half-Pitch*0.5f;
        AddBox(Cube,FVector(P,0,0),FVector(RoadWidth/100,Span/100,0.08f),FLinearColor(0.06f,0.065f,0.07f));
        AddBox(Cube,FVector(0,P,0),FVector(Span/100,RoadWidth/100,0.08f),FLinearColor(0.06f,0.065f,0.07f));
        AddBox(Cube,FVector(P,0,2),FVector(0.035f,Span/100,0.02f),FLinearColor(0.8f,0.7f,0.48f));
        AddBox(Cube,FVector(0,P,2),FVector(Span/100,0.035f,0.02f),FLinearColor(0.8f,0.7f,0.48f));
    }
    for(int32 X=0;X<Blocks;++X)for(int32 Y=0;Y<Blocks;++Y){
        const float CX=X*Pitch-Half,CY=Y*Pitch-Half,H=R.FRandRange(MinBuildingHeight,FMath::Max(MinBuildingHeight+100,MaxBuildingHeight));
        const float W=BlockSize*R.FRandRange(0.5f,0.8f),D=BlockSize*R.FRandRange(0.5f,0.8f);
        const FLinearColor Facade=FLinearColor::LerpUsingHSV(FLinearColor(0.07f,0.11f,0.16f),FLinearColor(0.34f,0.23f,0.16f),R.FRand());
        AddBox(Cube,FVector(CX,CY,H/2),FVector(W/100,D/100,H/100),Facade);
        AddBox(Cube,FVector(CX,CY,H+18),FVector(W/100,D/100,0.12f),Facade*0.7f);
        AddBox(Cube,FVector(CX+W*0.2f,CY-D*0.15f,H+45),FVector(0.35f,0.3f,0.45f),FLinearColor(0.12f,0.15f,0.18f));
        // Facade windows, with randomized warm illuminated and cool glass panels.
        const int32 Floors=FMath::Clamp(FMath::RoundToInt(H/330),2,14),Count=FMath::Clamp(FMath::RoundToInt(W/160),3,8);
        for(int32 F=1;F<Floors;++F)for(int32 N=0;N<Count;++N){
            const float WX=CX-W*0.42f+N*(W*0.84f/FMath::Max(1,Count-1));
            const FLinearColor Win=R.RandRange(0,100)<38?FLinearColor(0.95f,0.65f,0.28f):FLinearColor(0.06f,0.22f,0.31f);
            AddBox(Cube,FVector(WX,CY-D*0.505f,F*(H/Floors)),FVector(0.055f,0.025f,0.12f),Win);
        }
        // Planter, tree trunk, and stylized canopy for pocket gardens.
        if((X+Y)%2==0){const float PX=CX+W*0.52f,PY=CY+D*0.52f;
            AddBox(Cube,FVector(PX,PY,25),FVector(0.42f,0.42f,0.25f),FLinearColor(0.22f,0.16f,0.1f));
            AddBox(Cube,FVector(PX,PY,115),FVector(0.28f,0.28f,1.45f),FLinearColor(0.12f,0.23f,0.14f));
            AddBox(Cube,FVector(PX,PY,230),FVector(0.85f,0.85f,0.85f),FLinearColor(0.12f,0.31f,0.16f));}
    }
    // Streetlight rows: posts, arms, and warm lamp accents.
    for(int32 I=0;I<=Blocks;++I)for(int32 J=0;J<Blocks;++J){const float P=I*Pitch-Half-Pitch*0.5f,Along=J*Pitch-Half,Side=RoadWidth*0.37f;
        for(int32 S:{-1,1}){const float LX=P+Side*S;
            AddBox(Cube,FVector(LX,Along,260),FVector(0.06f,0.06f,5.2f),FLinearColor(0.14f,0.16f,0.17f));
            AddBox(Cube,FVector(LX+70*S,Along,510),FVector(1.0f,0.07f,0.07f),FLinearColor(0.14f,0.16f,0.17f));
            AddBox(Cube,FVector(LX+110*S,Along,510),FVector(0.22f,0.16f,0.08f),FLinearColor(1.0f,0.72f,0.34f));}}
}
void ACityBlockGenerator::AddBox(UStaticMesh* Mesh,const FVector& Location,const FVector& Scale,const FLinearColor& Tint)
{
    UStaticMeshComponent* C=NewObject<UStaticMeshComponent>(this);C->SetStaticMesh(Mesh);C->SetMobility(EComponentMobility::Movable);C->SetupAttachment(GetRootComponent());
    if(!GetRootComponent()){USceneComponent* Root=NewObject<USceneComponent>(this,TEXT("GeneratedRoot"));SetRootComponent(Root);Root->RegisterComponent();C->SetupAttachment(Root);}
    C->SetRelativeLocation(Location);C->SetRelativeScale3D(Scale);C->RegisterComponent();
    if(UMaterialInterface* Base=C->GetMaterial(0)){UMaterialInstanceDynamic* M=UMaterialInstanceDynamic::Create(Base,this);M->SetVectorParameterValue(TEXT("Color"),Tint);M->SetVectorParameterValue(TEXT("BaseColor"),Tint);C->SetMaterial(0,M);}
    Generated.Add(C);
}
