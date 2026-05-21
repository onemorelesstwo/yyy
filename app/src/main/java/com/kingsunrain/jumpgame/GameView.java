package com.kingsunrain.jumpgame;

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
    private boolean isRunning = false;
    private boolean isPaused = false;

    // 游戏对象
    private Player player;
    private List<Platform> platforms;
    private Platform currentPlatform;
    private Platform targetPlatform;

    // 游戏状态
    private int score = 0;
    private boolean isCharging = false;
    private boolean isJumping = false;
    private float chargePower = 0;
    private static final float MAX_CHARGE = 100;
    private static final float CHARGE_RATE = 2;

    // 绘制工具
    private Paint paint;
    private Paint platformPaint;
    private Paint playerPaint;
    private Paint powerBarBgPaint;
    private Paint powerBarFillPaint;
    private Paint textPaint;

    // 随机数生成器
    private Random random;

    // 回调接口
    private GameCallback callback;

    // 相机偏移
    private float cameraY = 0;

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

    public GameView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        holder = getHolder();
        holder.addCallback(this);

        paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        platformPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        platformPaint.setColor(Color.parseColor("#8B4513"));

        playerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        playerPaint.setColor(Color.parseColor("#4CAF50"));

        powerBarBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        powerBarBgPaint.setColor(Color.parseColor("#E0E0E0"));

        powerBarFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        powerBarFillPaint.setColor(Color.parseColor("#FF5722"));

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.BLACK);
        textPaint.setTextSize(40);
        textPaint.setTextAlign(Paint.Align.CENTER);

        random = new Random();
        platforms = new ArrayList<>();
    }

    public void setGameCallback(GameCallback callback) {
        this.callback = callback;
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        if (player == null) {
            resetGame();
        }
        startGame();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        stopGame();
    }

    public void startGame() {
        isRunning = true;
        gameThread = new Thread(this);
        gameThread.start();
    }

    public void stopGame() {
        isRunning = false;
        try {
            if (gameThread != null) {
                gameThread.join();
            }
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    public void pauseGame() {
        isPaused = true;
    }

    public void resumeGame() {
        isPaused = false;
    }

    public void resetGame() {
        score = 0;
        cameraY = 0;
        isCharging = false;
        isJumping = false;
        chargePower = 0;

        platforms.clear();

        int screenWidth = getWidth() > 0 ? getWidth() : 1080;
        int screenHeight = getHeight() > 0 ? getHeight() : 1920;

        // 创建起始平台
        float startX = screenWidth / 2f - 60;
        float startY = screenHeight * 0.7f;
        currentPlatform = new Platform(startX, startY, 120, 40);
        platforms.add(currentPlatform);

        // 创建玩家
        player = new Player(startX + 60, startY - 30, 30);

        // 创建目标平台
        generateNextPlatform();

        if (callback != null) {
            callback.onScoreChanged(score);
        }
    }

    private void generateNextPlatform() {
        int screenWidth = getWidth() > 0 ? getWidth() : 1080;
        int screenHeight = getHeight() > 0 ? getHeight() : 1920;

        float minDistance = 150;
        float maxDistance = 350;
        float distance = minDistance + random.nextFloat() * (maxDistance - minDistance);

        float angle = random.nextFloat() * (float) Math.PI / 3 - (float) Math.PI / 6;

        float newX = currentPlatform.x + currentPlatform.width / 2 + distance * (float) Math.sin(angle) - 60;
        float newY = currentPlatform.y - distance * (float) Math.cos(angle);

        // 确保平台在屏幕范围内
        newX = Math.max(50, Math.min(screenWidth - 170, newX));

        float width = 100 + random.nextFloat() * 60;

        targetPlatform = new Platform(newX, newY, width, 40);
        platforms.add(targetPlatform);
    }

    @Override
    public void run() {
        while (isRunning) {
            if (!isPaused) {
                update();
                draw();
            }
            try {
                Thread.sleep(16); // ~60 FPS
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }

    private void update() {
        if (isCharging && !isJumping) {
            chargePower = Math.min(chargePower + CHARGE_RATE, MAX_CHARGE);
        }

        if (isJumping) {
            player.update();

            // 检查是否落在目标平台上
            if (player.vy > 0 && player.y + player.radius >= targetPlatform.y
                    && player.y + player.radius <= targetPlatform.y + targetPlatform.height + 10
                    && player.x + player.radius >= targetPlatform.x
                    && player.x - player.radius <= targetPlatform.x + targetPlatform.width) {
                // 成功着陆
                landOnPlatform();
            }

            // 检查是否掉落
            if (player.y > getHeight() + cameraY + 200) {
                gameOver();
            }
        }

        // 更新相机位置
        float targetCameraY = player.y - getHeight() * 0.6f;
        if (targetCameraY < cameraY) {
            cameraY = targetCameraY;
        }
    }

    private void landOnPlatform() {
        isJumping = false;
        player.vx = 0;
        player.vy = 0;
        player.y = targetPlatform.y - player.radius;

        score++;

        // 移除旧平台
        if (platforms.size() > 3) {
            platforms.remove(0);
        }

        currentPlatform = targetPlatform;
        generateNextPlatform();

        if (callback != null) {
            callback.onScoreChanged(score);
        }
    }

    private void gameOver() {
        isJumping = false;
        isCharging = false;
        if (callback != null) {
            callback.onGameOver(score);
        }
    }

    private void draw() {
        Canvas canvas = holder.lockCanvas();
        if (canvas == null) return;

        // 清空画布
        canvas.drawColor(Color.parseColor("#F5F5F5"));

        canvas.save();
        canvas.translate(0, -cameraY);

        // 绘制平台
        for (Platform platform : platforms) {
            canvas.drawRoundRect(
                    platform.x, platform.y,
                    platform.x + platform.width, platform.y + platform.height,
                    8, 8, platformPaint);
        }

        // 绘制玩家
        canvas.drawCircle(player.x, player.y, player.radius, playerPaint);

        canvas.restore();

        // 绘制蓄力条（在屏幕坐标系中）
        if (isCharging && !isJumping) {
            float barWidth = 200;
            float barHeight = 20;
            float barX = (getWidth() - barWidth) / 2;
            float barY = getHeight() * 0.85f;

            canvas.drawRoundRect(barX, barY, barX + barWidth, barY + barHeight, 10, 10, powerBarBgPaint);

            float fillWidth = barWidth * (chargePower / MAX_CHARGE);
            canvas.drawRoundRect(barX, barY, barX + fillWidth, barY + barHeight, 10, 10, powerBarFillPaint);
        }

        holder.unlockCanvasAndPost(canvas);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (isJumping) return true;

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                isCharging = true;
                chargePower = 0;
                return true;

            case MotionEvent.ACTION_UP:
                if (isCharging) {
                    jump();
                    isCharging = false;
                }
                return true;
        }
        return super.onTouchEvent(event);
    }

    private void jump() {
        if (targetPlatform == null) return;

        isJumping = true;

        // 计算跳跃方向
        float dx = targetPlatform.x + targetPlatform.width / 2 - player.x;
        float dy = targetPlatform.y - player.y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);

        // 根据蓄力计算跳跃力度
        float power = 8 + (chargePower / MAX_CHARGE) * 12;

        // 计算速度
        player.vx = (dx / distance) * power;
        player.vy = -power * 0.8f - Math.abs(dx / distance) * 3;
    }

    // 玩家类
    private static class Player {
        float x, y;
        float vx, vy;
        float radius;
        private static final float GRAVITY = 0.5f;

        Player(float x, float y, float radius) {
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.vx = 0;
            this.vy = 0;
        }

        void update() {
            x += vx;
            y += vy;
            vy += GRAVITY;
        }
    }

    // 平台类
    private static class Platform {
        float x, y;
        float width, height;

        Platform(float x, float y, float width, float height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }
}
