package me.f0reach.magicaldialog.example;

import java.util.List;

/** Something the shop sells. A real shop would read this from its config. */
record Gem(String id, String name, int price, float hue) {
    static final List<Gem> ALL = List.of(
        new Gem("ruby", "Ruby", 30, 0.98f), new Gem("garnet", "Garnet", 20, 0.95f),
        new Gem("amber", "Amber", 25, 0.09f), new Gem("citrine", "Citrine", 15, 0.13f),
        new Gem("topaz", "Topaz", 40, 0.15f), new Gem("peridot", "Peridot", 20, 0.24f),
        new Gem("emerald", "Emerald", 80, 0.38f), new Gem("jade", "Jade", 35, 0.42f),
        new Gem("aquamarine", "Aquamarine", 45, 0.49f), new Gem("zircon", "Zircon", 50, 0.55f),
        new Gem("sapphire", "Sapphire", 70, 0.62f), new Gem("tanzanite", "Tanzanite", 90, 0.69f));
}
