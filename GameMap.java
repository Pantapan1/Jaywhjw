package com.rumblewild.game;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class GameMap {
    public static final int TILE_GRASS = 0;
    public static final int TILE_WALL = 1;
    public static final int TILE_BUSH = 2;
    public static final int TILE_GEM_MINE = 3;
    public static final int TILE_BLUE_SPAWN = 4;
    public static final int TILE_RED_SPAWN = 5;

    public static final float TILE_SIZE = 110f;

    public String name = "Клеверная Поляна";
    public int cols = 18;
    public int rows = 12;
    public int[][] tiles;

    public GameMap() {
        tiles = new int[rows][cols];
    }

    public static GameMap fromJson(JSONObject obj) {
        GameMap m = new GameMap();
        if (obj == null) return m;
        m.name = obj.optString("name", "Арена");
        m.cols = obj.optInt("cols", 18);
        m.rows = obj.optInt("rows", 12);
        m.tiles = new int[m.rows][m.cols];
        JSONArray arr = obj.optJSONArray("tiles");
        if (arr != null) {
            for (int r = 0; r < m.rows && r < arr.length(); r++) {
                JSONArray row = arr.optJSONArray(r);
                if (row != null) {
                    for (int c = 0; c < m.cols && c < row.length(); c++) {
                        m.tiles[r][c] = row.optInt(c, 0);
                    }
                }
            }
        }
        return m;
    }

    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("name", name);
            obj.put("cols", cols);
            obj.put("rows", rows);
            JSONArray arr = new JSONArray();
            for (int r = 0; r < rows; r++) {
                JSONArray row = new JSONArray();
                for (int c = 0; c < cols; c++) {
                    row.put(tiles[r][c]);
                }
                arr.put(row);
            }
            obj.put("tiles", arr);
        } catch (Exception ignored) {}
        return obj;
    }

    public float getWorldWidth() { return cols * TILE_SIZE; }
    public float getWorldHeight() { return rows * TILE_SIZE; }

    public int getTileAtWorld(float wx, float wy) {
        int c = (int) (wx / TILE_SIZE);
        int r = (int) (wy / TILE_SIZE);
        if (r < 0 || r >= rows || c < 0 || c >= cols) return TILE_WALL;
        return tiles[r][c];
    }

    public boolean isSolid(float wx, float wy, float radius) {
        return getTileAtWorld(wx - radius, wy - radius) == TILE_WALL
            || getTileAtWorld(wx + radius, wy - radius) == TILE_WALL
            || getTileAtWorld(wx - radius, wy + radius) == TILE_WALL
            || getTileAtWorld(wx + radius, wy + radius) == TILE_WALL;
    }

    public boolean isInBush(float wx, float wy) {
        return getTileAtWorld(wx, wy) == TILE_BUSH;
    }

    public List<float[]> getSpawns(int tileType) {
        List<float[]> list = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (tiles[r][c] == tileType) {
                    list.add(new float[]{(c + 0.5f) * TILE_SIZE, (r + 0.5f) * TILE_SIZE});
                }
            }
        }
        if (list.isEmpty()) {
            list.add(new float[]{getWorldWidth() * 0.5f, getWorldHeight() * 0.5f});
        }
        return list;
    }
}
