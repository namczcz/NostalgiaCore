package io.nostalgiacore.command;

import io.nostalgiacore.Server;
import io.nostalgiacore.game.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/API/ChatAPI.php. */
public class ChatManager {
    private final Server server;

    public ChatManager(Server server) {
        this.server = server;
    }

    /** Port of ChatAPI::init(). */
    public void init() {
        CommandManager console = server.getConsole();
        console.register("tell", "<player> <private message ...>", this::commandHandler);
        console.register("me", "<action ...>", this::commandHandler);
        console.register("say", "<message ...>", this::commandHandler);
        console.cmdWhitelist("tell");
        console.cmdWhitelist("me");
        console.alias("msg", "tell");
    }

    /** Port of ChatAPI::commandHandler(). */
    public String commandHandler(String cmd, List<String> params, Object issuer, Object alias) {
        String output = "";
        switch (cmd) {
            case "say": {
                String s = String.join(" ", params);
                if (s.trim().isEmpty()) {
                    output += "Usage: /say <message>\n";
                    break;
                }
                String sender = issuer instanceof Player ? "Server" : ucfirst(String.valueOf(issuer));
                broadcast("[" + sender + "] " + s);
                break;
            }
            case "me": {
                String s = String.join(" ", params);
                if (s.trim().isEmpty()) {
                    output += "Usage: /me <message>\n";
                    break;
                }
                String sender;
                if (!(issuer instanceof Player)) {
                    sender = "rcon".equals(issuer) ? "Rcon" : ucfirst(String.valueOf(issuer));
                } else {
                    sender = ((Player) issuer).getUsername();
                }
                broadcast("* " + sender + " " + String.join(" ", params));
                break;
            }
            case "tell": {
                if (params.isEmpty() || params.size() < 2) {
                    output += "Usage: /" + cmd + " <player> <message>\n";
                    break;
                }
                String sender = issuer instanceof Player ? ((Player) issuer).getUsername() : ucfirst(String.valueOf(issuer));
                String n = params.remove(0);
                Player online = server.getPlayerManager().get(n);
                String target;
                if (online != null) {
                    target = online.getUsername();
                } else {
                    target = n.toLowerCase();
                    if ("server".equals(target) || "console".equals(target) || "rcon".equals(target)) {
                        target = "Console";
                    } else {
                        return "The player is offline.";
                    }
                }
                if (target.toLowerCase().equals(String.valueOf(issuer).toLowerCase())) {
                    return "You can't send message to yourself.";
                }
                String mes = String.join(" ", params);
                output += "You're whispering to " + target + ": " + mes + "\n";
                if (!"Console".equals(target) && !"Rcon".equals(target)) {
                    sendTo(null, sender + " whispers to you: " + mes, target);
                }
                if ("Console".equals(target) || "Console".equals(sender)) {
                    io.nostalgiacore.util.Console.info(sender + " whispers to " + target + ": " + mes);
                }
                break;
            }
            default:
                break;
        }
        return output;
    }

    private static String ucfirst(String value) {
        return value == null || value.isEmpty() ? value : Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    /** Port of ChatAPI::broadcast(). */
    public void broadcast(String message) {
        send(null, message, null, null);
    }

    /** Port of ChatAPI::send(); owner null/false means a server broadcast. */
    public void send(Object owner, String text, List<String> whitelist, List<String> blacklist) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("player", owner == null ? "" : owner);
        message.put("message", text);
        if (owner instanceof Player player) {
            if (whitelist == null) {
                io.nostalgiacore.util.Console.info("<" + player.getUsername() + "> " + text);
            }
        } else if (owner != null) {
            if (whitelist == null) {
                io.nostalgiacore.util.Console.info("<" + owner + "> " + text);
            }
        } else {
            if (whitelist == null) {
                io.nostalgiacore.util.Console.info(text);
            }
        }

        String clean = text.replaceAll("\u001b\\[[0-9;]*m", "");
        for (Player player : new ArrayList<>(server.getClients().values())) {
            if (!containerCheck(player, whitelist, blacklist)) {
                continue;
            }
            player.sendChat(clean);
        }
        server.handle("server.chat", message);
    }

    /** Port of Container::check(). */
    private static boolean containerCheck(Player player, List<String> whitelist, List<String> blacklist) {
        boolean allowed = true;
        if (whitelist != null) {
            allowed = whitelist.contains(player.getUsername()) || whitelist.contains(player.getIusername());
        }
        boolean blocked = blacklist != null
                && (blacklist.contains(player.getUsername()) || blacklist.contains(player.getIusername()));
        return allowed && !blocked;
    }

    /** Port of ChatAPI::sendTo(). */
    public void sendTo(Object owner, String text, String player) {
        List<String> whitelist = new ArrayList<>();
        whitelist.add(player);
        send(owner, text, whitelist, null);
    }
}
