package sonar.fluxnetworks.client.gui.basic;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ChatAllowedCharacters;
import org.lwjgl.input.Keyboard;

/**
 * Single line text input used by the Flux GUIs (base class of TextboxButton).
 * 1.12.2 shipped an edited copy of the vanilla text field here; this is an independent implementation
 * that provides the members the Flux GUIs use: editing with selection, clipboard shortcuts, password
 * masking ({@link #isTextInvisible}) and a {@link #switchFocused} hook for validation on blur.
 */
@SideOnly(Side.CLIENT)
public abstract class GuiTextField extends Gui {

    private final int id;
    public FontRenderer fontRendererObj;
    public int x;
    public int y;
    public int width;
    public int height;

    /** draw '*' instead of the characters (passwords) */
    public boolean isTextInvisible = false;
    protected boolean isFocused;

    private String text = "";
    private int maxStringLength = 32;
    /** caret position */
    private int cursor;
    /** the other end of the selection; equal to cursor when nothing is selected */
    private int anchor;
    /** index of the first character that is drawn */
    private int scroll;

    private boolean visible = true;
    private boolean enableBackgroundDrawing = true;
    private boolean canLoseFocus = true;
    private boolean enabled = true;
    private int textColor = 0xe0e0e0;
    private int disabledTextColor = 0x707070;

    public GuiTextField(int componentId, FontRenderer font, int x, int y, int width, int height) {
        this.id = componentId;
        this.fontRendererObj = font;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public int getId() {
        return id;
    }

    //// TEXT \\\\

    public String getText() {
        return text;
    }

    public void setText(String newText) {
        if (newText == null) {
            newText = "";
        }
        text = newText.length() > maxStringLength ? newText.substring(0, maxStringLength) : newText;
        setCursorPositionEnd();
    }

    public String getSelectedText() {
        return text.substring(Math.min(cursor, anchor), Math.max(cursor, anchor));
    }

    /**
     * Replaces the selection (or inserts at the caret) with the allowed characters of the given string.
     */
    public void writeText(String textToWrite) {
        String filtered = ChatAllowedCharacters.filerAllowedCharacters(textToWrite);
        int start = Math.min(cursor, anchor);
        int end = Math.max(cursor, anchor);
        int room = maxStringLength - (text.length() - (end - start));
        if (room <= 0 && filtered.length() > 0) {
            return;
        }
        if (filtered.length() > room) {
            filtered = filtered.substring(0, room);
        }
        text = text.substring(0, start) + filtered + text.substring(end);
        setCursorPosition(start + filtered.length());
    }

    /**
     * Deletes the selection, or {@code count} characters from the caret (negative = backwards).
     */
    public void deleteFromCursor(int count) {
        if (text.isEmpty()) {
            return;
        }
        if (cursor != anchor) {
            writeText("");
            return;
        }
        int target = clamp(cursor + count, 0, text.length());
        int start = Math.min(cursor, target);
        int end = Math.max(cursor, target);
        text = text.substring(0, start) + text.substring(end);
        setCursorPosition(start);
    }

    public void deleteWords(int words) {
        if (cursor != anchor) {
            writeText("");
        } else {
            deleteFromCursor(findWordBoundary(words) - cursor);
        }
    }

    /** position after moving {@code words} words from the caret (negative = backwards) */
    private int findWordBoundary(int words) {
        int pos = cursor;
        boolean back = words < 0;
        for (int i = 0; i < Math.abs(words); i++) {
            if (back) {
                while (pos > 0 && text.charAt(pos - 1) == ' ') pos--;
                while (pos > 0 && text.charAt(pos - 1) != ' ') pos--;
            } else {
                while (pos < text.length() && text.charAt(pos) != ' ') pos++;
                while (pos < text.length() && text.charAt(pos) == ' ') pos++;
            }
        }
        return pos;
    }

    //// CARET \\\\

    public int getCursorPosition() {
        return cursor;
    }

    public void setCursorPosition(int pos) {
        cursor = clamp(pos, 0, text.length());
        anchor = cursor;
        keepCursorVisible();
    }

    public void setCursorPositionZero() {
        setCursorPosition(0);
    }

    public void setCursorPositionEnd() {
        setCursorPosition(text.length());
    }

    /** moves the caret and keeps the selection anchor (shift + arrows) */
    private void moveCursorSelecting(int pos) {
        cursor = clamp(pos, 0, text.length());
        keepCursorVisible();
    }

    public int getSelectionEnd() {
        return anchor;
    }

    public void setSelectionPos(int pos) {
        anchor = clamp(pos, 0, text.length());
    }

    private void keepCursorVisible() {
        if (fontRendererObj == null) {
            return;
        }
        int available = getWidth();
        if (scroll > text.length()) {
            scroll = text.length();
        }
        if (cursor < scroll) {
            scroll = cursor;
        }
        while (scroll < cursor && fontRendererObj.getStringWidth(displayed(scroll, cursor)) > available) {
            scroll++;
        }
    }

    //// INPUT \\\\

    public boolean textboxKeyTyped(char typedChar, int keyCode) {
        if (!isFocused) {
            return false;
        }
        boolean shift = GuiScreen.isShiftKeyDown();
        boolean ctrl = GuiScreen.isCtrlKeyDown();
        if (ctrl && keyCode == Keyboard.KEY_A) {
            anchor = 0;
            moveCursorSelecting(text.length());
            return true;
        }
        if (ctrl && keyCode == Keyboard.KEY_C) {
            GuiScreen.setClipboardString(getSelectedText());
            return true;
        }
        if (ctrl && keyCode == Keyboard.KEY_V) {
            if (enabled) {
                writeText(GuiScreen.getClipboardString());
            }
            return true;
        }
        if (ctrl && keyCode == Keyboard.KEY_X) {
            GuiScreen.setClipboardString(getSelectedText());
            if (enabled) {
                writeText("");
            }
            return true;
        }
        switch (keyCode) {
            case Keyboard.KEY_BACK:
                if (enabled) {
                    if (ctrl) deleteWords(-1);
                    else deleteFromCursor(-1);
                }
                return true;
            case Keyboard.KEY_DELETE:
                if (enabled) {
                    if (ctrl) deleteWords(1);
                    else deleteFromCursor(1);
                }
                return true;
            case Keyboard.KEY_HOME:
                if (shift) moveCursorSelecting(0);
                else setCursorPositionZero();
                return true;
            case Keyboard.KEY_END:
                if (shift) moveCursorSelecting(text.length());
                else setCursorPositionEnd();
                return true;
            case Keyboard.KEY_LEFT: {
                int target = ctrl ? findWordBoundary(-1) : cursor - 1;
                if (shift) moveCursorSelecting(target);
                else if (cursor != anchor && !ctrl) setCursorPosition(Math.min(cursor, anchor));
                else setCursorPosition(target);
                return true;
            }
            case Keyboard.KEY_RIGHT: {
                int target = ctrl ? findWordBoundary(1) : cursor + 1;
                if (shift) moveCursorSelecting(target);
                else if (cursor != anchor && !ctrl) setCursorPosition(Math.max(cursor, anchor));
                else setCursorPosition(target);
                return true;
            }
            default:
                if (ChatAllowedCharacters.isAllowedCharacter(typedChar)) {
                    if (enabled) {
                        writeText(Character.toString(typedChar));
                    }
                    return true;
                }
                return false;
        }
    }

    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        boolean inside = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        if (canLoseFocus) {
            setFocused(inside);
        }
        if (isFocused && inside && mouseButton == 0) {
            int offset = mouseX - x;
            if (enableBackgroundDrawing) {
                offset -= 4;
            }
            String shown = displayed(scroll, text.length());
            String fitting = fontRendererObj.trimStringToWidth(shown, offset);
            setCursorPosition(scroll + fitting.length());
            return true;
        }
        return false;
    }

    //// RENDERING \\\\

    /** the characters between start and end as they are drawn (masked for passwords) */
    private String displayed(int start, int end) {
        String part = text.substring(start, end);
        return isTextInvisible ? getInvisibleText(part.length()) : part;
    }

    public String getInvisibleText(int length) {
        StringBuilder builder = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            builder.append('*');
        }
        return builder.toString();
    }

    public void drawTextBox() {
        if (!visible) {
            return;
        }
        if (enableBackgroundDrawing) {
            drawRect(x - 1, y - 1, x + width + 1, y + height + 1, 0xffa0a0a0);
            drawRect(x, y, x + width, y + height, 0xff000000);
        }
        int color = enabled ? textColor : disabledTextColor;
        int textX = enableBackgroundDrawing ? x + 4 : x;
        int textY = enableBackgroundDrawing ? y + (height - 8) / 2 : y;

        keepCursorVisible();
        String shown = fontRendererObj.trimStringToWidth(displayed(scroll, text.length()), getWidth());
        int caretInShown = cursor - scroll;
        int anchorInShown = clamp(anchor - scroll, 0, shown.length());

        // selection highlight behind the text
        if (isFocused && caretInShown >= 0 && caretInShown <= shown.length() && anchorInShown != caretInShown) {
            int from = textX + fontRendererObj.getStringWidth(shown.substring(0, Math.min(caretInShown, anchorInShown)));
            int to = textX + fontRendererObj.getStringWidth(shown.substring(0, Math.max(caretInShown, anchorInShown)));
            drawRect(from, textY - 1, to, textY + 9, 0x803366ff);
        }

        fontRendererObj.drawStringWithShadow(shown, textX, textY, color);

        boolean blink = (Minecraft.getSystemTime() / 300) % 2 == 0;
        if (isFocused && blink && caretInShown >= 0 && caretInShown <= shown.length()) {
            int caretX = textX + fontRendererObj.getStringWidth(shown.substring(0, caretInShown));
            if (cursor < text.length()) {
                drawRect(caretX, textY - 1, caretX + 1, textY + 9, 0xffd0d0d0);
            } else {
                fontRendererObj.drawStringWithShadow("_", caretX, textY, color);
            }
        }
    }

    //// PROPERTIES \\\\

    public void setMaxStringLength(int length) {
        maxStringLength = length;
        if (text.length() > length) {
            text = text.substring(0, length);
            setCursorPositionEnd();
        }
    }

    public int getMaxStringLength() {
        return maxStringLength;
    }

    public boolean getEnableBackgroundDrawing() {
        return enableBackgroundDrawing;
    }

    public void setEnableBackgroundDrawing(boolean enableBackgroundDrawing) {
        this.enableBackgroundDrawing = enableBackgroundDrawing;
    }

    public void setTextColor(int color) {
        textColor = color;
    }

    public void setDisabledTextColour(int color) {
        disabledTextColor = color;
    }

    public void setFocused(boolean focused) {
        if (focused != isFocused) {
            isFocused = focused;
            switchFocused(focused);
        }
    }

    /**
     * Called when the focus changes, after {@link #isFocused} has been updated.
     */
    protected void switchFocused(boolean focused) {

    }

    public boolean isFocused() {
        return isFocused;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** width available for text */
    public int getWidth() {
        return enableBackgroundDrawing ? width - 8 : width;
    }

    public void setCanLoseFocus(boolean canLoseFocus) {
        this.canLoseFocus = canLoseFocus;
    }

    public boolean getVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    private static int clamp(int value, int min, int max) {
        return value < min ? min : (value > max ? max : value);
    }
}
