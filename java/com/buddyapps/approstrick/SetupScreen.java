package com.buddyapps.approstrick;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The setup screen: players, colours, mode, grid size and grid type. */
public class SetupScreen {

    public interface Listener {
        void onStart();
    }

    public static final String PRIVACY_URL = "https://alie50.github.io/privacy/";

    private static final int[] PALETTE = {
            0xFF3498DB, 0xFFE74C3C, 0xFF2ECC71,
            0xFFE67E22, 0xFF9B59B6, 0xFF1ABC9C
    };

    private final Activity activity;
    private final GameEngine engine;
    private final SoundFx sound;
    private final Listener listener;

    private int mode = GameEngine.MODE_PVP;
    private int size = 6;
    private int type = GameEngine.TYPE_SQUARE;
    private final int[] chosen = {0, 1};
    private final String[] saved = {"أحمد", "سارة"};

    private final EditText[] nameField = new EditText[2];
    private final TextView[] badge = new TextView[2];
    private final View[][] swatch = new View[2][6];
    private TextView[] modeButtons;
    private TextView[] sizeButtons;
    private TextView[] typeButtons;
    private TextView sizeHint;
    private LinearLayout guideBox;
    private TextView startButton;

    public SetupScreen(Activity activity, GameEngine engine, SoundFx sound, Listener listener) {
        this.activity = activity;
        this.engine = engine;
        this.sound = sound;
        this.listener = listener;
    }

    private float dp(float v) {
        return Ui.dp(activity, v);
    }

    public View build() {
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        page.setPadding(Ui.dpi(activity, 16), Ui.dpi(activity, 24), Ui.dpi(activity, 16), Ui.dpi(activity, 28));
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        scroll.addView(page, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView dice = Ui.text(activity, "🎲", 40, Ui.INK, 400, Gravity.CENTER);
        page.addView(dice);

        TextView title = Ui.text(activity, "النقاط والمربعات", 27, Ui.INK, 900, Gravity.CENTER);
        LinearLayout.LayoutParams tp = lp(-1, -2);
        tp.topMargin = Ui.dpi(activity, 6);
        page.addView(title, tp);

        TextView sub = Ui.text(activity, "لعبة ذكاء للاعبين", 13, Ui.MUTED, 500, Gravity.CENTER);
        LinearLayout.LayoutParams sp = lp(-1, -2);
        sp.topMargin = Ui.dpi(activity, 4);
        page.addView(sub, sp);

        page.addView(playerCard(0));
        page.addView(playerCard(1));

        addSection(page, "نوع اللعبة");
        modeButtons = new TextView[3];
        LinearLayout modeRow = row();
        String[] modeLabels = {"👥 لاعب ضد لاعب", "🖥️ ضد الكمبيوتر", "⚔️ AI ضد AI"};
        for (int i = 0; i < 3; i++) {
            modeButtons[i] = pill(modeLabels[i], 11f);
            final int m = i;
            modeButtons[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sound.uiClick();
                    setMode(m);
                }
            });
            modeRow.addView(modeButtons[i], cellLp(i == 0, i == 2));
        }
        page.addView(modeRow);

        addSection(page, "حجم الشبكة");
        sizeButtons = new TextView[3];
        LinearLayout sizeRow = row();
        final int[] sizes = {4, 6, 8};
        for (int i = 0; i < 3; i++) {
            sizeButtons[i] = pill(sizes[i] + "×" + sizes[i], 12f);
            final int s = sizes[i];
            sizeButtons[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sound.uiClick();
                    size = s;
                    refreshStyles();
                }
            });
            sizeRow.addView(sizeButtons[i], cellLp(i == 0, i == 2));
        }
        page.addView(sizeRow);

        sizeHint = Ui.text(activity, "", 11.5f, Ui.MUTED, 500, Gravity.RIGHT);
        LinearLayout.LayoutParams hp = lp(-1, -2);
        hp.topMargin = Ui.dpi(activity, 6);
        page.addView(sizeHint, hp);

        addSection(page, "نمط الشبكة");
        typeButtons = new TextView[2];
        LinearLayout typeRow = row();
        String[] typeLabels = {"⬜ مربعة (كلاسيكي)", "▲ مثلثية (مطور)"};
        for (int i = 0; i < 2; i++) {
            typeButtons[i] = pill(typeLabels[i], 11.5f);
            final int t = i;
            typeButtons[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sound.uiClick();
                    type = t;
                    refreshStyles();
                }
            });
            typeRow.addView(typeButtons[i], cellLp(i == 0, i == 1));
        }
        page.addView(typeRow);

        addSection(page, "دليل اللعب");
        guideBox = new LinearLayout(activity);
        guideBox.setOrientation(LinearLayout.VERTICAL);
        guideBox.setBackground(Ui.card(activity));
        guideBox.setPadding(Ui.dpi(activity, 14), Ui.dpi(activity, 12), Ui.dpi(activity, 14), Ui.dpi(activity, 12));
        page.addView(guideBox, lp(-1, -2));

        TextView start = Ui.text(activity, "ابدأ اللعبة 🚀", 17, 0xFFFFFFFF, 900, Gravity.CENTER);
        start.setPadding(0, Ui.dpi(activity, 15), 0, Ui.dpi(activity, 15));
        start.setBackground(Ui.round(Ui.EMERALD, 20, activity));
        start.setClickable(true);
        start.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startGame();
            }
        });
        LinearLayout.LayoutParams startLp = lp(-1, -2);
        startLp.topMargin = Ui.dpi(activity, 18);
        page.addView(start, startLp);
        this.startButton = start;

        TextView privacy = Ui.text(activity, "🔒 سياسة الخصوصية", 12, Ui.MUTED, 700, Gravity.CENTER);
        privacy.setPadding(0, Ui.dpi(activity, 12), 0, Ui.dpi(activity, 12));
        privacy.setClickable(true);
        privacy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sound.uiClick();
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    activity.startActivity(i);
                } catch (Throwable ignored) {
                }
            }
        });
        LinearLayout.LayoutParams pp = lp(-1, -2);
        pp.topMargin = Ui.dpi(activity, 6);
        page.addView(privacy, pp);

        restoreNames();
        refreshStyles();
        updateBadges();
        return scroll;
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(
                w < 0 ? ViewGroup.LayoutParams.MATCH_PARENT : w,
                h < 0 ? ViewGroup.LayoutParams.WRAP_CONTENT : h);
    }

    private LinearLayout.LayoutParams cellLp(boolean first, boolean last) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMarginStart(Ui.dpi(activity, first ? 0 : 4));
        p.setMarginEnd(Ui.dpi(activity, last ? 0 : 4));
        return p;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(activity);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setLayoutParams(lp(-1, -2));
        return r;
    }

    private TextView pill(String label, float textSp) {
        TextView t = Ui.text(activity, label, textSp, Ui.INK, 800, Gravity.CENTER);
        t.setPadding(0, Ui.dpi(activity, 11), 0, Ui.dpi(activity, 11));
        t.setBackground(Ui.round(0xFFFFFFFF, 16, Ui.BORDER, 1.5f, activity));
        t.setClickable(true);
        return t;
    }

    private void addSection(LinearLayout page, String title) {
        TextView t = Ui.sectionTitle(activity, title);
        LinearLayout.LayoutParams p = lp(-1, -2);
        p.topMargin = Ui.dpi(activity, 16);
        p.bottomMargin = Ui.dpi(activity, 7);
        page.addView(t, p);
    }

    private View playerCard(final int index) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.card(activity));
        int pad = Ui.dpi(activity, 14);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams cardLp = lp(-1, -2);
        cardLp.topMargin = Ui.dpi(activity, 12);
        card.setLayoutParams(cardLp);

        LinearLayout head = new LinearLayout(activity);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        badge[index] = Ui.text(activity, "1", 15, 0xFFFFFFFF, 900, Gravity.CENTER);
        badge[index].setBackground(Ui.circle(PALETTE[chosen[index]], activity));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(Ui.dpi(activity, 36), Ui.dpi(activity, 36));
        head.addView(badge[index], bp);

        EditText field = new EditText(activity);
        field.setText(saved[index]);
        field.setTextSize(16);
        field.setTypeface(Ui.font(activity, 800));
        field.setTextColor(Ui.INK);
        field.setHintTextColor(Ui.MUTED);
        field.setHint("اسم اللاعب");
        field.setSingleLine(true);
        field.setBackground(null);
        field.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        field.setTextDirection(View.TEXT_DIRECTION_RTL);
        field.setPadding(Ui.dpi(activity, 10), 0, Ui.dpi(activity, 4), 0);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        head.addView(field, fp);
        nameField[index] = field;

        TextView tag = Ui.text(activity, index == 0 ? "اللاعب الأول" : "اللاعب الثاني", 10.5f, Ui.MUTED, 500, Gravity.CENTER);
        head.addView(tag);

        card.addView(head);

        LinearLayout colors = new LinearLayout(activity);
        colors.setOrientation(LinearLayout.HORIZONTAL);
        colors.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        colors.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams colorsLp = lp(-1, -2);
        colorsLp.topMargin = Ui.dpi(activity, 10);
        card.addView(colors, colorsLp);

        for (int i = 0; i < PALETTE.length; i++) {
            final int colorIndex = i;
            View dot = new View(activity);
            LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(Ui.dpi(activity, 28), Ui.dpi(activity, 28));
            dp2.setMarginEnd(Ui.dpi(activity, 9));
            dot.setLayoutParams(dp2);
            dot.setBackground(Ui.circle(PALETTE[i], 0x00000000, 2.5f, activity));
            dot.setClickable(true);
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sound.uiClick();
                    chooseColor(index, colorIndex);
                }
            });
            swatch[index][i] = dot;
            colors.addView(dot);
        }
        return card;
    }

    private void chooseColor(int player, int colorIndex) {
        chosen[player] = colorIndex;
        int other = 1 - player;
        if (chosen[other] == colorIndex) {
            for (int k = 0; k < PALETTE.length; k++) {
                if (k != colorIndex) {
                    chosen[other] = k;
                    break;
                }
            }
        }
        refreshStyles();
    }

    private void setMode(int newMode) {
        saveNames();
        mode = newMode;
        restoreNames();
        updateBadges();
        refreshStyles();
    }

    private void saveNames() {
        for (int i = 0; i < 2; i++) {
            if (nameField[i] != null && nameField[i].isEnabled()) {
                String s = nameField[i].getText().toString().trim();
                if (!s.isEmpty()) saved[i] = s;
            }
        }
    }

    private void restoreNames() {
        String[] texts;
        boolean[] enabled;
        if (mode == GameEngine.MODE_PVP) {
            texts = new String[]{saved[0], saved[1]};
            enabled = new boolean[]{true, true};
        } else if (mode == GameEngine.MODE_PVC) {
            texts = new String[]{saved[0], "الكمبيوتر"};
            enabled = new boolean[]{true, false};
        } else {
            texts = new String[]{"الروبوت 1", "الروبوت 2"};
            enabled = new boolean[]{false, false};
        }
        for (int i = 0; i < 2; i++) {
            if (nameField[i] == null) continue;
            nameField[i].setText(texts[i]);
            nameField[i].setEnabled(enabled[i]);
            nameField[i].setAlpha(enabled[i] ? 1f : 0.75f);
        }
    }

    private void updateBadges() {
        String[] labels;
        if (mode == GameEngine.MODE_PVP) labels = new String[]{"1", "2"};
        else if (mode == GameEngine.MODE_PVC) labels = new String[]{"1", "🤖"};
        else labels = new String[]{"🤖", "🤖"};
        for (int i = 0; i < 2; i++) {
            if (badge[i] != null) badge[i].setText(labels[i]);
        }
    }

    private void refreshStyles() {
        // colours
        for (int p = 0; p < 2; p++) {
            if (badge[p] != null) {
                badge[p].setBackground(Ui.circle(PALETTE[chosen[p]], activity));
            }
            for (int i = 0; i < PALETTE.length; i++) {
                if (swatch[p][i] == null) continue;
                boolean on = chosen[p] == i;
                swatch[p][i].setBackground(Ui.circle(PALETTE[i], on ? Ui.INK : 0x00000000, on ? 3f : 2.5f, activity));
            }
        }
        // mode buttons
        if (modeButtons != null) {
            for (int i = 0; i < modeButtons.length; i++) styleChoice(modeButtons[i], mode == i);
        }
        // size buttons
        if (sizeButtons != null) {
            int[] sizes = {4, 6, 8};
            for (int i = 0; i < sizeButtons.length; i++) styleChoice(sizeButtons[i], size == sizes[i]);
        }
        // grid type buttons
        if (typeButtons != null) {
            for (int i = 0; i < typeButtons.length; i++) styleChoice(typeButtons[i], type == i);
        }
        updateGuide();
    }

    private void styleChoice(TextView t, boolean on) {
        t.setTextColor(on ? 0xFFFFFFFF : 0xFF334155);
        t.setTypeface(Ui.font(activity, on ? 900 : 700));
        t.setBackground(on
                ? Ui.round(Ui.EMERALD, 16, Ui.EMERALD_DARK, 1.5f, activity)
                : Ui.round(0xFFFFFFFF, 16, Ui.BORDER, 1.5f, activity));
    }

    private void updateGuide() {
        if (sizeHint != null) {
            int shapes = type == GameEngine.TYPE_SQUARE ? size * size : 2 * size * size;
            sizeHint.setText((type == GameEngine.TYPE_SQUARE ? "شبكة مربعة " : "شبكة مثلثية ")
                    + size + "×" + size + " = " + shapes
                    + (type == GameEngine.TYPE_SQUARE ? " مربعًا" : " مثلثًا"));
        }
        if (guideBox == null) return;
        guideBox.removeAllViews();
        if (type == GameEngine.TYPE_SQUARE) {
            addGuideLine("🎯", "ارسم خطًا بين نقطتين باللمس أو بالسحب.");
            addGuideLine("📦", "أغلق مربعًا لتحصل على نقطة وتلعب مرة أخرى.");
            addGuideLine("🏆", "من يغلق أكثر من المربعات يفوز بالمباراة.");
        } else {
            addGuideLine("▲", "المثلث: 3 خطوط = نقطة واحدة.");
            addGuideLine("💎", "المعين: مثلثان متجاوران = نقطتان.");
            addGuideLine("❄️", "السداسي الكامل: 6 مثلثات حول نقطة = 6 نقاط.");
        }
        TextView note = Ui.text(activity, "من يغلق شكلًا يحتفظ بدوره، ومن يغلق أكثر يفوز.", 11f, Ui.MUTED, 500, Gravity.RIGHT);
        LinearLayout.LayoutParams np = lp(-1, -2);
        np.topMargin = Ui.dpi(activity, 8);
        guideBox.addView(note, np);
    }

    private void addGuideLine(String icon, String text) {
        LinearLayout line = new LinearLayout(activity);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        line.setPadding(0, Ui.dpi(activity, 3), 0, Ui.dpi(activity, 3));

        TextView i = Ui.text(activity, icon, 14, Ui.INK, 400, Gravity.CENTER);
        line.addView(i, new LinearLayout.LayoutParams(Ui.dpi(activity, 26), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView t = Ui.text(activity, text, 12.5f, 0xFF334155, 600, Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        t.setLineSpacing(0, 1.15f);
        line.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        guideBox.addView(line);
    }

    private void startGame() {
        sound.uiClick();
        saveNames();
        engine.mode = mode;
        engine.gridType = type;
        engine.gridSize = size;

        String first = nameField[0].getText().toString().trim();
        if (first.isEmpty()) first = mode == GameEngine.MODE_CVC ? "الروبوت 1" : "أحمد";
        String second;
        if (mode == GameEngine.MODE_PVC) second = "الكمبيوتر";
        else if (mode == GameEngine.MODE_CVC) second = "الروبوت 2";
        else {
            second = nameField[1].getText().toString().trim();
            if (second.isEmpty()) second = "سارة";
        }

        engine.players[0].name = first;
        engine.players[1].name = second;
        engine.players[0].color = PALETTE[chosen[0]];
        engine.players[1].color = PALETTE[chosen[1]];
        engine.players[0].bot = mode == GameEngine.MODE_CVC;
        engine.players[1].bot = mode == GameEngine.MODE_PVC || mode == GameEngine.MODE_CVC;
        engine.players[0].score = 0;
        engine.players[1].score = 0;
        engine.build();
        engine.newRound();
        listener.onStart();
    }
}
