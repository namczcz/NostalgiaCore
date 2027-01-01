package io.nostalgiacore.command;

import io.nostalgiacore.Server;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.world.Level;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/API/TimeAPI.php. */
public class TimeManager {
    /** Port of TimeAPI::$phases. */
    public static final Map<String, Integer> PHASES = new LinkedHashMap<>();

    static {
        PHASES.put("day", 0);
        PHASES.put("sunset", 9500);
        PHASES.put("night", 10900);
        PHASES.put("sunrise", 17800);
    }

    private final Server server;

    public TimeManager(Server server) {
        this.server = server;
    }

    /** Port of TimeAPI::init(). */
    public void init() {
        server.getConsole().register("time", "<check|set|add> [time]", this::commandHandler);
    }

    /** Port of TimeAPI::commandHandler(). */
    public String commandHandler(String cmd, List<String> args, Object issuer, Object alias) {
        String output = "";
        if (!"time".equals(cmd)) {
            return output;
        }
        Level level = issuer instanceof Player player ? player.getLevel() : server.getLevelManager().getDefault();
        String p = args.isEmpty() ? "" : args.remove(0).toLowerCase();
        String world;
        switch (p) {
            case "check": {
                if (!args.isEmpty() && args.get(0).startsWith("w:")) {
                    String levelName = args.get(0).replace("w:", "");
                    Level found = server.getLevelManager().get(levelName);
                    if (found != null) {
                        level = found;
                        world = " in world \"" + levelName + "\"";
                    } else {
                        output += "World \"" + levelName + "\" doesn't exist or loaded!";
                        break;
                    }
                } else {
                    world = " in world \"" + level.getName() + "\"";
                }
                output += "Time" + world + ": " + getDate(level) + ", " + getPhase(level)
                        + " (" + get(true, level) + " ticks)\n";
                break;
            }
            case "add": {
                if (args.size() > 1 && args.get(1).startsWith("w:")) {
                    String levelName = args.get(1).replace("w:", "");
                    Level found = server.getLevelManager().get(levelName);
                    if (found != null) {
                        level = found;
                        world = " to the time of world \"" + levelName + "\"";
                    } else {
                        output += "World \"" + levelName + "\" doesn't exist or loaded!";
                        break;
                    }
                } else {
                    world = " to the time of world \"" + level.getName() + "\"";
                }
                String addTime = args.isEmpty() ? "" : args.remove(0);
                if (!isNumeric(addTime)) {
                    output += "Time must be an integer!";
                    break;
                }
                int amount = (int) Double.parseDouble(addTime);
                add(amount, level);
                output += "Added " + amount + " ticks" + world + "\n";
                break;
            }
            case "set": {
                if (args.size() > 1 && args.get(1).startsWith("w:")) {
                    String levelName = args.get(1).replace("w:", "");
                    Level found = server.getLevelManager().get(levelName);
                    if (found != null) {
                        level = found;
                        world = " in world \"" + levelName + "\"";
                    } else {
                        output += "World \"" + levelName + "\" doesn't exist or loaded!";
                        break;
                    }
                } else {
                    world = " in world \"" + level.getName() + "\"";
                }
                String setTime = args.isEmpty() ? "" : args.remove(0);
                Object value;
                if (isNumeric(setTime)) {
                    value = (int) Double.parseDouble(setTime);
                } else if ("sunrise".equals(setTime) || "day".equals(setTime)
                        || "sunset".equals(setTime) || "night".equals(setTime)) {
                    value = setTime;
                } else {
                    output += "Wrong time!";
                    break;
                }
                set(value, level);
                output += "Set the time to " + value + world + "\n";
                break;
            }
            case "sunrise":
            case "day":
            case "sunset":
            case "night": {
                if (args.size() > 1 && args.get(1).startsWith("w:")) {
                    String levelName = args.get(1).replace("w:", "");
                    Level found = server.getLevelManager().get(levelName);
                    if (found != null) {
                        level = found;
                        world = " in world \"" + levelName + "\"";
                    } else {
                        output += "World \"" + levelName + "\" doesn't exist or loaded!";
                        break;
                    }
                } else {
                    world = " in world \"" + level.getName() + "\"";
                }
                set(p, level);
                output += "Set the time to " + p + world + "\n";
                break;
            }
            default:
                output += "Usage: /time <check|set|add> [time] [w:world]\n";
                break;
        }
        return output;
    }

    private static boolean isNumeric(String raw) {
        try {
            Double.parseDouble(raw);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Port of TimeAPI::getDate(). */
    public String getDate(Level level) {
        int time = get(false, level);
        int hours = (int) ((Math.floor(time / 800.0) + 6) % 24);
        int minutes = (int) Math.floor((time % 800) / 13.33);
        return String.format("%02d:%02d", hours, minutes);
    }

    /** Port of TimeAPI::get(). */
    public int get(boolean raw, Level level) {
        Level target = level != null ? level : server.getLevelManager().getDefault();
        return raw ? target.getTime() : Math.abs(target.getTime()) % 19200;
    }

    /** Port of TimeAPI::getPhase(). */
    public String getPhase(Level level) {
        int time = get(false, level);
        if (time < PHASES.get("sunset")) {
            return "day";
        } else if (time < PHASES.get("night")) {
            return "sunset";
        } else if (time < PHASES.get("sunrise")) {
            return "night";
        }
        return "sunrise";
    }

    /** Port of TimeAPI::add(). */
    public void add(int time, Level level) {
        Level target = level != null ? level : server.getLevelManager().getDefault();
        target.setTime(target.getTime() + time);
    }

    /** Port of TimeAPI::set(). */
    public int set(Object time, Level level) {
        Level target = level != null ? level : server.getLevelManager().getDefault();
        if (time instanceof String name && PHASES.containsKey(name)) {
            target.setTime(PHASES.get(name));
        } else {
            target.setTime((int) Double.parseDouble(String.valueOf(time)));
        }
        return target.getTime();
    }

    public int night() {
        return set("night", null);
    }

    public int day() {
        return set("day", null);
    }

    public int sunrise() {
        return set("sunrise", null);
    }

    public int sunset() {
        return set("sunset", null);
    }
}
