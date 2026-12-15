package sonar.fluxnetworks.api.network;

import sonar.fluxnetworks.api.translate.FluxTranslate;
import sonar.fluxnetworks.api.translate.Translation;
import net.minecraft.util.EnumChatFormatting;

public enum AccessLevel {
    OWNER(FluxTranslate.OWNER, 0xffaa00, EnumChatFormatting.GOLD),
    ADMIN(FluxTranslate.ADMIN, 0x66cc00, EnumChatFormatting.GREEN),
    USER(FluxTranslate.USER, 0x6699ff, EnumChatFormatting.BLUE),
    NONE(FluxTranslate.BLOCKED, 0xa9a9a9, EnumChatFormatting.GRAY),
    SUPER_ADMIN(FluxTranslate.SUPER_ADMIN, 0x4b0082, EnumChatFormatting.DARK_PURPLE);

    public Translation localization;
    public int color;
    public EnumChatFormatting formatting;

    AccessLevel(Translation localization, int color, EnumChatFormatting formatting) {
        this.localization = localization;
        this.color = color;
        this.formatting = formatting;
    }

    public String getName() {
        return formatting + localization.t();
    }

    public int getColor() {
        return color;
    }

    public boolean canAccess() {
        return this != NONE;
    }

    /**
     * Higher value means more rights. Used when corrupted saves contain the same player more than
     * once (old versions could add a member twice) and the entries have to be merged.
     */
    public int getPriority() {
        switch (this) {
            case OWNER:
                return 5;
            case SUPER_ADMIN:
                return 4;
            case ADMIN:
                return 3;
            case USER:
                return 2;
            default:
                return 1;
        }
    }

    public boolean canEdit() {
        return canAccess() && this != USER;
    }

    public boolean canDelete() {
        return this == OWNER || this == SUPER_ADMIN;
    }

}
