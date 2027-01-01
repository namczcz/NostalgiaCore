package io.nostalgiacore.command;

import io.nostalgiacore.Server;
import io.nostalgiacore.config.ListConfig;
import io.nostalgiacore.game.Player;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/API/BanAPI.php: list based permissions, command whitelist and the ban commands. */
public class BanManager {
    private final Server server;

    private ListConfig whitelist;
    private ListConfig banned;
    private ListConfig ops;
    private ListConfig bannedIPs;

    /** Port of BanAPI::$cmdWhitelist: commands every player may issue. */
    public final Map<String, Boolean> cmdWhitelist = new LinkedHashMap<>();

    public BanManager(Server server) {
        this.server = server;
    }

    /** Port of BanAPI::init(). */
    public void init() {
        whitelist = new ListConfig(server.getDataPath().resolve("white-list.txt"));
        bannedIPs = new ListConfig(server.getDataPath().resolve("banned-ips.txt"));
        banned = new ListConfig(server.getDataPath().resolve("banned.txt"));
        ops = new ListConfig(server.getDataPath().resolve("ops.txt"));

        CommandManager console = server.getConsole();
        console.register("banip", "<add|remove|list|reload> [IP|player]", this::commandHandler);
        console.register("ban", "<add|remove|list|reload> [username]", this::commandHandler);
        console.register("kick", "<player> [reason ...]", this::commandHandler);
        console.register("whitelist", "<on|off|list|add|remove|reload> [username]", this::commandHandler);
        console.register("op", "<player>", this::commandHandler);
        console.register("deop", "<player>", this::commandHandler);
        console.register("sudo", "<player>", this::commandHandler);
        console.alias("ban-ip", "banip add");
        console.alias("banlist", "ban list");
        console.alias("pardon", "ban remove");
        console.alias("pardon-ip", "banip remove");

        server.addHandler("console.command", this::permissionsCheck, 1);
    }

    /** Port of BanAPI::cmdWhitelist(). */
    public void cmdWhitelist(String cmd) {
        server.getConsole().cmdWhitelist(cmd);
    }

    /** Port of BanAPI::permissionsCheck(). */
    public Object permissionsCheck(Object data, String event) {
        if (!"console.command".equals(event)) {
            return null;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> command = (Map<String, Object>) data;
        String cmd = String.valueOf(command.get("cmd"));
        if (cmdWhitelist.containsKey(cmd)) {
            return null;
        }
        Object issuer = command.get("issuer");
        if (issuer instanceof Player player) {
            if (server.handle("console.check", command) == Boolean.TRUE || isOp(player.getIusername())) {
                return null;
            }
        } else if ("console".equals(issuer) || "rcon".equals(issuer)) {
            return null;
        }
        return Boolean.FALSE;
    }

    /** Port of BanAPI::isOp(). */
    public boolean isOp(String username) {
        String name = username == null ? "" : username.toLowerCase();
        if (server.dhandle("op.check", name) == Boolean.TRUE) {
            return true;
        }
        return ops.exists(name);
    }

    public void ban(String username) {
        commandHandler("ban", new java.util.ArrayList<>(List.of("add", username)), "console", "");
    }

    /** Port of BanAPI::commandHandler(). */
    public String commandHandler(String cmd, List<String> params, Object issuer, Object alias) {
        String output = "";
        switch (cmd) {
            case "sudo": {
                String target = params.isEmpty() ? "" : params.remove(0).toLowerCase();
                Player player = server.getPlayerManager().get(target);
                if (params.isEmpty()) {
                    output += "Usage: /sudo <player>\n";
                    break;
                }
                if (player == null) {
                    output += "Player not connected.\n";
                    break;
                }
                server.getConsole().run(String.join(" ", params), player, null);
                output += "Command ran as " + player.getUsername() + ".\n";
                break;
            }
            case "op": {
                if (params.isEmpty()) {
                    output += "Usage: /op <player>\n";
                    break;
                }
                String user = params.get(0).toLowerCase();
                Player player = server.getPlayerManager().get(user);
                if (player == null) {
                    ops.set(user);
                    ops.save();
                    output += user + " is now op\n";
                    break;
                }
                ops.set(player.getIusername());
                ops.save();
                output += player.getIusername() + " is now op\n";
                server.getChat().sendTo(null, "You are now op.", player.getIusername());
                break;
            }
            case "deop": {
                if (params.isEmpty()) {
                    output += "Usage: /deop <player>\n";
                    break;
                }
                String user = params.get(0).toLowerCase();
                Player player = server.getPlayerManager().get(user);
                if (player == null) {
                    ops.remove(user);
                    ops.save();
                    output += user + " is no longer op\n";
                    break;
                }
                ops.remove(player.getIusername());
                ops.save();
                output += player.getIusername() + " is no longer op\n";
                server.getChat().sendTo(null, "You are no longer op.", player.getIusername());
                break;
            }
            case "kick": {
                if (params.isEmpty()) {
                    output += "Usage: /kick <player> [reason ...]\n";
                } else {
                    String name = params.remove(0).toLowerCase();
                    Player player = server.getPlayerManager().get(name);
                    if (player == null) {
                        output += "Player \"" + name + "\" does not exist\n";
                    } else {
                        String reason = String.join(" ", params);
                        reason = reason.isEmpty() ? "No reason" : reason;
                        String kickReason = reason;
                        server.schedule(60, () -> player.close("You have been kicked: " + kickReason), false);
                        player.setBlocked(true);
                        if (issuer instanceof Player kicker) {
                            server.getChat().broadcast(player.getUsername() + " has been kicked by "
                                    + kicker.getUsername() + ": " + reason);
                        } else {
                            server.getChat().broadcast(player.getUsername() + " has been kicked: " + reason);
                        }
                    }
                }
                break;
            }
            case "whitelist": {
                String p = params.isEmpty() ? "" : params.remove(0).toLowerCase();
                switch (p) {
                    case "remove": {
                        String user = params.isEmpty() ? "" : params.get(0).toLowerCase();
                        whitelist.remove(user);
                        whitelist.save();
                        output += "Player \"" + user + "\" removed from white-list\n";
                        break;
                    }
                    case "add": {
                        String user = params.isEmpty() ? "" : params.get(0).toLowerCase();
                        whitelist.set(user);
                        whitelist.save();
                        output += "Player \"" + user + "\" added to white-list\n";
                        break;
                    }
                    case "reload":
                        whitelist = new ListConfig(server.getDataPath().resolve("white-list.txt"));
                        break;
                    case "list":
                        output += "White-list: " + String.join(", ", whitelist.getAll(true)) + "\n";
                        break;
                    case "on":
                    case "true":
                    case "1":
                        output += "White-list turned on\n";
                        server.setProperty("white-list", true);
                        break;
                    case "off":
                    case "false":
                    case "0":
                        output += "White-list turned off\n";
                        server.setProperty("white-list", false);
                        break;
                    default:
                        output += "Usage: /whitelist <on|off|list|add|remove|reload> [username]\n";
                        break;
                }
                break;
            }
            case "banip": {
                String p = params.isEmpty() ? "" : params.remove(0).toLowerCase();
                switch (p) {
                    case "pardon":
                    case "remove": {
                        String ip = params.isEmpty() ? "" : params.get(0).toLowerCase();
                        bannedIPs.remove(ip);
                        bannedIPs.save();
                        output += "IP \"" + ip + "\" removed from ban list\n";
                        break;
                    }
                    case "add":
                    case "ban": {
                        String ip = params.isEmpty() ? "" : params.get(0).toLowerCase();
                        Player player = server.getPlayerManager().get(ip);
                        if (player != null) {
                            ip = player.getIp();
                            player.close("banned");
                        }
                        bannedIPs.set(ip);
                        bannedIPs.save();
                        output += "IP \"" + ip + "\" added to ban list\n";
                        break;
                    }
                    case "reload":
                        bannedIPs = new ListConfig(server.getDataPath().resolve("banned-ips.txt"));
                        break;
                    case "list":
                        output += "IP ban list: " + String.join(", ", bannedIPs.getAll(true)) + "\n";
                        break;
                    default:
                        output += "Usage: /banip <add|remove|list|reload> [IP|player]\n";
                        break;
                }
                break;
            }
            case "ban": {
                String p = params.isEmpty() ? "" : params.remove(0).toLowerCase();
                switch (p) {
                    case "pardon":
                    case "remove": {
                        String user = params.isEmpty() ? "" : params.get(0).toLowerCase();
                        banned.remove(user);
                        banned.save();
                        output += "Player \"" + user + "\" removed from ban list\n";
                        break;
                    }
                    case "add":
                    case "ban": {
                        String user = params.isEmpty() ? "" : params.get(0).toLowerCase();
                        banned.set(user);
                        banned.save();
                        Player player = server.getPlayerManager().get(user);
                        if (player != null) {
                            player.close("You have been banned");
                        }
                        if (issuer instanceof Player banner) {
                            server.getChat().broadcast(user + " has been banned by " + banner.getUsername() + "\n");
                        } else {
                            server.getChat().broadcast(user + " has been banned\n");
                        }
                        kick(user, "Banned");
                        output += "Player \"" + user + "\" added to ban list\n";
                        break;
                    }
                    case "reload":
                        banned = new ListConfig(server.getDataPath().resolve("banned.txt"));
                        break;
                    case "list":
                        output += "Ban list: " + String.join(", ", banned.getAll(true)) + "\n";
                        break;
                    default:
                        output += "Usage: /ban <add|remove|list|reload> [username]\n";
                        break;
                }
                break;
            }
            default:
                break;
        }
        return output;
    }

    /** Port of BanAPI::kick(). */
    public void kick(String username, String reason) {
        commandHandler("kick", new java.util.ArrayList<>(List.of(username, reason)), "console", "");
    }

    public void pardon(String username) {
        commandHandler("ban", new java.util.ArrayList<>(List.of("pardon", username)), "console", "");
    }

    public void banIP(String ip) {
        commandHandler("banip", new java.util.ArrayList<>(List.of("add", ip)), "console", "");
    }

    public void pardonIP(String ip) {
        commandHandler("banip", new java.util.ArrayList<>(List.of("pardon", ip)), "console", "");
    }

    public void reload() {
        commandHandler("ban", new java.util.ArrayList<>(List.of("reload")), "console", "");
        commandHandler("banip", new java.util.ArrayList<>(List.of("reload")), "console", "");
        commandHandler("whitelist", new java.util.ArrayList<>(List.of("reload")), "console", "");
    }

    /** Port of BanAPI::isIPBanned(). */
    public boolean isIPBanned(String ip) {
        if (server.dhandle("api.ban.ip.check", ip) == Boolean.FALSE) {
            return true;
        }
        return bannedIPs.exists(ip, true);
    }

    /** Port of BanAPI::isBanned(). */
    public boolean isBanned(String username) {
        String name = username == null ? "" : username.toLowerCase();
        if (server.dhandle("api.ban.check", name) == Boolean.FALSE) {
            return true;
        }
        return banned.exists(name, true);
    }

    /** Port of BanAPI::inWhitelist(). */
    public boolean inWhitelist(String username) {
        String name = username == null ? "" : username.toLowerCase();
        if (isOp(name)) {
            return true;
        }
        if (server.dhandle("api.ban.whitelist.check", name) == Boolean.FALSE) {
            return true;
        }
        return whitelist.exists(name, true);
    }
}
