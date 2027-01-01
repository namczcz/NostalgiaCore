package io.nostalgiacore.command;

import java.util.List;

/**
 * Port of the PHP console callback signature used by ConsoleAPI::register():
 * {@code function($cmd, $params, $issuer, $alias)}.
 *
 * <p>The issuer is either a {@link io.nostalgiacore.game.Player} or one of the strings
 * {@code "console"} / {@code "rcon"}; the alias is the command name that was used to
 * reach this handler (or null when none).</p>
 */
@FunctionalInterface
public interface CommandHandler {
    String run(String cmd, List<String> params, Object issuer, Object alias);
}
