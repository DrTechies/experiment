package potato;

import net.fabricmc.api.ModInitializer;

public class NotchedLogLoader implements ModInitializer {
    @Override
    public void onInitialize() {
        NotchedLog.register();
    }
}
