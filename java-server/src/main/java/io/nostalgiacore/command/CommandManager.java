package io.nostalgiacore.command;

import io.nostalgiacore.Server;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.util.Console;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.util.TextFormat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Port of src/API/ConsoleAPI.php: command registry, aliases, @selectors, permission
 * checks through {@code console.command(.name)} handlers, the built in commands and
 * the console input/output loop.
 */
public class CommandManager {
    /** Port of the {@code #@([@a-z]{1,})#} selector pattern. */
    private static final Pattern SELECTOR = Pattern.compile("@([@a-z]+)");
    /** Port of the control sequence stripper used by ConsoleAPI::handle(). */
    private static final Pattern ANSI = Pattern.compile("\u001b\\[(?:[^\u001b]*~|[@-P])");

    private final Server server;
    private final Map<String, CommandHandler> cmds = new LinkedHashMap<>();
    private final TreeMap<String, String> help = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String, String> alias = new LinkedHashMap<>();
    private ConsoleLoop loop;

    /** Port of ConsoleAPI::$last. */
    public double last;

    public CommandManager(Server server) {
        this.server = server;
        this.last = System.currentTimeMillis() / 1000.0;
    }

    /** Port of ConsoleAPI::init(). */
    public void init() {
        server.schedule(2, this::handle, true);
        if (server.isConsoleThreads()) {
            loop = new ConsoleLoop();
            loop.start();
        }
        register("help", "[page|command name]", this::defaultCommands);
        register("status", "", this::defaultCommands);
        register("difficulty", "<0|1|2|3>", this::defaultCommands);
        register("stop", "", this::defaultCommands);
        register("defaultgamemode", "<mode>", this::defaultCommands);

        alias("tps", "status");

        cmdWhitelist("help");
        cmdWhitelist("status");
        cmdWhitelist("?");
    }

    /** Port of ConsoleAPI::__destruct() (console thread part). */
    public void close() {
        if (loop != null) {
            loop.stopLoop();
        }
    }

    /** Whitelists a CMD so everyone can issue it - even non OPs. */
    public void cmdWhitelist(String cmd) {
        server.getBanManager().cmdWhitelist.put(cmd.trim().toLowerCase(), true);
    }

    /** Port of ConsoleAPI::register(). */
    public boolean register(String cmd, String helpText, CommandHandler callback) {
        if (callback == null) {
            return false;
        }
        String name = cmd.trim().toLowerCase();
        cmds.put(name, callback);
        help.put(name, helpText);
        return true;
    }

    /** Port of ConsoleAPI::alias(). */
    public boolean alias(String aliasName, String cmd) {
        alias.put(aliasName.trim().toLowerCase(), cmd.trim());
        return true;
    }

    public Map<String, CommandHandler> getCommands() {
        return cmds;
    }

    public Map<String, String> getHelp() {
        return help;
    }

    public Map<String, String> getAliases() {
        return alias;
    }

    /** Port of ConsoleAPI::handle(). */
    public void handle() {
        if (loop == null) {
            return;
        }
        String line = loop.take();
        if (line != null) {
            line = ANSI.matcher(line.trim()).replaceAll("");
            String output = run(line, "console", null);
            if (output != null && !output.isEmpty()) {
                for (String m : output.trim().split("\n", -1)) {
                    Console.log("[CMD] " + m);
                }
            }
        }
    }

    public String run(String line) {
        return run(line, "console", null);
    }

    /** Port of ConsoleAPI::run(). */
    public String run(String line, Object issuer, Object aliasName) {
        if (line == null || line.isEmpty()) {
            return null;
        }
        String output = "";
        int end = line.indexOf(' ');
        if (end < 0) {
            end = line.length();
        }
        String cmd = line.substring(0, end).toLowerCase();
        String params = end + 1 <= line.length() ? line.substring(end + 1) : "";
        if (this.alias.containsKey(cmd)) {
            return run(this.alias.get(cmd) + (!params.isEmpty() ? " " + params : ""), issuer, cmd);
        }

        List<Integer> selectorOffsets = new ArrayList<>();
        List<String> selectors = new ArrayList<>();
        Matcher matcher = SELECTOR.matcher(params);
        while (matcher.find()) {
            selectorOffsets.add(matcher.start(1));
            selectors.add(matcher.group(1));
        }
        if (!selectors.isEmpty()) {
            int offsetshift = 0;
            for (int i = 0; i < selectors.size(); i++) {
                String selector = selectors.get(i);
                int offset = selectorOffsets.get(i);
                if (selector.charAt(0) == '@') { // Escape!
                    params = substrReplace(params, selector, offset + offsetshift - 1, selector.length() + 1);
                    --offsetshift;
                    continue;
                }
                switch (selector.toLowerCase()) {
                    case "u", "player", "username": {
                        String p = issuer instanceof Player player ? player.getUsername() : String.valueOf(issuer);
                        params = substrReplace(params, p, offset + offsetshift - 1, selector.length() + 1);
                        offsetshift -= p.length() - selector.length() + 1;
                        break;
                    }
                    case "w", "world": {
                        String p;
                        if (issuer instanceof Player player) {
                            p = player.getLevel().getName();
                        } else {
                            p = server.getLevelManager().getDefault().getName();
                        }
                        params = substrReplace(params, p, offset + offsetshift - 1, selector.length() + 1);
                        offsetshift -= p.length() - selector.length() + 1;
                        break;
                    }
                    case "a", "all": {
                        if (issuer instanceof Player player) {
                            if (server.getBanManager().isOp(player.getIusername())) {
                                output = "";
                                for (Player p : server.getPlayerManager().getAll()) {
                                    output += run(cmd + " " + substrReplace(params, p.getUsername(),
                                            offset + offsetshift - 1, selector.length() + 1), issuer, aliasName);
                                }
                            } else {
                                player.sendChat("You don't have permissions to use this command.\n");
                            }
                        } else {
                            output = "";
                            for (Player p : server.getPlayerManager().getAll()) {
                                output += run(cmd + " " + substrReplace(params, p.getUsername(),
                                        offset + offsetshift - 1, selector.length() + 1), issuer, aliasName);
                            }
                        }
                        return output;
                    }
                    case "r", "random": {
                        List<Player> candidates = new ArrayList<>();
                        for (Player p : server.getPlayerManager().getAll()) {
                            if (p != issuer) {
                                candidates.add(p);
                            }
                        }
                        if (candidates.isEmpty()) {
                            return null;
                        }
                        String p = candidates.get(MtRandom.mtRand(0, candidates.size() - 1)).getUsername();
                        params = substrReplace(params, p, offset + offsetshift - 1, selector.length() + 1);
                        offsetshift -= p.length() - selector.length() + 1;
                        break;
                    }
                    default:
                        break;
                }
            }
        }

        List<String> parameters = params.isEmpty()
                ? new ArrayList<>()
                : new ArrayList<>(Arrays.asList(params.split(" ", -1)));

        Map<String, Object> data = commandData(cmd, parameters, issuer, aliasName);
        Object d1 = server.dhandle("console.command." + cmd, data);
        Object d2 = null;
        boolean d2Set = false;
        boolean denied = Boolean.FALSE.equals(d1);
        if (!denied) {
            d2 = server.dhandle("console.command", data);
            d2Set = true;
            denied = Boolean.FALSE.equals(d2);
        }
        if (denied) {
            if (cmds.containsKey(cmd.toLowerCase())) {
                output = "You don't have permissions to use this command.\n";
            } else {
                output = "Command doesn't exist! Use /help\n";
            }
        } else if (!Boolean.TRUE.equals(d1) && (!d2Set || !Boolean.TRUE.equals(d2))) {
            CommandHandler handler = cmds.get(cmd);
            if (handler != null) {
                String result = handler.run(cmd, parameters, issuer, aliasName);
                output = result == null ? "" : result;
            } else if (server.dhandle("console.command.unknown",
                    commandData(cmd, parameters, issuer, aliasName)) != Boolean.FALSE) {
                output = defaultCommands(cmd, parameters, issuer, aliasName);
            }
        }

        if (output != null && !output.isEmpty() && issuer instanceof Player player) {
            player.sendChat(output.trim());
        }
        return output;
    }

    private static Map<String, Object> commandData(String cmd, List<String> parameters, Object issuer, Object alias) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("cmd", cmd);
        data.put("parameters", parameters);
        data.put("issuer", issuer);
        data.put("alias", alias);
        return data;
    }

    /** Port of PHP's substr_replace() with a replacement at a single offset. */
    private static String substrReplace(String subject, String replacement, int start, int length) {
        int from = Math.max(0, Math.min(start, subject.length()));
        int to = Math.max(from, Math.min(from + length, subject.length()));
        return subject.substring(0, from) + replacement + subject.substring(to);
    }

    /** Port of ConsoleAPI::defaultCommands(). */
    public String defaultCommands(String cmd, List<String> params, Object issuer, Object aliasName) {
        String output = "";
        switch (cmd) {
            case "defaultgamemode": {
                Map<String, Integer> gms = new LinkedHashMap<>();
                gms.put("0", 0);
                gms.put("survival", 0);
                gms.put("s", 0);
                gms.put("1", 1);
                gms.put("creative", 1);
                gms.put("c", 1);
                gms.put("2", 2);
                gms.put("adventure", 2);
                gms.put("a", 2);
                gms.put("3", 3);
                gms.put("view", 3);
                gms.put("viewer", 3);
                gms.put("spectator", 3);
                gms.put("v", 3);
                if (params.isEmpty() || !gms.containsKey(params.get(0).toLowerCase())) {
                    output += "Usage: /" + cmd + " <mode>\n";
                    break;
                }
                server.setProperty("gamemode", gms.get(params.get(0).toLowerCase()));
                output += "Default Gamemode is now " + server.getGamemode() + ".\n";
                break;
            }
            case "status": {
                Map<String, Object> info = server.debugInfo(!(issuer instanceof Player) && "console".equals(issuer));
                return "TPS: " + info.get("tps") + ", Memory usage: " + info.get("memory_usage")
                        + " (Peak " + info.get("memory_peak_usage") + ")";
            }
            case "stop": {
                if (loop != null) {
                    loop.stopLoop();
                }
                output += "Stopping the server\n";
                server.close();
                break;
            }
            case "difficulty": {
                String s = params.isEmpty() ? "" : params.remove(0).trim();
                int value = parseInt(s);
                if (s.isEmpty() || (value > 3 && value < 0)) {
                    output += "Usage: /difficulty <0|1|2|3>\n";
                    break;
                }
                server.setProperty("difficulty", value);
                return "Difficulty changed to " + server.getDifficulty() + "\n";
            }
            case "?":
            case "help": {
                if (!params.isEmpty() && !isNumeric(params.get(0))) {
                    String c = params.get(0).trim().toLowerCase();
                    if (help.containsKey(c) || alias.containsKey(c)) {
                        c = help.containsKey(c) ? c : alias.get(c);
                        Map<String, Object> data = new LinkedHashMap<>();
                        data.put("cmd", c);
                        data.put("parameters", new ArrayList<>());
                        data.put("issuer", issuer);
                        data.put("alias", Boolean.FALSE);
                        if (server.dhandle("console.command." + c, data) == Boolean.FALSE
                                || server.dhandle("console.command", data) == Boolean.FALSE) {
                            break;
                        }
                        output += "Usage: /" + c + " " + help.get(c) + "\n";
                        break;
                    }
                }
                Map<String, String> visible = new LinkedHashMap<>();
                for (Map.Entry<String, String> entry : help.entrySet()) {
                    String c = entry.getKey();
                    if (server.getBanManager().cmdWhitelist.containsKey(c)
                            || !(issuer instanceof Player)
                            || server.getBanManager().isOp(((Player) issuer).getIusername())) {
                        visible.put(c, entry.getValue());
                    }
                }

                int max = (int) Math.ceil(visible.size() / 5.0);
                int page = params.isEmpty() ? 1 : Math.min(max, Math.max(1, parseInt(params.get(0))));
                output += TextFormat.RED + "-" + TextFormat.RESET + " Showing help page " + page + " of " + max
                        + " (/help <page>) " + TextFormat.RED + "-" + TextFormat.RESET + "\n";
                int current = 1;
                for (Map.Entry<String, String> entry : visible.entrySet()) {
                    int curpage = (int) Math.ceil(current / 5.0);
                    if (curpage == page) {
                        output += "/" + entry.getKey() + " " + entry.getValue() + "\n";
                    } else if (curpage > page) {
                        break;
                    }
                    ++current;
                }
                break;
            }
            default:
                output += "Command doesn't exist! Use /help\n";
                break;
        }
        return output;
    }

    private static int parseInt(String raw) {
        try {
            return (int) Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static boolean isNumeric(String raw) {
        try {
            Double.parseDouble(raw.trim());
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
