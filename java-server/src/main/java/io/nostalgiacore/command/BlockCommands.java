package io.nostalgiacore.command;

import io.nostalgiacore.Server;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.material.Block;
import io.nostalgiacore.material.BlockRegistry;
import io.nostalgiacore.material.Item;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.world.Level;

import java.util.List;

/** Port of the setblock/give/id commands of src/API/BlockAPI.php. */
public class BlockCommands {
    private final Server server;

    public BlockCommands(Server server) {
        this.server = server;
    }

    /** Port of the console registrations in BlockAPI::init(). */
    public void init() {
        CommandManager console = server.getConsole();
        console.register("setblock", "<x> <y> <z> <block[:damage]>", this::commandHandler);
        console.register("give", "<player> <item[:damage]> [amount]", this::commandHandler);
        console.register("id", "Check id of item", this::commandHandler);
        console.cmdWhitelist("id");
    }

    /** Port of BlockAPI::commandHandler(). */
    public String commandHandler(String cmd, List<String> args, Object issuer, Object alias) {
        String output = "";
        switch (cmd) {
            case "id": {
                if (!(issuer instanceof Player player)) {
                    output += "Run this command in-game!";
                    break;
                }
                Item held = player.getHeldItem();
                Item item = BlockRegistry.getItem(held.getId(), held.getMetadata(), 1);
                output = "Item " + item.getName() + " (" + item.getId() + ":" + item.getMetadata() + ")";
                break;
            }
            case "setblock": {
                Level level;
                Block block;
                if (!(issuer instanceof Player player)) {
                    if (args.size() < 5) {
                        output += "Usage: /setblock <x> <y> <z> <level> <block[:damage]>";
                        break;
                    }
                    if (!isNumeric(args.get(0)) || !isNumeric(args.get(1)) || !isNumeric(args.get(2))) {
                        output += "You need to use a numeric coords!";
                        break;
                    }
                    level = server.getLevelManager().get(args.get(3));
                    if (level == null) {
                        output += "Unknown level";
                        break;
                    }
                    block = fromString(args.get(4)).getBlock();
                } else {
                    if (args.size() < 4) {
                        output += "Usage: /setblock <x> <y> <z> <block[:damage]>";
                        break;
                    }
                    level = player.getLevel();
                    block = fromString(args.get(3)).getBlock();
                }

                double[] coords = new double[3];
                boolean[] has = new boolean[3];
                for (int i = 0; i < 3; i++) {
                    String raw = i < args.size() ? args.get(i) : "";
                    if ("~".equals(raw)) {
                        double coordinate = 0;
                        if (issuer instanceof Player player) {
                            coordinate = i == 0 ? player.getX() : (i == 1 ? player.getY() : player.getZ());
                        }
                        coords[i] = Math.round(coordinate);
                        has[i] = true;
                    } else if (isNumeric(raw)) {
                        double value = Double.parseDouble(raw);
                        if (value >= 0 && value <= (i == 1 ? 127 : 255)) {
                            coords[i] = value;
                            has[i] = true;
                        }
                    }
                }
                if (!has[2]) {
                    output += "Usage: /setblock <x> <y> <z> <block[:damage]>";
                    break;
                }
                if (block == null) {
                    output += "Usage: /setblock <x> <y> <z> <block[:damage]>";
                    break;
                }
                level.setBlock((int) coords[0], (int) coords[1], (int) coords[2], block.getId(), block.getMetadata());
                output += "Placed " + describe(block) + " in " + format(coords[0]) + ", " + format(coords[1]) + ", "
                        + format(coords[2]) + ", w:" + level.getName();
                break;
            }
            case "give": {
                Player player = server.getPlayerManager().get(args.isEmpty() ? "" : args.get(0));
                if (player != null) {
                    Item item = fromString(args.size() > 1 ? args.get(1) : "");
                    if ((player.getGamemode() & 0x01) == 0x01) {
                        return "Player is in creative mode.";
                    }
                    if (item.getId() == 0) {
                        return "You cannot give an air block to a player.";
                    }
                    item.setCount(args.size() > 2 ? parseInt(args.get(2)) : item.getMaxStackSize());
                    player.addItem(item.getId(), item.getMetadata(), item.getCount(), true);
                    output += "Giving " + item.getCount() + " of " + item.getName() + " (" + item.getId() + ":"
                            + item.getMetadata() + ") to " + player.getUsername();
                    break;
                }
                Item item = fromString(args.isEmpty() ? "" : args.get(0));
                if (!(issuer instanceof Player giver)) {
                    return "You cant give an item to a non-player.";
                }
                if ((giver.getGamemode() & 0x01) == 0x01) {
                    output += "You are in creative mode.";
                    break;
                }
                if (item.getId() == 0) {
                    output += "You cannot give an air block to a player.";
                    break;
                }
                item.setCount(args.size() > 1 ? parseInt(args.get(1)) : item.getMaxStackSize());
                giver.addItem(item.getId(), item.getMetadata(), item.getCount(), true);
                output += "Giving " + item.getCount() + " of " + item.getName() + " (" + item.getId() + ":"
                        + item.getMetadata() + ") to " + giver.getUsername();
                break;
            }
            default:
                break;
        }
        return output;
    }

    /** Port of BlockAPI::fromString(). */
    public static Item fromString(String str) {
        String[] parts = str.replace(" ", "_").trim().split(":", -1);
        int meta = parts.length > 1 ? (parseInt(parts[1]) & 0xFFFF) : 0;
        int id = Material.byName(parts[0]);
        return BlockRegistry.getItem(id, meta, 1);
    }

    private static String describe(Block block) {
        return "Block " + block.name + " (" + block.getId() + ":" + block.getMetadata() + ")";
    }

    private static String format(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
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

    private static int parseInt(String raw) {
        try {
            return (int) Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
