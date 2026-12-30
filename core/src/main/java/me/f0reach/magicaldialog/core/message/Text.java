package me.f0reach.magicaldialog.core.message;

import java.util.Arrays;
import java.util.Locale;
import java.util.ResourceBundle;

/** 利用者に見せる文の一覧。中身は resources/messages にあり、既定は英語。 */
public enum Text {
    UNSUPPORTED_FORMAT,
    BAD_ID,
    BAD_WIDTH,
    BAD_HEIGHT,
    BAD_SCALE,
    TOO_MANY_ELEMENTS,
    TOO_MANY_LAYERS,
    TOO_MANY_WIDGETS,
    BAD_ELEMENT_ID,
    DUPLICATE_ELEMENT_ID,
    BAD_ELEMENT_TYPE,
    BAD_ELEMENT_SIZE,
    BAD_ELEMENT_POSITION,
    BAD_COLOR,
    BAD_CONDITION,
    BAD_HOVER_TYPE,
    BAD_HOVER_TARGET,
    HOVER_IN_OTHER_LIST,
    BAD_LIST_KEY,
    DUPLICATE_LIST_KEY,
    BAD_LIST_SIZE,
    BAD_LIST_ROWS,
    UNKNOWN_LIST,
    BAD_PICTURE_SET,
    NO_PICTURE,
    PICTURE_OUT_OF_CANVAS,
    BAD_LAYER_KEY,
    DUPLICATE_LAYER_KEY,
    LAYER_OUT_OF_CANVAS,
    BAD_LAYER_ELEMENT,
    BAD_LAYER_HOVER,
    BAD_ANIMATION,
    ANIMATION_NEEDS_HOVER,
    TOO_MANY_FIGURES,
    TOO_MANY_FIGURE_PLACES,
    SKIN_NOT_LOADED,
    BAD_SKIN,
    BAD_SKIN_SIZE,
    BAD_INPUT_KEY,
    DUPLICATE_INPUT_KEY,
    BAD_INPUT_TYPE,
    BAD_INPUT_WIDTH,
    NO_OPTIONS,
    DUPLICATE_OPTIONS,
    BAD_RANGE,
    BAD_STEP,
    INITIAL_TOO_LONG,
    BAD_BUTTON_WIDTH,
    LEGACY_CODE,
    BAD_ACTION_TYPE,
    EMPTY_ACTION,
    BAD_OPEN_TARGET,
    BAD_ARG,
    BAD_URL_SCHEME,
    BAD_URL,
    CONSOLE_DISABLED,
    BAD_MARKUP,
    STANDARD_BUTTON,
    TOO_MANY_GLYPHS,
    BAD_IMAGE_SIZE,
    EMPTY_DESIGN,
    BAD_JSON,
    DIRECTORY_MISMATCH,
    DIALOG_NOT_LOADED,
    URL_MISMATCH,
    MISSING_LAYER_IMAGE,
    EXTRA_LAYER_IMAGE,
    STALE_DESIGN,
    CANNOT_START,
    STARTED,
    STARTED_WITHOUT_WEB,
    BAD_PACK_URL,
    PACK_EXPORTED,
    PACK_NOT_EXPORTED,
    DESIGNER_OFF,
    GEYSER_UNSUPPORTED,
    PACK_PROMPT,
    PACK_FAILED,
    PACK_REQUIRED,
    GEYSER_FORMS_UNSUPPORTED,
    OLD_PACK_NOT_DELETED,
    BEDROCK_PACK_NOT_SENT,
    MISSING_TARGET,
    BEHAVIOR_FAILED,
    DISPLAY_FAILED,
    PLAYER_REQUIRED,
    NO_SUCH_DIALOG,
    OPEN_DESIGNER,
    RELOADED,
    RELOAD_FAILED_LOG,
    RELOAD_FAILED,
    NO_DIALOGS,
    DIALOGS,
    METHOD_NOT_ALLOWED,
    BODY_TOO_LARGE,
    NO_BODY,
    NOT_FOUND,
    BAD_REQUEST,
    INTERNAL_ERROR,
    REQUEST_FAILED,
    LINK_EXPIRED,
    BAD_REQUEST_ID,
    MISSING_FIELDS,
    NOT_PNG,
    CANNOT_SHOW;

    /** サーバーの言語の辞書に落とさず、訳がなければ英語にする。 */
    private static final ResourceBundle.Control ENGLISH_BY_DEFAULT =
        ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    public Message of(final Object... args) {
        return new Message(this, Arrays.asList(args));
    }

    String template(final Locale locale) {
        return ResourceBundle.getBundle("messages.messages", locale, Text.class.getClassLoader(), ENGLISH_BY_DEFAULT)
            .getString(key());
    }

    String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
