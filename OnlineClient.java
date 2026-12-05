package com.rumblewild.game;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public class OnlineClient {
    public static class RemotePlayer {
        public String id;
        public String name;
        public String heroId;
        public int team;
        public float x, y, targetX, targetY;
        public float angle;
        public int hp = 4000;
        public int gems = 0;
        public long lastSeenMs = System.currentTimeMillis();
    }

    public interface Listener {
        void onConnected(String myId, String room, int team);
        void onRemoteFire(String playerId, float angle, boolean isSuper);
        void onDisconnected(String reason);
    }

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build();

    private WebSocket ws;
    public volatile boolean connected = false;
    public volatile int pingMs = 0;
    public String myId = "p_" + UUID.randomUUID().toString().substring(0, 6);
    public String currentRoom = "WILD1";
    public int myTeam = 0;
    public final Map<String, RemotePlayer> remotePlayers = new ConcurrentHashMap<>();
    private long lastPingSentMs = 0;
    private Listener listener;

    public void connect(String serverUrl, String room, String playerName, String heroId, Listener listener) {
        disconnect();
        this.listener = listener;
        this.currentRoom = (room == null || room.trim().isEmpty()) ? "WILD1" : room.trim().toUpperCase();
        if (serverUrl == null || (!serverUrl.startsWith("ws://") && !serverUrl.startsWith("wss://"))) {
            if (listener != null) listener.onDisconnected("Неверный WebSocket URL");
            return;
        }
        try {
            Request req = new Request.Builder().url(serverUrl).build();
            ws = client.newWebSocket(req, new WebSocketListener() {
                @Override
                public void onOpen(WebSocket webSocket, Response response) {
                    connected = true;
                    try {
                        JSONObject join = new JSONObject();
                        join.put("type", "join");
                        join.put("id", myId);
                        join.put("room", currentRoom);
                        join.put("name", playerName);
                        join.put("heroId", heroId);
                        webSocket.send(join.toString());
                        sendPing();
                    } catch (Exception ignored) {}
                    if (listener != null) listener.onConnected(myId, currentRoom, myTeam);
                }

                @Override
                public void onMessage(WebSocket webSocket, String text) {
                    handleMessage(text);
                }

                @Override
                public void onFailure(WebSocket webSocket, Throwable t, Response response) {
                    connected = false;
                    if (listener != null) listener.onDisconnected(t.getMessage() != null ? t.getMessage() : "Нет связи");
                }

                @Override
                public void onClosed(WebSocket webSocket, int code, String reason) {
                    connected = false;
                    if (listener != null) listener.onDisconnected(reason);
                }
            });
        } catch (Exception e) {
            connected = false;
            if (listener != null) listener.onDisconnected(e.getMessage());
        }
    }

    private void handleMessage(String text) {
        try {
            JSONObject msg = new JSONObject(text);
            String type = msg.optString("type", "");
            if ("pong".equals(type) || ("ping".equals(type) && msg.optLong("t") == lastPingSentMs)) {
                pingMs = (int) Math.max(1, System.currentTimeMillis() - lastPingSentMs);
            } else if ("joined".equals(type)) {
                myTeam = msg.optInt("team", 0);
                JSONArray arr = msg.optJSONArray("players");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) upsertPlayer(arr.getJSONObject(i));
                }
            } else if ("player_joined".equals(type)) {
                upsertPlayer(msg.optJSONObject("player"));
            } else if ("state".equals(type)) {
                String id = msg.optString("id", "");
                if (!id.equals(myId)) upsertPlayer(msg.optJSONObject("state"));
            } else if ("player_left".equals(type)) {
                remotePlayers.remove(msg.optString("id", ""));
            } else if ("fire".equals(type) || "super".equals(type)) {
                String id = msg.optString("id", "");
                if (!id.equals(myId) && listener != null) {
                    listener.onRemoteFire(id, (float) msg.optDouble("angle", 0), "super".equals(type));
                }
            }
        } catch (Exception ignored) {}
    }

    private void upsertPlayer(JSONObject o) {
        if (o == null) return;
        String id = o.optString("id", "");
        if (id.isEmpty() || id.equals(myId)) return;
        RemotePlayer rp = remotePlayers.get(id);
        if (rp == null) {
            rp = new RemotePlayer();
            rp.id = id;
            rp.x = (float) o.optDouble("x", 300);
            rp.y = (float) o.optDouble("y", 300);
            remotePlayers.put(id, rp);
        }
        rp.name = o.optString("name", "Игрок");
        rp.heroId = o.optString("heroId", "bunny");
        rp.team = o.optInt("team", 1);
        rp.targetX = (float) o.optDouble("x", rp.x);
        rp.targetY = (float) o.optDouble("y", rp.y);
        rp.angle = (float) o.optDouble("angle", rp.angle);
        rp.hp = o.optInt("hp", rp.hp);
        rp.gems = o.optInt("gems", rp.gems);
        rp.lastSeenMs = System.currentTimeMillis();
    }

    public void sendPing() {
        if (!connected || ws == null) return;
        try {
            lastPingSentMs = System.currentTimeMillis();
            JSONObject p = new JSONObject();
            p.put("type", "ping");
            p.put("t", lastPingSentMs);
            ws.send(p.toString());
        } catch (Exception ignored) {}
    }

    public void sendState(Fighter f) {
        if (!connected || ws == null || f == null) return;
        try {
            JSONObject st = new JSONObject();
            st.put("x", Math.round(f.x));
            st.put("y", Math.round(f.y));
            st.put("angle", f.aimAngle);
            st.put("hp", f.hp);
            st.put("gems", f.gems);
            st.put("heroId", f.stats.id);
            JSONObject msg = new JSONObject();
            msg.put("type", "state");
            msg.put("state", st);
            ws.send(msg.toString());
        } catch (Exception ignored) {}
    }

    public void sendFire(float angle, boolean isSuper) {
        if (!connected || ws == null) return;
        try {
            JSONObject msg = new JSONObject();
            msg.put("type", isSuper ? "super" : "fire");
            msg.put("angle", angle);
            ws.send(msg.toString());
        } catch (Exception ignored) {}
    }

    public void disconnect() {
        connected = false;
        remotePlayers.clear();
        if (ws != null) {
            try { ws.close(1000, "bye"); } catch (Exception ignored) {}
            ws = null;
        }
    }
}
