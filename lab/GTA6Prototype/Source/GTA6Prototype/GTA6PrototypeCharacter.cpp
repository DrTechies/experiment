#include "GTA6PrototypeCharacter.h"
#include "Camera/CameraComponent.h"
#include "GameFramework/SpringArmComponent.h"
#include "GameFramework/CharacterMovementComponent.h"

AGTA6PrototypeCharacter::AGTA6PrototypeCharacter()
{
    PrimaryActorTick.bCanEverTick = false;
    USpringArmComponent* Arm = CreateDefaultSubobject<USpringArmComponent>(TEXT("CameraArm"));
    Arm->SetupAttachment(GetRootComponent());
    Arm->TargetArmLength = 420.0f;
    Arm->bUsePawnControlRotation = true;
    UCameraComponent* Camera = CreateDefaultSubobject<UCameraComponent>(TEXT("FollowCamera"));
    Camera->SetupAttachment(Arm, USpringArmComponent::SocketName);
    Camera->bUsePawnControlRotation = false;
    bUseControllerRotationYaw = false;
    GetCharacterMovement()->bOrientRotationToMovement = true;
    GetCharacterMovement()->RotationRate = FRotator(0.0f, 540.0f, 0.0f);
    GetCharacterMovement()->MaxWalkSpeed = 620.0f;
    GetCharacterMovement()->JumpZVelocity = 650.0f;
    GetCharacterMovement()->AirControl = 0.3f;
}

void AGTA6PrototypeCharacter::SetupPlayerInputComponent(UInputComponent* Input)
{
    Super::SetupPlayerInputComponent(Input);
    Input->BindAxis("MoveForward", this, &AGTA6PrototypeCharacter::MoveForward);
    Input->BindAxis("MoveRight", this, &AGTA6PrototypeCharacter::MoveRight);
    Input->BindAxis("Turn", this, &AGTA6PrototypeCharacter::Turn);
    Input->BindAxis("LookUp", this, &AGTA6PrototypeCharacter::LookUp);
    Input->BindAction("Jump", IE_Pressed, this, &AGTA6PrototypeCharacter::StartJump);
    Input->BindAction("Jump", IE_Released, this, &AGTA6PrototypeCharacter::StopJump);
}
void AGTA6PrototypeCharacter::MoveForward(float V) { if (Controller && V != 0.0f) AddMovementInput(FRotationMatrix(Controller->GetControlRotation()).GetUnitAxis(EAxis::X), V); }
void AGTA6PrototypeCharacter::MoveRight(float V) { if (Controller && V != 0.0f) AddMovementInput(FRotationMatrix(Controller->GetControlRotation()).GetUnitAxis(EAxis::Y), V); }
void AGTA6PrototypeCharacter::Turn(float V) { AddControllerYawInput(V); }
void AGTA6PrototypeCharacter::LookUp(float V) { AddControllerPitchInput(V); }
void AGTA6PrototypeCharacter::StartJump() { bPressedJump = true; }
void AGTA6PrototypeCharacter::StopJump() { bPressedJump = false; }
