package me.f0reach.magicaldialog.bedrock;

import com.destroystokyo.paper.profile.PlayerProfile;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import me.f0reach.magicaldialog.core.bedrock.BedrockForm;
import me.f0reach.magicaldialog.core.canvas.Conditions;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.figure.SkinImage;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.core.text.RenderContext;
import me.f0reach.magicaldialog.dialog.Skins;
import me.f0reach.magicaldialog.placeholder.PlayerContext;
import me.f0reach.magicaldialog.web.HostedImages;
import org.bukkit.entity.Player;
import org.bukkit.profile.PlayerTextures;

/**
 * 人によって変わるスキンの立体を描き、統合版のクライアントが取りに来られる場所に置く。
 * 全員に共通のパックには入れられないので、フォームのボタンの画像として URL で渡す。
 */
final class FigureImages {
    private static final String SKIN_HOST = "textures.minecraft.net";
    private static final int MAX_SKIN_BYTES = 256 * 1024;
    /** 間に合わなければ、そのスキンなしで画面を開く。 */
    private static final long WAIT_SECONDS = 3;
    /** 出せなかったことを覚えておく時間。開き直すたびに待たせず、問い合わせも繰り返さない。 */
    private static final long RETRY_SECONDS = 60;
    /** 1 枚を描くのに全コアを使うので、同時に描いても速くならない。 */
    private static final int CONCURRENT_DRAWINGS = 2;

    private final HostedImages images;
    private final Logger logger;
    private final Semaphore drawing = new Semaphore(CONCURRENT_DRAWINGS);
    /** 作っている途中の絵と、最近出せなかった絵。大勢が同時に開いても、同じ絵は 1 回だけ作る。 */
    private final Map<String, CompletableFuture<String>> pending = new ConcurrentHashMap<>();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(WAIT_SECONDS)).build();

    /** @param images 置き場。HTTP サーバーを動かさないときは null で、絵は出ない */
    FigureImages(final HostedImages images, final Logger logger) {
        this.images = images;
        this.logger = logger;
    }

    /** プレイヤーのスレッドから呼ぶこと。結果は form の figures の順に並ぶ画像のパスで、出せないものは空。 */
    CompletableFuture<List<String>> paths(final Player viewer, final BedrockForm form, final PlayerContext context) {
        if (images == null) {
            return CompletableFuture.completedFuture(form.figures().stream().map(figure -> "").toList());
        }
        final List<CompletableFuture<String>> paths = form.figures().stream().map(figure -> {
            final RenderContext scope = Conditions.scope(figure.element(), context);
            final PlayerProfile profile = scope == null ? null : Skins.profile(figure.element(), viewer, scope);
            if (profile == null) {
                return CompletableFuture.completedFuture("");
            }
            // 待ちきれなくても作業は続け、次に開いたときに使う
            return path(figure, profile).copy().completeOnTimeout("", WAIT_SECONDS, TimeUnit.SECONDS);
        }).toList();
        return CompletableFuture.allOf(paths.toArray(CompletableFuture[]::new))
            .thenApply(done -> paths.stream().map(CompletableFuture::join).toList());
    }

    private CompletableFuture<String> path(final BedrockForm.Figure figure, final PlayerProfile profile) {
        final URL skin = profile.getTextures().getSkin();
        final String key = figure.size() + " " + (skin == null
            ? profile.getId() + " " + profile.getName() : skin + " " + profile.getTextures().getSkinModel());
        final CompletableFuture<String> created = new CompletableFuture<>();
        final CompletableFuture<String> running = pending.putIfAbsent(key, created);
        if (running != null) {
            return running;
        }
        Thread.startVirtualThread(() -> {
            String path = "";
            try {
                path = draw(figure, profile);
            } finally {
                if (path.isEmpty()) {
                    CompletableFuture.delayedExecutor(RETRY_SECONDS, TimeUnit.SECONDS)
                        .execute(() -> pending.remove(key, created));
                } else {
                    pending.remove(key, created);
                }
                created.complete(path);
            }
        });
        return created;
    }

    private String draw(final BedrockForm.Figure figure, final PlayerProfile profile) {
        try {
            if (!profile.hasTextures()) {
                profile.complete(true, true);
            }
            final PlayerTextures textures = profile.getTextures();
            final URL url = textures.getSkin();
            if (url == null) {
                return "";
            }
            final boolean slim = textures.getSkinModel() == PlayerTextures.SkinModel.SLIM;
            final String name = name(url + " " + slim + " " + figure.size());
            if (images.get(name) == null) {
                final SkinImage skin = new SkinImage(SkinImage.decode("skin", download(url)).image(), slim);
                drawing.acquire();
                try {
                    images.put(name, figure.png(skin));
                } finally {
                    drawing.release();
                }
            }
            return HostedImages.path(name);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (final IOException | InvalidDesignException | RuntimeException e) {
            logger.log(Level.WARNING, Text.SKIN_NOT_LOADED.of(profile.getName()).toString(), e);
        }
        return "";
    }

    /** プロフィールの URL は他のプラグインが書き換えられるので、配布元を決め打ちにする。 */
    private byte[] download(final URL url) throws IOException, InterruptedException {
        if (!SKIN_HOST.equals(url.getHost())) {
            throw new IOException(url.toString());
        }
        final HttpResponse<InputStream> response = http.send(
            HttpRequest.newBuilder(URI.create("https://" + SKIN_HOST + url.getPath()))
                .timeout(Duration.ofSeconds(WAIT_SECONDS)).build(),
            HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) {
                throw new IOException("HTTP " + response.statusCode() + " " + url);
            }
            return body.readNBytes(MAX_SKIN_BYTES);
        }
    }

    private static String name(final String content) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (final NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
