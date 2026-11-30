#pragma once
#include "CoreMinimal.h"
#include "GameFramework/Character.h"
#include "GTA6PrototypeCharacter.generated.h"

UCLASS()
class GTA6PROTOTYPE_API AGTA6PrototypeCharacter : public ACharacter
{
    GENERATED_BODY()
public:
    AGTA6PrototypeCharacter();
protected:
    virtual void SetupPlayerInputComponent(UInputComponent* PlayerInputComponent) override;
private:
    void MoveForward(float Value);
    void MoveRight(float Value);
    void Turn(float Value);
    void LookUp(float Value);
    void StartJump();
    void StopJump();
};
