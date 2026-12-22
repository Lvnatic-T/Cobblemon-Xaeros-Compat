package es.stellarmc.cobblexaeroicons;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;

public final class CobbleXaeroIconsFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        CobbleXaeroIcons.initialize(FabricLoader.getInstance().getConfigDir());
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            IconCommand.register(dispatcher, (source, message) -> source.sendFeedback(message)));
    }
}
