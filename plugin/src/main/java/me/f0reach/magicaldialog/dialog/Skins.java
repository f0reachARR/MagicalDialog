package me.f0reach.magicaldialog.dialog;

import com.destroystokyo.paper.profile.PlayerProfile;
import me.f0reach.magicaldialog.core.canvas.CanvasComposer;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.pack.PackBuilder;
import me.f0reach.magicaldialog.core.text.RenderContext;
import me.f0reach.magicaldialog.core.text.Template;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.profile.PlayerTextures;

/** 立体で描く要素の指定から、クライアントに渡すスキンを決める。 */
final class Skins {
    private Skins() {
    }

    /** 指定が空なら開いた本人、{@code pack:} で始まれば同梱の画像、それ以外はプレイヤー名。 */
    static CanvasComposer.Skin of(
        final Design design, final Design.Element element, final Player viewer, final RenderContext context
    ) {
        final String source = element.text() == null ? "" : element.text();
        // 帽子を含めると四角形が 2 枚になり、同じ立体が二重に描かれる
        final PlayerHeadObjectContents.Builder head = ObjectContents.playerHead().hat(false);
        if (source.startsWith(PackBuilder.SKIN_PREFIX)) {
            final String key = source.substring(PackBuilder.SKIN_PREFIX.length());
            return new CanvasComposer.Skin(head.texture(PackBuilder.skin(design, key)).build(), false);
        }
        final String name = Template.plain(source, context);
        final Player target = name.isBlank() ? viewer : Bukkit.getPlayerExact(name);
        if (target != null) {
            final PlayerProfile profile = target.getPlayerProfile();
            return new CanvasComposer.Skin(head.skin(profile).build(),
                profile.getTextures().getSkinModel() == PlayerTextures.SkinModel.SLIM);
        }
        return PlayerHeadObjectContents.isValidName(name)
            ? new CanvasComposer.Skin(head.name(name).build(), false) : null;
    }
}
