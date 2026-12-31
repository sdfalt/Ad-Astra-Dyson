package itprojection;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

public final class Reference {
    public static final String MODID = ITProjection.MODID;
    public static final Logger LOGGER = LogUtils.getLogger();

    private Reference() {
    }

    public static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
