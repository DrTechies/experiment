#pragma once

#include "CoreMinimal.h"
#include "GameFramework/Character.h"
#include "NeonCoastCharacter.generated.h"

class USpringArmComponent;
class UCameraComponent;

UCLASS()
class NEONCOAST_API ANeonCoastCharacter : public ACharacter
{
    GENERATED_BODY()

public:
    ANeonCoastCharacter();

protected:
    virtual void BeginPlay() override;
    virtual void SetupPlayerInputComponent(UInputComponent* PlayerInputComponent) override;

private:
    void MoveForward(float Value);
    void MoveRight(float Value);
    void Turn(float Value);
    void LookUp(float Value);

    UPROPERTY(VisibleAnywhere, Category = "Camera")
    TObjectPtr<USpringArmComponent> CameraBoom;

    UPROPERTY(VisibleAnywhere, Category = "Camera")
    TObjectPtr<UCameraComponent> FollowCamera;
};
