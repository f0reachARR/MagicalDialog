package me.f0reach.magicaldialog.dialog;

import com.destroystokyo.paper.profile.PlayerProfile;
import java.util.UUID;
import me.f0reach.magicaldialog.core.canvas.CanvasComposer;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.text.RenderContext;
import me.f0reach.magicaldialog.core.text.Template;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.profile.PlayerTextures;

/** 立体で描く要素の指定から、クライアントに渡すスキンを決める。 */
final class Skins {
    private static final int DEFAULT_SKINS = 18;

    private Skins() {
    }

    /** @return 名前がプレイヤー名として正しくなければ null */
    static CanvasComposer.Skin of(final Design.Element element, final Player viewer, final RenderContext context) {
        if (element.isViewer()) {
            return of(viewer.getPlayerProfile());
        }
        final String name = Template.plain(element.player(), context);
        if (name.isEmpty() || !PlayerHeadObjectContents.isValidName(name)) {
            return null;
        }
        final Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return of(online.getPlayerProfile());
        }
        // 画面を開くのを待たせないよう、手元に情報がなければクライアントに調べてもらう。腕の太さは分からない。
        final PlayerProfile known = Bukkit.createProfile(name);
        return known.completeFromCache() && known.hasTextures()
            ? of(known) : new CanvasComposer.Skin(ObjectContents.playerHead(name), false);
    }

    private static CanvasComposer.Skin of(final PlayerProfile profile) {
        // マントだけを設定していて、スキンのない人もいる
        final boolean slim = profile.getTextures().getSkin() != null
            ? profile.getTextures().getSkinModel() == PlayerTextures.SkinModel.SLIM : isDefaultSlim(profile.getId());
        return new CanvasComposer.Skin(ObjectContents.playerHead(profile), slim);
    }

    /** スキンのない人には、クライアントが UUID から標準のスキンを選ぶ。前半の 9 種類は腕が細い。 */
    private static boolean isDefaultSlim(final UUID id) {
        return id != null && Math.floorMod(id.hashCode(), DEFAULT_SKINS) < DEFAULT_SKINS / 2;
    }
}
