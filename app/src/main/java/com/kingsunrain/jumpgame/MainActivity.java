package com.kingsunrain.jumpgame;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

public class MainActivity extends Activity {
    private GameView gameView;
    private TextView scoreText;
    private TextView bestScoreText;
    private TextView hintText;
    private View gameOverLayout;
    private SharedPreferences prefs;
    private static final String PREFS_NAME = "JumpGamePrefs";
    private static final String BEST_SCORE_KEY = "best_score";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        
        gameView = findViewById(R.id.game_view);
        scoreText = findViewById(R.id.score_text);
        bestScoreText = findViewById(R.id.best_score_text);
        hintText = findViewById(R.id.hint_text);
        gameOverLayout = findViewById(R.id.game_over_layout);

        findViewById(R.id.restart_button).setOnClickListener(v -> restartGame());

        gameView.setGameCallback(new GameView.GameCallback() {
            @Override
            public void onScoreChanged(int score) {
                runOnUiThread(() -> {
                    scoreText.setText(getString(R.string.score, score));
                    hintText.setVisibility(score > 0 ? View.GONE : View.VISIBLE);
                });
            }

            @Override
            public void onGameOver(int finalScore) {
                runOnUiThread(() -> {
                    int bestScore = prefs.getInt(BEST_SCORE_KEY, 0);
                    if (finalScore > bestScore) {
                        bestScore = finalScore;
                        prefs.edit().putInt(BEST_SCORE_KEY, bestScore).apply();
                    }
                    bestScoreText.setText(getString(R.string.best_score, bestScore));
                    gameOverLayout.setVisibility(View.VISIBLE);
                });
            }
        });

        updateBestScore();
    }

    private void updateBestScore() {
        int bestScore = prefs.getInt(BEST_SCORE_KEY, 0);
        bestScoreText.setText(getString(R.string.best_score, bestScore));
    }

    private void restartGame() {
        gameOverLayout.setVisibility(View.GONE);
        scoreText.setText(getString(R.string.score, 0));
        hintText.setVisibility(View.VISIBLE);
        gameView.resetGame();
    }

    @Override
    protected void onPause() {
        super.onPause();
        gameView.pauseGame();
    }

    @Override
    protected void onResume() {
        super.onResume();
        gameView.resumeGame();
    }
}
