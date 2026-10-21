package sonar.fluxnetworks.dev;

import net.minecraft.launchwrapper.Launch;

/**
 * Switch for the development test tools (/fluxtest, the server self test, the client automation and the
 * dev energy blocks). On only in the development environment, or with -Dflux.dev.tools=true / -Dflux.dev.autotest
 * to rerun the same tests on the reobfuscated release jar. When off, nothing of this package is registered.
 */
public final class DevMode {

    private DevMode() {
    }

    public static boolean isDeobfEnvironment() {
        return Boolean.TRUE.equals(Launch.blackboard.get("fml.deobfuscatedEnvironment"));
    }

    public static boolean isEnabled() {
        return isDeobfEnvironment() || Boolean.getBoolean("flux.dev.tools") || System.getProperty("flux.dev.autotest") != null;
    }
}
