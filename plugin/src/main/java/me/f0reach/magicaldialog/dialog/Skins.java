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

/** 立体で描く要素の指定から、使うスキンを決める。 */
public final class Skins {
    private static final int DEFAULT_SKINS = 18;

    private Skins() {
    }

    /** @return 名前がプレイヤー名として正しくなければ null。オフラインの人の ID とスキンは、まだ入っていない */
    public static PlayerProfile profile(final Design.Element element, final Player viewer, final RenderContext context) {
        if (element.isViewer()) {
            return viewer.getPlayerProfile();
        }
        final String name = Template.plain(element.player(), context);
        if (name.isEmpty() || !PlayerHeadObjectContents.isValidName(name)) {
            return null;
        }
        final Player online = Bukkit.getPlayerExact(name);
        return online != null ? online.getPlayerProfile() : Bukkit.createProfile(name);
    }

    /** @return 名前がプレイヤー名として正しくなければ null */
    static CanvasComposer.Skin of(final Design.Element element, final Player viewer, final RenderContext context) {
        final PlayerProfile profile = profile(element, viewer, context);
        if (profile == null) {
            return null;
        }
        // 画面を開くのを待たせないよう、手元に情報がなければクライアントに調べてもらう。腕の太さは分からない。
        if (profile.getId() == null && !(profile.completeFromCache() && profile.hasTextures())) {
            return new CanvasComposer.Skin(ObjectContents.playerHead(profile.getName()), false);
        }
        return of(profile);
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
