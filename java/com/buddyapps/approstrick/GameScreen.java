package com.buddyapps.approstrick;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Scoreboard, turn bar, board and the end-of-game modal. */
public class GameScreen {

    public interface Listener {
        void onHome();
    }

    private final Activity activity;
    private final GameEngine engine;
    private final SoundFx sound;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private FrameLayout root;
    private FrameLayout boardHolder;
    private BoardView board;
    private final TextView[] scoreText = new TextView[2];
    private final TextView[] nameText = new TextView[2];
    private final TextView[] initialText = new TextView[2];
    private final LinearLayout[] card = new LinearLayout[2];
    private TextView turnText;
    private TextView turnSub;
    private TextView soundButton;
    private FrameLayout overlay;
    private boolean finished;

    private final Runnable aiTask = new Runnable() {
        @Override
        public void run() {
            if (engine.gameOver || finished) return;
            if (!engine.players[engine.current].bot) return;
            int move = engine.bestMove();
            if (move >= 0) play(move);
        }
    };

    public GameScreen(Activity activity, GameEngine engine, SoundFx sound, Listener listener) {
        this.activity = activity;
        this.engine = engine;
        this.sound = sound;
        this.listener = listener;
    }

    private int dp(float v) {
        return Ui.dpi(activity, v);
    }

    public View build() {
        root = new FrameLayout(activity);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(14), dp(14), dp(14));
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // top bar
        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView home = Ui.text(activity, "🏠", 16, Ui.INK, 400, Gravity.CENTER);
        home.setBackground(Ui.circle(0xFFFFFFFF, Ui.BORDER, 1.5f, activity));
        home.setClickable(true);
        home.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sound.uiClick();
                goHome();
            }
        });
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(40), dp(40));
        hp.setMarginEnd(dp(8));
        top.addView(home, hp);

        TextView replay = Ui.text(activity, "↻ إعادة اللعب", 12, Ui.INK, 800, Gravity.CENTER);
        replay.setPadding(dp(12), dp(9), dp(12), dp(9));
        replay.setBackground(Ui.round(0xFFFFFFFF, 14, Ui.BORDER, 1.5f, activity));
        replay.setClickable(true);
        replay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sound.uiClick();
                replay();
            }
        });
        top.addView(replay, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View spacer = new View(activity);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        soundButton = Ui.text(activity, sound.isMuted() ? "🔇" : "🔊", 16, Ui.INK, 400, Gravity.CENTER);
        soundButton.setBackground(Ui.circle(0xFFFFFFFF, Ui.BORDER, 1.5f, activity));
        soundButton.setClickable(true);
        soundButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sound.setMuted(!sound.isMuted());
                soundButton.setText(sound.isMuted() ? "🔇" : "🔊");
                if (!sound.isMuted()) sound.uiClick();
            }
        });
        top.addView(soundButton, new LinearLayout.LayoutParams(dp(40), dp(40)));
        col.addView(top);

        // score cards
        LinearLayout scores = new LinearLayout(activity);
        scores.setOrientation(LinearLayout.HORIZONTAL);
        scores.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams scoresLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scoresLp.topMargin = dp(12);
        col.addView(scores, scoresLp);
        for (int i = 0; i < 2; i++) {
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            cp.setMarginStart(dp(i == 0 ? 0 : 5));
            cp.setMarginEnd(dp(i == 0 ? 5 : 0));
            scores.addView(scoreCard(i), cp);
        }

        // turn bar
        LinearLayout turnCard = new LinearLayout(activity);
        turnCard.setOrientation(LinearLayout.VERTICAL);
        turnCard.setGravity(Gravity.CENTER);
        turnCard.setBackground(Ui.round(0xFFFFFFFF, 16, Ui.BORDER, 1.5f, activity));
        turnCard.setPadding(dp(10), dp(9), dp(10), dp(9));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(10);
        col.addView(turnCard, tp);

        turnText = Ui.text(activity, "", 13.5f, Ui.INK, 800, Gravity.CENTER);
        turnCard.addView(turnText);

        turnSub = Ui.text(activity, "", 10.5f, Ui.MUTED, 500, Gravity.CENTER);
        LinearLayout.LayoutParams sp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp2.topMargin = dp(3);
        turnCard.addView(turnSub, sp2);

        // board
        boardHolder = new FrameLayout(activity);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        bp.topMargin = dp(10);
        col.addView(boardHolder, bp);

        board = new BoardView(activity, engine);
        board.setListener(new BoardView.Listener() {
            @Override
            public void onMove(int edge) {
                play(edge);
            }
        });
        boardHolder.addView(board, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        updateHud();
        if (engine.players[engine.current].bot) scheduleAi();
        return root;
    }

    private View scoreCard(final int i) {
        LinearLayout c = new LinearLayout(activity);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(10), dp(10), dp(10), dp(10));
        c.setBackground(Ui.round(0xFFFFFFFF, 22, Ui.BORDER, 1.5f, activity));
        card[i] = c;

        TextView initial = Ui.text(activity, engine.players[i].initial(), 15, 0xFFFFFFFF, 900, Gravity.CENTER);
        initial.setBackground(Ui.circle(engine.players[i].color, activity));
        c.addView(initial, new LinearLayout.LayoutParams(dp(34), dp(34)));
        initialText[i] = initial;

        TextView name = Ui.text(activity, engine.players[i].name, 12.5f, 0xFF475569, 700, Gravity.CENTER);
        name.setSingleLine(true);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.topMargin = dp(5);
        c.addView(name, np);
        nameText[i] = name;

        TextView score = Ui.text(activity, "0", 26, Ui.INK, 900, Gravity.CENTER);
        c.addView(score);
        scoreText[i] = score;
        return c;
    }

    private void play(int edge) {
        if (engine.gameOver || finished) return;
        int closed = engine.play(edge);
        if (closed < 0) return;
        if (closed > 0) {
            sound.boxCompleted();
            for (int s : engine.lastClosed) board.popShape(s);
        } else {
            sound.click();
        }
        board.invalidate();
        updateHud();
        if (engine.gameOver) {
            finishGame();
        } else if (engine.players[engine.current].bot) {
            scheduleAi();
        }
    }

    private void scheduleAi() {
        board.setLocked(true);
        handler.removeCallbacks(aiTask);
        handler.postDelayed(aiTask, 700);
        updateHud();
    }

    private void updateHud() {
        for (int i = 0; i < 2; i++) {
            GameEngine.Player p = engine.players[i];
            scoreText[i].setText(String.valueOf(p.score));
            nameText[i].setText(p.name);
            initialText[i].setText(p.initial());
            initialText[i].setBackground(Ui.circle(p.color, activity));
            boolean turn = !engine.gameOver && engine.current == i;
            card[i].setBackground(turn
                    ? Ui.round(0xFFFFFFFF, 22, p.color, 3f, activity)
                    : Ui.round(0xFFFFFFFF, 22, Ui.BORDER, 1.5f, activity));
            card[i].setElevation(turn ? dp(2) : 0);
            float target = turn ? 1.03f : 1f;
            if (Math.abs(card[i].getScaleX() - target) > 0.001f) {
                card[i].animate().scaleX(target).scaleY(target).setDuration(280).start();
            }
        }

        if (engine.gameOver) {
            turnText.setText("🏁 انتهت المباراة");
            turnText.setTextColor(Ui.INK);
        } else if (engine.players[engine.current].bot) {
            turnText.setText("⚙️ " + engine.players[engine.current].name + " يفكّر الآن...");
            turnText.setTextColor(engine.players[engine.current].color);
        } else {
            turnText.setText("🎯 دور " + engine.players[engine.current].name);
            turnText.setTextColor(engine.players[engine.current].color);
        }
        turnSub.setText(modeLabel() + " • " + engine.gridSize + "×" + engine.gridSize
                + (engine.gridType == GameEngine.TYPE_SQUARE ? " مربعة" : " مثلثية"));
        if (board != null && !finished) {
            board.setLocked(engine.players[engine.current].bot && !engine.gameOver);
        }
    }

    private String modeLabel() {
        switch (engine.mode) {
            case GameEngine.MODE_PVC:
                return "ضد الكمبيوتر";
            case GameEngine.MODE_CVC:
                return "AI ضد AI";
            default:
                return "لاعب ضد لاعب";
        }
    }

    private void finishGame() {
        finished = true;
        handler.removeCallbacks(aiTask);
        board.setLocked(true);
        int winner = engine.winner();
        boolean humanLost = engine.mode == GameEngine.MODE_PVC && winner == 1;
        sound.gameOver(!humanLost);
        showOverlay();
    }

    private void showOverlay() {
        if (overlay != null) {
            root.removeView(overlay);
            overlay = null;
        }
        final FrameLayout dim = new FrameLayout(activity);
        dim.setBackgroundColor(0x8A0F172A);
        dim.setClickable(true);
        root.addView(dim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay = dim;

        LinearLayout cardBox = new LinearLayout(activity);
        cardBox.setOrientation(LinearLayout.VERTICAL);
        cardBox.setGravity(Gravity.CENTER_HORIZONTAL);
        cardBox.setBackground(Ui.round(0xFFFFFFFF, 30, 0xFFF1F5F9, 2f, activity));
        cardBox.setPadding(dp(20), dp(22), dp(20), dp(18));
        cardBox.setElevation(dp(10));
        cardBox.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.gravity = Gravity.CENTER;
        bp.setMargins(dp(26), dp(26), dp(26), dp(26));
        dim.addView(cardBox, bp);

        int winner = engine.winner();
        boolean draw = winner < 0;
        TextView icon = Ui.text(activity, draw ? "🤝" : "🏆", 44, Ui.INK, 400, Gravity.CENTER);
        cardBox.addView(icon);

        TextView headline = Ui.text(activity, draw ? "تعادل رائع!" : "تهانينا، فوز مستحق!", 20, Ui.INK, 900, Gravity.CENTER);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = dp(6);
        cardBox.addView(headline, hp);

        TextView who = Ui.text(activity, draw ? "النتيجة متساوية بين اللاعبين" : "الفائز: " + engine.players[winner].name,
                14, draw ? Ui.MUTED : engine.players[winner].color, 800, Gravity.CENTER);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.topMargin = dp(4);
        wp.bottomMargin = dp(14);
        cardBox.addView(who, wp);

        LinearLayout resultRow = new LinearLayout(activity);
        resultRow.setOrientation(LinearLayout.HORIZONTAL);
        resultRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        cardBox.addView(resultRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int i = 0; i < 2; i++) {
            GameEngine.Player p = engine.players[i];
            LinearLayout col = new LinearLayout(activity);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setBackground(Ui.round(Ui.SURFACE, 18, 0xFFF1F5F9, 1.5f, activity));
            col.setPadding(dp(8), dp(10), dp(8), dp(10));

            TextView initial = Ui.text(activity, p.initial(), 13, 0xFFFFFFFF, 900, Gravity.CENTER);
            initial.setBackground(Ui.circle(p.color, activity));
            col.addView(initial, new LinearLayout.LayoutParams(dp(30), dp(30)));

            TextView name = Ui.text(activity, p.name, 11.5f, 0xFF475569, 700, Gravity.CENTER);
            name.setSingleLine(true);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            np.topMargin = dp(4);
            col.addView(name, np);

            TextView score = Ui.text(activity, String.valueOf(p.score), 24, p.color, 900, Gravity.CENTER);
            col.addView(score);

            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            cp.setMarginStart(dp(i == 0 ? 0 : 5));
            cp.setMarginEnd(dp(i == 0 ? 5 : 0));
            resultRow.addView(col, cp);
        }

        TextView again = Ui.text(activity, "إعادة اللعب الآن", 15, 0xFFFFFFFF, 900, Gravity.CENTER);
        again.setPadding(0, dp(14), 0, dp(14));
        again.setBackground(Ui.round(Ui.EMERALD, 18, activity));
        again.setClickable(true);
        again.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sound.uiClick();
                replay();
            }
        });
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.topMargin = dp(16);
        cardBox.addView(again, ap);

        TextView menu = Ui.text(activity, "القائمة الرئيسية", 13.5f, 0xFF334155, 800, Gravity.CENTER);
        menu.setPadding(0, dp(12), 0, dp(12));
        menu.setBackground(Ui.round(Ui.SURFACE, 18, Ui.BORDER, 1.5f, activity));
        menu.setClickable(true);
        menu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sound.uiClick();
                goHome();
            }
        });
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.topMargin = dp(8);
        cardBox.addView(menu, mp);

        cardBox.setScaleX(0.9f);
        cardBox.setScaleY(0.9f);
        cardBox.setAlpha(0f);
        cardBox.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260).start();
        dim.setAlpha(0f);
        dim.animate().alpha(1f).setDuration(200).start();
    }

    private void replay() {
        handler.removeCallbacks(aiTask);
        finished = false;
        engine.newRound();
        if (overlay != null) {
            root.removeView(overlay);
            overlay = null;
        }
        board.resetAnimations();
        updateHud();
        if (engine.players[engine.current].bot) scheduleAi();
    }

    private void goHome() {
        dispose();
        listener.onHome();
    }

    public void dispose() {
        handler.removeCallbacks(aiTask);
        if (board != null) board.resetAnimations();
    }

    public BoardView boardView() {
        return board;
    }
}
