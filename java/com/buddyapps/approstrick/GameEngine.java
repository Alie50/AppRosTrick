package com.buddyapps.approstrick;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Rules, grids and the tactical AI of the Dots &amp; Boxes game (square + triangular).
 * Pure Java, no Android dependencies.
 */
public class GameEngine {

    public static final int MODE_PVP = 0;
    public static final int MODE_PVC = 1;
    public static final int MODE_CVC = 2;

    public static final int TYPE_SQUARE = 0;
    public static final int TYPE_TRIANGLE = 1;

    /** vertical spacing of the triangular grid rows (sqrt(3)/2). */
    public static final float ROW_H = 0.8660254f;

    public static class Player {
        public String name = "";
        public int color = 0xFF3498DB;
        public int score = 0;
        public boolean bot = false;

        public String initial() {
            String n = name == null ? "" : name.trim();
            if (n.isEmpty()) return "?";
            return n.substring(0, 1).toUpperCase();
        }
    }

    public final Player[] players = new Player[]{new Player(), new Player()};
    public int mode = MODE_PVP;
    public int gridSize = 6;
    public int gridType = TYPE_SQUARE;
    public int current = 0;
    public boolean gameOver = false;

    public int rows, cols;
    public float[] px = new float[0];
    public float[] py = new float[0];
    public float boundsW = 1f;
    public float boundsH = 1f;

    /** every edge as {dotA, dotB}. */
    public int[][] edges = new int[0][];
    /** every shape (box / triangle) as its edge indices. */
    public int[][] shapeEdges = new int[0][];
    /** edge index -> indices of the shapes that use it. */
    public int[][] edgeShapes = new int[0][];
    public int[] edgeOwner = new int[0];
    public int[] shapeOwner = new int[0];
    public int lineCount = 0;
    public int ownedShapes = 0;
    public int[] lastClosed = new int[0];

    private final Map<Integer, Integer> edgeIndex = new HashMap<Integer, Integer>();
    private final Random rnd = new Random();

    public boolean isBot(int player) {
        return players[player].bot;
    }

    public boolean botTurn() {
        return !gameOver && players[current].bot;
    }

    /** (re)builds the dots, edges and shapes for the current settings. */
    public void build() {
        List<int[]> edgeList = new ArrayList<int[]>();
        List<int[]> shapeList = new ArrayList<int[]>();
        edgeIndex.clear();

        rows = gridSize + 1;
        cols = gridSize + 1;
        int n = rows * cols;
        px = new float[n];
        py = new float[n];

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int id = r * cols + c;
                px[id] = c + (gridType == TYPE_TRIANGLE && (r % 2 != 0) ? 0.5f : 0f);
                py[id] = gridType == TYPE_TRIANGLE ? r * ROW_H : r;
            }
        }

        if (gridType == TYPE_SQUARE) {
            for (int r = 0; r < rows; r++)
                for (int c = 0; c < gridSize; c++)
                    addEdge(edgeList, r * cols + c, r * cols + c + 1);
            for (int r = 0; r < gridSize; r++)
                for (int c = 0; c < cols; c++)
                    addEdge(edgeList, r * cols + c, (r + 1) * cols + c);
            for (int r = 0; r < gridSize; r++) {
                for (int c = 0; c < gridSize; c++) {
                    int a = r * cols + c, b = a + 1, ac = a + cols, bd = ac + 1;
                    shapeList.add(new int[]{idx(a, b), idx(b, bd), idx(ac, bd), idx(a, ac)});
                }
            }
        } else {
            for (int r = 0; r < gridSize; r++) {
                for (int c = 0; c < gridSize; c++) {
                    int a = r * cols + c, b = a + 1, below = (r + 1) * cols;
                    if (r % 2 == 0) {
                        int t1 = below + c, t2 = below + c + 1;
                        addEdge(edgeList, a, b);
                        addEdge(edgeList, a, t1);
                        addEdge(edgeList, b, t1);
                        addEdge(edgeList, b, t2);
                        addEdge(edgeList, t1, t2);
                        shapeList.add(new int[]{idx(a, b), idx(a, t1), idx(b, t1)});     // pointing down
                        shapeList.add(new int[]{idx(b, t1), idx(b, t2), idx(t1, t2)});   // pointing up
                    } else {
                        int t1 = below + c, t2 = below + c + 1;
                        addEdge(edgeList, a, b);
                        addEdge(edgeList, a, t1);
                        addEdge(edgeList, a, t2);
                        addEdge(edgeList, t1, t2);
                        addEdge(edgeList, b, t2);
                        shapeList.add(new int[]{idx(a, b), idx(a, t2), idx(b, t2)});     // pointing down
                        shapeList.add(new int[]{idx(a, t1), idx(a, t2), idx(t1, t2)});   // pointing up
                    }
                }
            }
        }

        edges = edgeList.toArray(new int[edgeList.size()][]);
        shapeEdges = shapeList.toArray(new int[shapeList.size()][]);

        edgeShapes = new int[edges.length][];
        int[] count = new int[edges.length];
        for (int[] shape : shapeEdges)
            for (int e : shape) count[e]++;
        for (int i = 0; i < count.length; i++) edgeShapes[i] = new int[count[i]];
        int[] fill = new int[edges.length];
        for (int s = 0; s < shapeEdges.length; s++)
            for (int e : shapeEdges[s]) edgeShapes[e][fill[e]++] = s;

        edgeOwner = new int[edges.length];
        Arrays.fill(edgeOwner, -1);
        shapeOwner = new int[shapeEdges.length];
        Arrays.fill(shapeOwner, -1);
        lineCount = 0;
        ownedShapes = 0;
        lastClosed = new int[0];
        gameOver = false;

        float maxX = 0f, maxY = 0f;
        for (int i = 0; i < n; i++) {
            if (px[i] > maxX) maxX = px[i];
            if (py[i] > maxY) maxY = py[i];
        }
        boundsW = Math.max(1f, maxX);
        boundsH = Math.max(1f, maxY);
    }

    private void addEdge(List<int[]> list, int a, int b) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        Integer ex = edgeIndex.get(lo * 100000 + hi);
        if (ex != null) return;
        edgeIndex.put(lo * 100000 + hi, list.size());
        list.add(new int[]{lo, hi});
    }

    private int idx(int a, int b) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        Integer v = edgeIndex.get(lo * 100000 + hi);
        return v == null ? -1 : v;
    }

    /** keeps the players and settings, clears the board and the scores. */
    public void newRound() {
        edgeOwner = new int[edges.length];
        Arrays.fill(edgeOwner, -1);
        shapeOwner = new int[shapeEdges.length];
        Arrays.fill(shapeOwner, -1);
        lineCount = 0;
        ownedShapes = 0;
        lastClosed = new int[0];
        gameOver = false;
        current = 0;
        players[0].score = 0;
        players[1].score = 0;
    }

    /**
     * Plays one edge for the player whose turn it is.
     *
     * @return the number of shapes closed by the move, or -1 when the move is not allowed.
     */
    public int play(int edge) {
        if (gameOver) return -1;
        if (edge < 0 || edge >= edges.length) return -1;
        if (edgeOwner[edge] >= 0) return -1;

        int me = current;
        edgeOwner[edge] = me;
        lineCount++;

        List<Integer> closed = new ArrayList<Integer>();
        for (int s : edgeShapes[edge]) {
            if (shapeOwner[s] >= 0) continue;
            boolean full = true;
            for (int e : shapeEdges[s]) {
                if (edgeOwner[e] < 0) {
                    full = false;
                    break;
                }
            }
            if (full) {
                shapeOwner[s] = me;
                ownedShapes++;
                closed.add(s);
            }
        }

        players[me].score += closed.size();
        if (closed.isEmpty()) current = 1 - me;

        lastClosed = new int[closed.size()];
        for (int i = 0; i < lastClosed.length; i++) lastClosed[i] = closed.get(i);

        if (ownedShapes >= shapeEdges.length || lineCount >= edges.length) gameOver = true;
        return closed.size();
    }

    /** -1 for a draw, otherwise the index of the player with the higher score. */
    public int winner() {
        if (players[0].score == players[1].score) return -1;
        return players[0].score > players[1].score ? 0 : 1;
    }

    public int drawnIn(int shape) {
        int n = 0;
        for (int e : shapeEdges[shape])
            if (edgeOwner[e] >= 0) n++;
        return n;
    }

    /**
     * Tactical AI: take a winning move, else a safe move, else the least damaging one.
     *
     * @return the edge to play, or -1 when the board is full.
     */
    public int bestMove() {
        int best = -1, bestGain = 0;
        for (int e = 0; e < edges.length; e++) {
            if (edgeOwner[e] >= 0) continue;
            int gain = 0;
            for (int s : edgeShapes[e]) {
                if (shapeOwner[s] >= 0) continue;
                if (drawnIn(s) == shapeEdges[s].length - 1) gain++;
            }
            if (gain > bestGain) {
                bestGain = gain;
                best = e;
            }
        }
        if (best >= 0) return best;

        List<Integer> safe = new ArrayList<Integer>();
        for (int e = 0; e < edges.length; e++) {
            if (edgeOwner[e] >= 0) continue;
            if (!givesOpponentCapture(e)) safe.add(e);
        }
        if (!safe.isEmpty()) return safe.get(rnd.nextInt(safe.size()));

        int minDamage = Integer.MAX_VALUE;
        List<Integer> pick = new ArrayList<Integer>();
        for (int e = 0; e < edges.length; e++) {
            if (edgeOwner[e] >= 0) continue;
            int damage = 0;
            for (int s : edgeShapes[e]) {
                if (shapeOwner[s] < 0) damage += drawnIn(s);
            }
            if (damage < minDamage) {
                minDamage = damage;
                pick.clear();
                pick.add(e);
            } else if (damage == minDamage) {
                pick.add(e);
            }
        }
        if (pick.isEmpty()) return -1;
        return pick.get(rnd.nextInt(pick.size()));
    }

    /** true when drawing this edge would hand a shape to the opponent. */
    private boolean givesOpponentCapture(int edge) {
        for (int s : edgeShapes[edge]) {
            if (shapeOwner[s] >= 0) continue;
            if (drawnIn(s) + 1 == shapeEdges[s].length - 1) return true;
        }
        return false;
    }
}
