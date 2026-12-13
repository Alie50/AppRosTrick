package com.buddyapps.approstrick;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;

/** AppRosTrick — «النقاط والمربعات», a Dots &amp; Boxes game in Arabic. */
public class MainActivity extends Activity {

    private FrameLayout root;
    private final GameEngine engine = new GameEngine();
    private final SoundFx sound = new SoundFx();
    private GameScreen gameScreen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window w = getWindow();
        w.setStatusBarColor(Ui.BG);
        w.setNavigationBarColor(Ui.BG);
        if (Build.VERSION.SDK_INT >= 23) {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);

        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setContentView(root);

        engine.mode = GameEngine.MODE_PVP;
        engine.gridSize = 6;
        engine.gridType = GameEngine.TYPE_SQUARE;
        engine.build();
        engine.newRound();

        showSetup();
    }

    private void showSetup() {
        if (gameScreen != null) {
            gameScreen.dispose();
            gameScreen = null;
        }
        root.removeAllViews();
        SetupScreen setup = new SetupScreen(this, engine, sound, new SetupScreen.Listener() {
            @Override
            public void onStart() {
                showGame();
            }
        });
        root.addView(setup.build());
    }

    private void showGame() {
        root.removeAllViews();
        gameScreen = new GameScreen(this, engine, sound, new GameScreen.Listener() {
            @Override
            public void onHome() {
                showSetup();
            }
        });
        root.addView(gameScreen.build());
    }

    @Override
    public void onBackPressed() {
        if (gameScreen != null) {
            gameScreen.dispose();
            gameScreen = null;
            showSetup();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (gameScreen != null) gameScreen.dispose();
        super.onDestroy();
    }
}
