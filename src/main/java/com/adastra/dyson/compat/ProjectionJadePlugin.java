package com.adastra.dyson.compat;

import com.adastra.dyson.client.JadeProjectionCompat;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade plugin entry point. Discovered by Jade through the {@link WailaPlugin} annotation scan;
 * never loaded when Jade is not installed. Client-only work is delegated to
 * {@link JadeProjectionCompat} so this class stays safe to instantiate on a dedicated server.
 */
@WailaPlugin
public final class ProjectionJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        JadeProjectionCompat.register(registration);
    }
}
