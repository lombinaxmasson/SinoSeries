package games.moegirl.sinocraft.sinocore.utility;

import games.moegirl.sinocraft.sinocore.SinoCorePlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;

public class Resources {

    public static ResourceManager getResourceManager() {
        if (SinoCorePlatform.isClient()) {
            return ClientResources.get();
        }

        MinecraftServer server = SinoCorePlatform.getServer();
        if (server == null) {
            throw new IllegalStateException("No resource manager available before the server has started.");
        }
        return server.getResourceManager();
    }

    private static final class ClientResources {
        private static ResourceManager get() {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null) {
                throw new IllegalStateException("No resource manager available before the client has started.");
            }
            return minecraft.getResourceManager();
        }
    }
}
