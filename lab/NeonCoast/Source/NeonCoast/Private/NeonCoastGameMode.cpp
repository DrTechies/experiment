#include "NeonCoastGameMode.h"
#include "NeonCoastCharacter.h"

ANeonCoastGameMode::ANeonCoastGameMode()
{
    DefaultPawnClass = ANeonCoastCharacter::StaticClass();
}
