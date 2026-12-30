package me.f0reach.magicaldialog.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.logging.Level;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.dialog.DialogService;
import me.f0reach.magicaldialog.integration.LibraryLoader;
import me.f0reach.magicaldialog.pack.PackExporter;
import me.f0reach.magicaldialog.web.PublicAddress;
import me.f0reach.magicaldialog.web.TokenStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class DialogCommand {
    private static final String ADMIN = "magicaldialog.admin";
    private static final String OPEN = "magicaldialog.open";

    private final Plugin plugin;
    private final DialogLibrary library;
    private final LibraryLoader loader;
    private final DialogService service;
    private final PublicAddress address;
    private final TokenStore tokens;
    private final PackExporter exporter;

    /** @param tokens デザイナーを動かさないときは null */
    public DialogCommand(
        final Plugin plugin, final DialogLibrary library, final LibraryLoader loader, final DialogService service,
        final PublicAddress address, final TokenStore tokens, final PackExporter exporter
    ) {
        this.plugin = plugin;
        this.library = library;
        this.loader = loader;
        this.service = service;
        this.address = address;
        this.tokens = tokens;
        this.exporter = exporter;
    }

    public LiteralCommandNode<CommandSourceStack> node() {
        final SuggestionProvider<CommandSourceStack> ids = (context, builder) -> {
            library.snapshot().dialogs().keySet().stream()
                .filter(id -> id.startsWith(builder.getRemainingLowerCase()))
                .forEach(builder::suggest);
            return builder.buildFuture();
        };
        return Commands.literal("magicaldialog")
            .requires(s -> s.getSender().hasPermission(ADMIN) || s.getSender().hasPermission(OPEN))
            .then(Commands.literal("open")
                .then(Commands.argument("id", StringArgumentType.word())
                    .suggests(ids)
                    .executes(this::openSelf)
                    .then(Commands.argument("players", ArgumentTypes.players())
                        .requires(s -> s.getSender().hasPermission(ADMIN))
                        .executes(c -> openOthers(c, Map.of()))
                        .then(Commands.argument("args", StringArgumentType.greedyString())
                            .executes(c -> openOthers(c, args(StringArgumentType.getString(c, "args"))))))))
            .then(Commands.literal("list")
                .requires(s -> s.getSender().hasPermission(ADMIN))
                .executes(this::list))
            .then(Commands.literal("editor")
                .requires(s -> s.getSender().hasPermission(ADMIN))
                .executes(this::editor))
            .then(Commands.literal("reload")
                .requires(s -> s.getSender().hasPermission(ADMIN))
                .executes(this::reload))
            .then(Commands.literal("export")
                .requires(s -> s.getSender().hasPermission(ADMIN))
                .executes(this::export))
            .build();
    }

    private static Locale locale(final CommandSender sender) {
        return sender instanceof Player player ? player.locale() : Locale.getDefault();
    }

    private int openSelf(final CommandContext<CommandSourceStack> context) {
        final CommandSender sender = context.getSource().getSender();
        if (!(context.getSource().getExecutor() instanceof Player player)) {
            sender.sendMessage(Component.text(Text.PLAYER_REQUIRED.of().in(locale(sender)), NamedTextColor.RED));
            return 0;
        }
        return open(sender, StringArgumentType.getString(context, "id"), List.of(player), Map.of());
    }

    private int openOthers(final CommandContext<CommandSourceStack> context, final Map<String, String> args)
        throws CommandSyntaxException {
        final List<Player> players = context.getArgument("players", PlayerSelectorArgumentResolver.class)
            .resolve(context.getSource());
        return open(context.getSource().getSender(), StringArgumentType.getString(context, "id"), players, args);
    }

    private int open(
        final CommandSender sender, final String id, final List<Player> players, final Map<String, String> args
    ) {
        if (!library.snapshot().dialogs().containsKey(id)) {
            sender.sendMessage(Component.text(Text.NO_SUCH_DIALOG.of(id).in(locale(sender)), NamedTextColor.RED));
            return 0;
        }
        for (final Player player : players) {
            player.getScheduler().run(plugin, task -> service.open(player, id, args), null);
        }
        return players.size();
    }

    /** {@code key=value key2=value2}。値に空白は使えない。 */
    private static Map<String, String> args(final String raw) {
        final Map<String, String> out = new HashMap<>();
        for (final String pair : raw.split("\\s+")) {
            final int eq = pair.indexOf('=');
            if (eq > 0) {
                out.put(pair.substring(0, eq), pair.substring(eq + 1));
            }
        }
        return out;
    }

    private int list(final CommandContext<CommandSourceStack> context) {
        final var ids = new TreeSet<>(library.snapshot().dialogs().keySet());
        final CommandSender sender = context.getSource().getSender();
        sender.sendMessage(Component.text(
            (ids.isEmpty() ? Text.NO_DIALOGS.of() : Text.DIALOGS.of(String.join(", ", ids))).in(locale(sender))));
        return ids.size();
    }

    private int editor(final CommandContext<CommandSourceStack> context) {
        final CommandSender sender = context.getSource().getSender();
        if (tokens == null) {
            sender.sendMessage(Component.text(Text.DESIGNER_OFF.of().in(locale(sender)), NamedTextColor.RED));
            return 0;
        }
        // トークンはフラグメントに入れる。サーバーやプロキシのアクセスログに残らない。
        final String url = address.urlFor(sender instanceof Player p ? p : null) + "/#token=" + tokens.issue();
        if (sender instanceof Player) {
            sender.sendMessage(Component.text(Text.OPEN_DESIGNER.of().in(locale(sender)), NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.openUrl(url)));
        } else {
            sender.sendMessage(Component.text(url));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int export(final CommandContext<CommandSourceStack> context) {
        final CommandSender sender = context.getSource().getSender();
        Bukkit.getAsyncScheduler().runNow(plugin, task -> {
            try {
                final PackExporter.Result result = exporter.write();
                sender.sendMessage(Component.text(
                    Text.PACK_EXPORTED.of(exporter.file(), result.hash()).in(locale(sender)), NamedTextColor.GREEN));
            } catch (final IOException e) {
                plugin.getLogger().log(Level.WARNING, Text.PACK_NOT_EXPORTED.of().toString(), e);
                sender.sendMessage(Component.text(Text.PACK_NOT_EXPORTED.of().in(locale(sender)), NamedTextColor.RED));
            }
        });
        return Command.SINGLE_SUCCESS;
    }

    private int reload(final CommandContext<CommandSourceStack> context) {
        final CommandSender sender = context.getSource().getSender();
        Bukkit.getAsyncScheduler().runNow(plugin, task -> {
            try {
                loader.reload();
                sender.sendMessage(Component.text(
                    Text.RELOADED.of(library.snapshot().dialogs().size()).in(locale(sender)), NamedTextColor.GREEN));
            } catch (final IOException e) {
                plugin.getLogger().log(Level.WARNING, Text.RELOAD_FAILED_LOG.of().toString(), e);
                sender.sendMessage(Component.text(Text.RELOAD_FAILED.of().in(locale(sender)), NamedTextColor.RED));
            }
        });
        return Command.SINGLE_SUCCESS;
    }
}
