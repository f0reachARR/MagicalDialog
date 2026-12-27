package me.f0reach.magicaldialog.api;

import com.google.gson.JsonObject;
import java.util.Map;

/**
 * An element of a dialog built in code. Positions and sizes are in GUI pixels, from the top left corner.
 *
 * <p>Texts and values can contain <code>{player}</code>, <code>{arg:name}</code>, <code>{item:name}</code> and
 * PlaceholderAPI placeholders, and texts can contain MiniMessage tags.
 */
public final class DesignElement {
    final JsonObject json = new JsonObject();
    /** The artwork of an image element, or null. */
    final byte[] png;

    private DesignElement(
        final String type, final String id, final int x, final int y, final int w, final int h, final byte[] png
    ) {
        json.addProperty("id", id);
        json.addProperty("name", id);
        json.addProperty("type", type);
        json.addProperty("x", x);
        json.addProperty("y", y);
        json.addProperty("w", w);
        json.addProperty("h", h);
        this.png = png;
    }

    /** A picture that is always the same. The file is stretched to the size of the element. */
    public static DesignElement image(
        final String id, final int x, final int y, final int w, final int h, final byte[] png
    ) {
        final DesignElement element = new DesignElement("image", id, x, y, w, h, png.clone());
        element.json.addProperty("fit", "stretch");
        element.json.addProperty("pixelated", true);
        return element;
    }

    /**
     * One of the images registered with {@link MagicalDialog#registerImages}, chosen when the dialog opens.
     * It is drawn in front of all images. If there is no image with that name, nothing is drawn.
     *
     * @param picture name of the image, such as <code>{item:icon}</code>
     */
    public static DesignElement picture(
        final String id, final int x, final int y, final int w, final int h, final String set, final String picture
    ) {
        final DesignElement element = new DesignElement("picture", id, x, y, w, h, null);
        element.json.addProperty("set", set);
        element.json.addProperty("picture", picture);
        return element;
    }

    /**
     * Text in the game's font. Lines are 9 pixels high, so y should be 4 plus a multiple of 9.
     * It is drawn in front of all images.
     */
    public static DesignElement text(
        final String id, final int x, final int y, final int w, final int h, final String text
    ) {
        final DesignElement element = new DesignElement("live", id, x, y, w, h, null);
        element.json.addProperty("text", text);
        return element;
    }

    /** An invisible area to click. */
    public static DesignElement hotspot(final String id, final int x, final int y, final int w, final int h) {
        return new DesignElement("hotspot", id, x, y, w, h, null);
    }

    /** The skin of a player as a 3D figure. An empty name stands for the player who opened the dialog. */
    public static DesignElement figure(
        final String id, final int x, final int y, final int w, final int h, final String player, final boolean spin
    ) {
        final DesignElement element = new DesignElement("figure", id, x, y, w, h, null);
        element.json.addProperty("player", player);
        element.json.addProperty("spin", spin);
        return element;
    }

    /** Repeats this element in each cell of a list. Its position is that in the first cell. */
    public DesignElement inList(final String list) {
        return with("list", list);
    }

    /** Shows this image or figure only while the player points at another element. */
    public DesignElement onHover(final String elementId) {
        return with("hoverOf", elementId);
    }

    public DesignElement tooltip(final String text) {
        return with("tooltip", text);
    }

    /** Color of a text, as {@code #rrggbb}. The default is white. */
    public DesignElement color(final String color) {
        return with("color", color);
    }

    /** Alignment of a text: {@code left}, {@code center} or {@code right}. */
    public DesignElement align(final String align) {
        return with("align", align);
    }

    /** Whether a text has a shadow. The default is true. */
    public DesignElement shadow(final boolean shadow) {
        json.addProperty("shadow", shadow);
        return this;
    }

    /** Shows this element only if both values are the same. */
    public DesignElement whenEquals(final String left, final String right) {
        return when("equals", left, right);
    }

    /** Shows this element only if the values differ. */
    public DesignElement whenNotEquals(final String left, final String right) {
        return when("notEquals", left, right);
    }

    /** Shows this element only to players with this permission. */
    public DesignElement whenPermission(final String permission) {
        return when("permission", permission, "");
    }

    /** On click, calls the handler with this name and fires a {@link DialogActionEvent}. */
    public DesignElement event(final String name) {
        return action("event", name, false);
    }

    /** On click, the player runs a command and the dialog closes. */
    public DesignElement command(final String command) {
        return action("command", command, true);
    }

    /** On click, opens another dialog, which also gets the arguments of this one. */
    public DesignElement open(final String dialogId, final Map<String, String> args) {
        action("open", dialogId, false);
        final JsonObject values = new JsonObject();
        args.forEach(values::addProperty);
        json.getAsJsonObject("action").add("args", values);
        return this;
    }

    /** On click, closes the dialog. */
    public DesignElement close() {
        return action("close", "", true);
    }

    /** On click, shows the next page of a list. */
    public DesignElement nextPage(final String list) {
        return action("next", list, false);
    }

    /** On click, shows the previous page of a list. */
    public DesignElement previousPage(final String list) {
        return action("previous", list, false);
    }

    private DesignElement with(final String key, final String value) {
        json.addProperty(key, value);
        return this;
    }

    private DesignElement when(final String type, final String left, final String right) {
        final JsonObject when = new JsonObject();
        when.addProperty("type", type);
        when.addProperty("left", left);
        when.addProperty("right", right);
        json.add("when", when);
        return this;
    }

    private DesignElement action(final String type, final String value, final boolean close) {
        final JsonObject action = new JsonObject();
        action.addProperty("type", type);
        action.addProperty("value", value);
        action.addProperty("close", close);
        json.add("action", action);
        return this;
    }
}
