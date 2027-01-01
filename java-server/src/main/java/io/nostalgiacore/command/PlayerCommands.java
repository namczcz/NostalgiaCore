package io.nostalgiacore.command;

import io.nostalgiacore.Server;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.Position;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of the command handling parts of src/API/PlayerAPI.php. */
public class PlayerCommands {
    private final Server server;

    public PlayerCommands(Server server) {
        this.server = server;
    }

    /** Port of PlayerAPI::init(). */
    public void init() {
        CommandManager console = server.getConsole();
        registerCmd("list", "");
        registerCmd("kill", "<player>");
        registerCmd("gamemode", "<mode> [player]");
        registerCmd("tp", "[target player] <destination player|w:world> OR /tp [target player] <x> <y> <z>");
        registerCmd("spawnpoint", "[player] [x] [y] [z]");
        registerCmd("spawn", "");
        registerCmd("ping", "");
        registerCmd("loc", "");
        registerCmd("hotbar", "<slotcount>");

        console.alias("lag", "ping");
        console.alias("gm", "gamemode");
        console.alias("who", "list");
        console.alias("suicide", "kill");
        console.alias("tppos", "tp");
        console.alias("xyz", "loc");
        console.alias("coords", "loc");

        console.cmdWhitelist("list");
        console.cmdWhitelist("ping");
        console.cmdWhitelist("spawn");
        console.cmdWhitelist("loc");
        console.cmdWhitelist("hotbar");
    }

    private void registerCmd(String cmd, String help) {
        server.getConsole().register(cmd, help, this::commandHandler);
    }

    /** Port of PlayerAPI::commandHandler(). */
    public String commandHandler(String cmd, List<String> args, Object issuer, Object alias) {
        String output = "";
        switch (cmd) {
            case "spawnpoint": {
                if (!(issuer instanceof Player player)) {
                    return "Please run this command in-game.";
                }
                Player target;
                if (args.size() == 1 || args.size() == 4) {
                    target = getPlayer(args.remove(0));
                } else {
                    target = player;
                }
                if (target == null) {
                    return "That player cannot be found.";
                }
                Position spawn;
                if (args.size() == 3) {
                    spawn = new Position(Double.parseDouble(args.remove(0)), Double.parseDouble(args.remove(0)),
                            Double.parseDouble(args.remove(0)), player.getLevel());
                } else {
                    spawn = new Position(player.getEntity().x, player.getEntity().y, player.getEntity().z,
                            player.getEntity().level);
                }
                target.setSpawn(spawn);
                return "Spawnpoint set correctly!\n";
            }
            case "hotbar": {
                if (!(issuer instanceof Player player)) {
                    return "Please run this command in-game.";
                }
                if (args.size() < 1) {
                    return "Slots in hotbar on server: " + player.getSlotCount();
                }
                String raw = args.get(0);
                if (isNumeric(raw)) {
                    int count = (int) Double.parseDouble(raw);
                    if (count < 5 || count > 9) {
                        return "Slot count must be between 5 and 9.";
                    }
                    player.setSlotCount(count);
                    player.sendInventory();
                    return "Changed slot count to " + count;
                }
                return "Usage: /" + cmd + " <slotcount>";
            }
            case "spawn": {
                if (!(issuer instanceof Player player)) {
                    return "Please run this command in-game.";
                }
                player.teleport(server.getSpawn(), true);
                return "You were teleported to the spawn.";
            }
            case "ping": {
                if (!(issuer instanceof Player player)) {
                    return "Please run this command in-game.";
                }
                return "ping " + round(player.getLag()) + "ms, packet loss " + round(player.getPacketLoss() * 100)
                        + "%, " + round(player.getBandwidth() / 1024) + " KB/s\n";
            }
            case "gamemode": {
                Player player = issuer instanceof Player self ? self : null;
                String setgm = null;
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
                if (args.size() == 1) {
                    setgm = args.get(0);
                } else if (args.size() > 1) {
                    if (getPlayer(args.get(1)) != null) {
                        player = getPlayer(args.get(1));
                        setgm = args.get(0);
                    } else if (getPlayer(args.get(0)) != null) {
                        player = getPlayer(args.get(0));
                        setgm = args.get(1);
                    } else {
                        return "Usage: /" + cmd + " <mode> [player] or /" + cmd + " [player] <mode>\n";
                    }
                }
                if (player == null || setgm == null || !gms.containsKey(setgm.toLowerCase())) {
                    return "Usage: /" + cmd + " <mode> [player] or /" + cmd + " [player] <mode>\n";
                }
                if (player.setGamemode(gms.get(setgm.toLowerCase()))) {
                    return "Gamemode of " + player.getUsername() + " changed to " + player.getGamemodeName() + "\n";
                }
                break;
            }
            case "tp": {
                if (args.size() <= 2 || args.get(0).startsWith("w:")
                        || (args.size() > 1 && args.get(1).startsWith("w:"))) {
                    String name;
                    String target;
                    if ((args.size() < 2 || args.get(0).startsWith("w:")) && !args.isEmpty()
                            && (issuer instanceof Player player)) {
                        name = player.getUsername();
                        target = String.join(" ", args);
                    } else if (args.size() > 1) {
                        name = args.remove(0);
                        target = String.join(" ", args);
                    } else {
                        return "Usage: /" + cmd + " [target player] <destination player>\n";
                    }
                    String resolved = teleport(name, target);
                    if (resolved != null) {
                        return "\"" + name + "\" teleported to \"" + target + "\"\n";
                    }
                    return "Couldn't teleport.\n";
                }
                String name;
                String x;
                String y;
                String z;
                if (args.size() == 3 && (issuer instanceof Player player)) {
                    name = player.getUsername();
                    x = args.get(0);
                    y = args.get(1);
                    z = args.get(2);
                } else if (args.size() >= 4) {
                    name = args.get(0);
                    x = args.get(1);
                    y = args.get(2);
                    z = args.get(3);
                } else {
                    return "Usage: /" + cmd + " [player] <x> <y> <z>\n";
                }
                if (tppos(name, x, y, z)) {
                    return "\"" + name + "\" teleported to (" + x + ", " + y + ", " + z + ")\n";
                }
                return "Couldn't teleport.\n";
            }
            case "kill":
            case "suicide": {
                Player player;
                if (args.isEmpty() && (issuer instanceof Player self)) {
                    player = self;
                } else {
                    player = getPlayer(args.isEmpty() ? "" : args.get(0));
                }
                if (player != null && player.getEntity() != null) {
                    player.getEntity().harm(Double.MAX_VALUE, "console", true);
                    return "Ouch. That looks like it hurt.\n";
                }
                return "Usage: /" + cmd + " [player]\n";
            }
            case "list": {
                output += "There are " + server.getClients().size() + "/" + server.getMaxClients() + " players online:\n";
                if (server.getClients().isEmpty()) {
                    break;
                }
                for (Player client : server.getClients().values()) {
                    output += client.getUsername() + ", ";
                }
                return output.substring(0, output.length() - 2) + "\n";
            }
            case "loc": {
                if (!(issuer instanceof Player player)) {
                    return "Please run this command in-game.";
                }
                double x = roundHalfUp(player.getEntity().x, 1);
                double y = roundHalfUp(player.getEntity().y, 1);
                double z = roundHalfUp(player.getEntity().z, 1);
                String level = player.getEntity().level.getName();
                String[] compass = {"X+", "Z+", "X-", "Z-"};
                int direction = player.getEntity().getDirection();
                String facing = direction >= 0 && direction < compass.length ? compass[direction] : "null";
                int xChunk = (int) x >> 4;
                int zChunk = (int) z >> 4;
                return "Your coordinates: X: " + x + " (" + xChunk + "), Y: " + y + ", Z: " + z + " (" + zChunk
                        + "), world: " + level + ".\nDirection: " + facing;
            }
            default:
                break;
        }
        return output;
    }

    private Player getPlayer(String name) {
        return server.getPlayerManager().get(name);
    }

    /** Port of PlayerAPI::teleport(); returns the resolved name or null on failure. */
    public String teleport(String name, String target) {
        if (target.startsWith("w:")) {
            Level level = server.getLevelManager().get(target.substring(2));
            if (level != null) {
                Player origin = getPlayer(name);
                if (origin != null) {
                    origin.teleport(level.getSafeSpawn(), true);
                    return origin.getUsername();
                }
            }
            return null;
        }
        Player player = getPlayer(target);
        if (player != null && player.getEntity() != null) {
            Player origin = getPlayer(name);
            if (origin != null) {
                Position destination = new Position(player.getEntity().x, player.getEntity().y,
                        player.getEntity().z, player.getEntity().level);
                origin.teleport(destination, true);
                return origin.getUsername();
            }
        }
        return null;
    }

    /** Port of PlayerAPI::tppos(). */
    public boolean tppos(String name, String x, String y, String z) {
        Player player = getPlayer(name);
        if (player == null || player.getEntity() == null) {
            return false;
        }
        double px = x.startsWith("~") ? player.getEntity().x + parseDouble(x.substring(1)) : parseDouble(x);
        double py = y.startsWith("~") ? player.getEntity().y + parseDouble(y.substring(1)) : parseDouble(y);
        double pz = z.startsWith("~") ? player.getEntity().z + parseDouble(z.substring(1)) : parseDouble(z);
        player.teleport(new Position(px, py, pz, player.getEntity().level), true);
        return true;
    }

    private static double parseDouble(String raw) {
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static boolean isNumeric(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return false;
        }
        try {
            Double.parseDouble(raw);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Port of {@code round($value, 2)}. */
    private static String round(double value) {
        return Double.toString(roundHalfUp(value, 2));
    }

    /** Port of PHP's round($value, $precision, PHP_ROUND_HALF_UP). */
    private static double roundHalfUp(double value, int precision) {
        double factor = Math.pow(10, precision);
        return Math.floor(Math.abs(value) * factor + 0.5) / factor * Math.signum(value);
    }
}
