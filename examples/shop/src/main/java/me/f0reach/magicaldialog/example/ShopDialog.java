package me.f0reach.magicaldialog.example;

import static me.f0reach.magicaldialog.api.DesignElement.hotspot;
import static me.f0reach.magicaldialog.api.DesignElement.image;
import static me.f0reach.magicaldialog.api.DesignElement.picture;
import static me.f0reach.magicaldialog.api.DesignElement.text;

import java.util.Map;
import me.f0reach.magicaldialog.api.DialogDesign;

/**
 * The look of the shop, made in code. If you prefer the web designer, draw one card there, put it in a list,
 * and load the saved folder with {@link DialogDesign#fromResources}.
 */
final class ShopDialog {
    static final String ID = "demo-shop";
    static final String ICONS = "demo-gems";
    private static final String GEMS = "gems";

    private ShopDialog() {
    }

    static DialogDesign design() {
        return DialogDesign.builder(ID, 288, 188).title("Gem Shop").scale(2)
            .list(GEMS, 4, 2, 68, 63)
            .add(
                image("panel", 0, 0, 288, 188, Art.plate(288, 188, 0xC6C6C6, true)),
                text("title", 12, 13, 120, 9, "Gem Shop").color("#404040").shadow(false),
                text("balance", 150, 13, 126, 9, "{arg:balance} coins").align("right").color("#404040").shadow(false),

                // Everything in the list is repeated 4 x 2 times
                image("card", 10, 25, 64, 60, Art.plate(64, 60, 0x8B8B8B, false)).inList(GEMS)
                    .open(ConfirmDialog.ID, Map.of("gem", "{item:id}", "name", "{item:name}", "price", "{item:price}",
                        // Come back to the same page
                        "page-gems", "{page:gems}")),
                picture("icon", 34, 28, 16, 16, ICONS, "{item:id}").inList(GEMS),
                text("name", 12, 49, 60, 9, "{item:name}").inList(GEMS).align("center"),
                image("buy", 14, 60, 56, 21, Art.plate(56, 21, 0x6F9E4F, true)).inList(GEMS).event("buy")
                    .whenEquals("{item:affordable}", "true").tooltip("Buy {item:name}"),
                image("glow", 14, 60, 56, 21, Art.glow()).inList(GEMS).onHover("buy"),
                text("price", 16, 67, 52, 9, "{item:price}").inList(GEMS).align("center"),

                image("back", 12, 155, 24, 22, Art.plate(24, 22, 0xAAAAAA, true)).previousPage(GEMS)
                    .whenNotEquals("{page:gems}", "1"),
                text("back-text", 12, 166, 24, 9, "<").align("center").whenNotEquals("{page:gems}", "1"),
                text("page", 44, 166, 200, 9, "{page:gems} / {pages:gems}").align("center").color("#404040")
                    .shadow(false),
                image("next", 252, 155, 24, 22, Art.plate(24, 22, 0xAAAAAA, true)).nextPage(GEMS)
                    .whenNotEquals("{page:gems}", "{pages:gems}"),
                text("next-text", 252, 166, 24, 9, ">").align("center").whenNotEquals("{page:gems}", "{pages:gems}"),
                hotspot("close", 264, 6, 18, 16).close())
            .build();
    }
}
