package com.example.jumpgame;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    private SurfaceHolder holder;
    private Thread gameThread;
    private volatile boolean isRunning = false;
    private volatile boolean isGameOver = false;
    private volatile boolean showHint = true;  // 显示游戏提示
    private int score = 0;

    // 游戏对象
    private Player player;
    private final List<Platform> platforms = new ArrayList<>();
    private final Random random = new Random();

    // 屏幕尺寸
    private int screenWidth = 1;
    private int screenHeight = 1;

    // 触摸控制
    private boolean isCharging = false;
    private long chargeStartTime;
    private static final float MAX_CHARGE_TIME = 1000f;

    // 画笔（在 init 中初始化，避免每次 draw 创建）
    private final Paint playerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint platformPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gameOverPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chargePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chargeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // 游戏回调
    private GameCallback callback;

    public interface GameCallback {
        void onScoreChanged(int score);
        void onGameOver(int finalScore);
    }

    public GameView(Context context) {
        super(context);
        init();
    }

    public GameView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        holder = getHolder();
        holder.addCallback(this);

        playerPaint.setColor(Color.parseColor("#FF6B6B"));

        platformPaint.setColor(Color.parseColor("#4ECDC4"));

        scorePaint.setColor(Color.WHITE);
        scorePaint.setTextSize(48);

        gameOverPaint.setColor(Color.WHITE);
        gameOverPaint.setTextSize(64);
        gameOverPaint.setTextAlign(Paint.Align.CENTER);

        chargePaint.setColor(Color.parseColor("#FFD93D"));

        chargeBgPaint.setColor(Color.parseColor("#555555"));

        // 提示文字样式
        hintPaint.setColor(Color.WHITE);
        hintPaint.setTextSize(36);
        hintPaint.setTextAlign(Paint.Align.CENTER);

        // 提示背景
        hintBgPaint.setColor(Color.parseColor("#80000000"));
    }

    public void setCallback(GameCallback callback) {
        this.callback = callback;
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        screenWidth = getWidth();
        screenHeight = getHeight();
        initGame();
        startGame();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        screenWidth = width;
        screenHeight = height;
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        stopGame();
    }

    private void initGame() {
        score = 0;
        isGameOver = false;
        showHint = true;

        player = new Player(screenWidth / 2f - 20f, screenHeight - 200f);

        platforms.clear();

        // 起始平台（宽一些，方便站上去）
        platforms.add(new Platform(screenWidth / 2f - 80f, screenHeight - 100f, 160f, 30f));

        // 生成更多平台
        for (int i = 0; i < 10; i++) {
            generatePlatform();
        }
    }

    private void generatePlatform() {
        Platform lastPlatform = platforms.get(platforms.size() - 1);

        float distance = 80 + random.nextFloat() * 150;
        float direction = random.nextBoolean() ? 1 : -1;
        float newX = lastPlatform.x + lastPlatform.width / 2f + direction * distance - 60f;

        // 确保在屏幕范围内
        newX = Math.max(10, Math.min(screenWidth - 130f, newX));

        float newY = lastPlatform.y - 90 - random.nextFloat() * 60;

        platforms.add(new Platform(newX, newY, 120f, 25f));
    }

    public void startGame() {
        if (isRunning) return;
        isRunning = true;
        gameThread = new Thread(this);
        gameThread.start();
    }

    public void stopGame() {
        isRunning = false;
    }

    public void restartGame() {
        isGameOver = false;
        initGame();
    }

    @Override
    public void run() {
        while (isRunning) {
            if (!holder.getSurface().isValid()) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    break;
                }
                continue;
            }

            long startTime = System.currentTimeMillis();

            update();

            Canvas canvas = null;
            try {
                canvas = holder.lockCanvas();
                if (canvas != null) {
                    draw(canvas);
                }
            } catch (Exception e) {
                break;
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas);
                    } catch (Exception e) {
                        break;
                    }
                }
            }

            long endTime = System.currentTimeMillis();
            long deltaTime = endTime - startTime;

            if (deltaTime < 16) {
                try {
                    Thread.sleep(16 - deltaTime);
                } catch (InterruptedException e) {
                    break;
                }
            }
        }
    }

    private void update() {
        if (isGameOver) return;

        player.update();

        // 检查平台碰撞
        for (int i = 0; i < platforms.size(); i++) {
            Platform platform = platforms.get(i);
            if (player.checkPlatformCollision(platform)) {
                if (player.velocityY > 0) {
                    player.land(platform.y);

                    if (i > score) {
                        score = i;
                        if (callback != null) {
                            callback.onScoreChanged(score);
                        }
                    }
                }
                break;
            }
        }

        // 检查是否掉落
        if (player.y > screenHeight + 100) {
            gameOver();
        }

        // 移除屏幕下方很远的平台并生成新平台
        while (platforms.size() > 0 && platforms.get(0).y > screenHeight + 200) {
            platforms.remove(0);
            generatePlatform();
        }

        // 蓄力
        if (isCharging && !player.isJumping) {
            long currentTime = System.currentTimeMillis();
            float chargeTime = currentTime - chargeStartTime;
            player.chargePower = Math.min(chargeTime / MAX_CHARGE_TIME, 1.0f);
        }
    }

    public void draw(Canvas canvas) {
        // 背景
        canvas.drawColor(Color.parseColor("#2C3E50"));

        // 平台
        for (Platform platform : platforms) {
            if (platform.y > screenHeight + 50 || platform.y + platform.height < -50) continue;
            canvas.drawRoundRect(platform.getRect(), 8, 8, platformPaint);
        }

        // 玩家
        if (player.y > -100 && player.y < screenHeight + 100) {
            canvas.drawCircle(player.x + player.width / 2f, player.y + player.height / 2f,
                    player.width / 2f, playerPaint);

            // 蓄力条背景
            if (isCharging && !player.isJumping) {
                float barX = player.x - 10;
                float barY = player.y - 18;
                float barMaxWidth = player.width + 20;
                canvas.drawRoundRect(new RectF(barX, barY, barX + barMaxWidth, barY + 8), 4, 4, chargeBgPaint);
                canvas.drawRoundRect(new RectF(barX, barY, barX + barMaxWidth * player.chargePower, barY + 8), 4, 4, chargePaint);
            }
        }

        // 分数
        canvas.drawText("Score: " + score, 30, 70, scorePaint);

        // 游戏提示（首次显示）
        if (showHint && !isGameOver) {
            drawHint(canvas);
        }

        // 游戏结束
        if (isGameOver) {
            canvas.drawText("Game Over!", screenWidth / 2f, screenHeight / 2f - 20, gameOverPaint);
            scorePaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Score: " + score, screenWidth / 2f, screenHeight / 2f + 50, scorePaint);
            canvas.drawText("Touch to restart", screenWidth / 2f, screenHeight / 2f + 110, scorePaint);
            scorePaint.setTextAlign(Paint.Align.LEFT);
        }
    }

    private void drawHint(Canvas canvas) {
        // 提示背景框
        float hintX = screenWidth / 2f;
        float hintY = screenHeight / 2f + 180;
        float boxWidth = 450;
        float boxHeight = 100;
        RectF hintRect = new RectF(hintX - boxWidth/2, hintY - 30, hintX + boxWidth/2, hintY + boxHeight - 30);
        canvas.drawRoundRect(hintRect, 15, 15, hintBgPaint);

        // 提示文字
        hintPaint.setTextSize(32);
        canvas.drawText("按住蓄力，松开跳跃", hintX, hintY + 10, hintPaint);
        hintPaint.setTextSize(26);
        hintPaint.setColor(Color.parseColor("#AAAAAA"));
        canvas.drawText("蓄力越久，跳得越高", hintX, hintY + 45, hintPaint);
        hintPaint.setColor(Color.WHITE);
    }

    private void gameOver() {
        isGameOver = true;
        if (callback != null) {
            callback.onGameOver(score);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            if (isGameOver) {
                restartGame();
                return true;
            }
            // 首次触摸隐藏提示
            if (showHint) {
                showHint = false;
            }
            if (player != null && !player.isJumping) {
                isCharging = true;
                chargeStartTime = System.currentTimeMillis();
                player.chargePower = 0;
            }
            return true;
        } else if (action == MotionEvent.ACTION_UP) {
            if (isCharging && player != null && !player.isJumping) {
                isCharging = false;
                player.jump(player.chargePower);
                player.chargePower = 0;
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    // ========== 玩家类 ==========
    private class Player {
        float x, y;
        float width = 40f, height = 40f;
        float velocityX = 0f, velocityY = 0f;
        float gravity = 0.5f;
        float jumpPower = 14f;
        boolean isJumping = false;
        float chargePower = 0f;

        Player(float x, float y) {
            this.x = x;
            this.y = y;
        }

        void update() {
            velocityY += gravity;
            y += velocityY;
            x += velocityX;

            // 边界检查
            if (x < 0) { x = 0; velocityX = 0; }
            if (x + width > screenWidth) { x = screenWidth - width; velocityX = 0; }

            // 摩擦力
            velocityX *= 0.98f;
        }

        void jump(float power) {
            if (power < 0.05f) power = 0.05f;
            velocityY = -jumpPower * (0.4f + power * 0.6f);
            isJumping = true;
        }

        void land(float platformY) {
            y = platformY - height;
            velocityY = 0;
            isJumping = false;
        }

        boolean checkPlatformCollision(Platform platform) {
            return x + width > platform.x &&
                   x < platform.x + platform.width &&
                   y + height >= platform.y &&
                   y + height <= platform.y + platform.height + velocityY + 2 &&
                   velocityY >= 0;
        }
    }

    // ========== 平台类 ==========
    private class Platform {
        float x, y;
        float width, height;

        Platform(float x, float y, float width, float height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        RectF getRect() {
            return new RectF(x, y, x + width, y + height);
        }
    }
}
