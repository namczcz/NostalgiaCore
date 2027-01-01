package io.nostalgiacore.network.query;

import io.nostalgiacore.Server;

import java.util.LinkedHashMap;
import java.util.Map;

/** Port of src/API/QueryAPI.php. */
public class QueryAPI {
    public static final Object NOT_FOUND_VALUE = null;

    private final Map<String, Object> queryData = new LinkedHashMap<>();

    public QueryAPI(Server server) {
        updateQueryData("splitnum", String.valueOf((char) 128));
        updateQueryData("hostname", server.getName());
        updateQueryData("gametype", (server.getGamemode() & 0x01) == 0 ? "SMP" : "CMP");
        updateQueryData("game_id", "MINECRAFTPE");
        updateQueryData("version", Server.CURRENT_MINECRAFT_VERSION);
        updateQueryData("server_engine", "NostalgiaCore " + Server.MAJOR_VERSION);
        addToQuery("plugins");
        addToQuery("map");
        addToQuery("numplayers");
        updateQueryData("maxplayers", server.getMaxClients());
        updateQueryData("whitelist", server.getProperties().getBoolean("white-list", false) ? "on" : "off");
        updateQueryData("hostport", server.getProperties().get("server-port", "19132"));
        addToQuery("tps");
    }

    public void updateQueryData(String name, Object value) {
        queryData.put(name, value);
    }

    public void addToQuery(String name) {
        updateQueryData(name, NOT_FOUND_VALUE);
    }

    public Map<String, Object> getQueryData() {
        return queryData;
    }
}
