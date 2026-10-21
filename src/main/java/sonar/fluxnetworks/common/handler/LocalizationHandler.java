package sonar.fluxnetworks.common.handler;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.util.StatCollector;
import sonar.fluxnetworks.api.translate.ITranslationProvider;
import sonar.fluxnetworks.api.translate.Translation;

import java.util.ArrayList;
import java.util.List;

/**
 * Client only: refreshes the cached translations when the language / resource packs change.
 */
@SideOnly(Side.CLIENT)
public class LocalizationHandler implements IResourceManagerReloadListener {

    public List<ITranslationProvider> providers = new ArrayList<>();

    public void clear() {
        providers.clear();
    }

    public void add(ITranslationProvider handler) {
        providers.add(handler);
        loadHandler(handler);
    }

    public void remove(ITranslationProvider handler) {
        providers.remove(handler);
    }

    public void loadHandler(ITranslationProvider handler) {
        handler.getTranslations(new ArrayList<>()).forEach(LocalizationHandler::translate);
    }

    public static Translation translate(Translation l) {
        l.translated = translate(l.key);
        return l;
    }

    public static String translate(String string) {
        return StatCollector.translateToLocal(string);
    }

    @Override
    public void onResourceManagerReload(IResourceManager resourceManager) {
        providers.forEach(this::loadHandler);
    }
}
