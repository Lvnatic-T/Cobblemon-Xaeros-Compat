package es.stellarmc.cobblexaeroicons;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = CobbleXaeroIcons.MOD_ID, dist = Dist.CLIENT)
public final class CobbleXaeroIconsNeoForge {
    public CobbleXaeroIconsNeoForge() {
        CobbleXaeroIcons.initialize(FMLPaths.CONFIGDIR.get());
        NeoForge.EVENT_BUS.addListener(this::registerCommands);
    }

    private void registerCommands(RegisterClientCommandsEvent event) {
        IconCommand.register(event.getDispatcher(), (source, message) -> source.sendSystemMessage(message));
    }
}
