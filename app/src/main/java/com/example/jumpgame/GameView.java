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
import android.view.VelocityTracker;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    private SurfaceHolder holder;
    private Thread gameThread;
    private boolean isRunning = false;
    private boolean isGameOver = false;
    private int score = 0;
    
    // 游戏对象
    private Player player;
    private List<Platform> platforms;
    private Random random;
    
    // 屏幕尺寸
    private int screenWidth;
    private int screenHeight;
    
    // 触摸控制
    private boolean isCharging = false;
    private float chargeStartTime;
    private float maxChargeTime = 1000; // 最大蓄力时间（毫秒）
    
    // 画笔
    private Paint playerPaint;
    private Paint platformPaint;
    private Paint scorePaint;
    private Paint gameOverPaint;
    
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
        
        random = new Random();
        platforms = new ArrayList<>();
        
        // 初始化画笔
        playerPaint = new Paint();
        playerPaint.setColor(Color.parseColor("#FF6B6B"));
        playerPaint.setAntiAlias(true);
        
        platformPaint = new Paint();
        platformPaint.setColor(Color.parseColor("#4ECDC4"));
        platformPaint.setAntiAlias(true);
        
        scorePaint = new Paint();
        scorePaint.setColor(Color.WHITE);
        scorePaint.setTextSize(60);
        scorePaint.setAntiAlias(true);
        
        gameOverPaint = new Paint();
        gameOverPaint.setColor(Color.WHITE);
        gameOverPaint.setTextSize(80);
        gameOverPaint.setAntiAlias(true);
        gameOverPaint.setTextAlign(Paint.Align.CENTER);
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
        
        // 创建玩家
        player = new Player(screenWidth / 2, screenHeight - 200);
        
        // 创建平台
        platforms.clear();
        
        // 起始平台
        platforms.add(new Platform(screenWidth / 2 - 60, screenHeight - 100, 120, 30));
        
        // 生成更多平台
        for (int i = 0; i < 8; i++) {
            generatePlatform();
        }
        
        if (callback != null) {
            callback.onScoreChanged(score);
        }
    }
    
    private void generatePlatform() {
        Platform lastPlatform = platforms.get(platforms.size() - 1);
        
        // 新平台的位置
        float minDistance = 80;
        float maxDistance = 200;
        float distance = minDistance + random.nextFloat() * (maxDistance - minDistance);
        
        float direction = random.nextBoolean() ? 1 : -1;
        float newX = lastPlatform.x + direction * distance;
        
        // 确保在屏幕范围内
        newX = Math.max(50, Math.min(screenWidth - 170, newX));
        
        float newY = lastPlatform.y - 100 - random.nextFloat() * 50;
        
        platforms.add(new Platform(newX, newY, 120, 30));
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
    
    public void restartGame() {
        stopGame();
        initGame();
        startGame();
    }
    
    @Override
    public void run() {
        while (isRunning) {
            long startTime = System.currentTimeMillis();
            
            update();
            draw();
            
            long endTime = System.currentTimeMillis();
            long deltaTime = endTime - startTime;
            
            // 控制帧率约60fps
            if (deltaTime < 16) {
                try {
                    Thread.sleep(16 - deltaTime);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        }
    }
    
    private void update() {
        if (isGameOver) return;
        
        // 更新玩家
        player.update();
        
        // 检查平台碰撞
        boolean onPlatform = false;
        for (Platform platform : platforms) {
            if (player.checkPlatformCollision(platform)) {
                onPlatform = true;
                if (player.velocityY > 0) {
                    player.land(platform.y);
                    
                    // 计分
                    int platformIndex = platforms.indexOf(platform);
                    if (platformIndex > score) {
                        score = platformIndex;
                        if (callback != null) {
                            callback.onScoreChanged(score);
                        }
                    }
                }
            }
        }
        
        // 检查是否掉落
        if (player.y > screenHeight) {
            gameOver();
        }
        
        // 移除屏幕外的平台并生成新平台
        if (platforms.size() > 0 && platforms.get(0).y > screenHeight + 100) {
            platforms.remove(0);
            generatePlatform();
        }
        
        // 蓄力跳跃
        if (isCharging && !player.isJumping) {
            long currentTime = System.currentTimeMillis();
            float chargeTime = currentTime - chargeStartTime;
            float chargeRatio = Math.min(chargeTime / maxChargeTime, 1.0f);
            player.chargePower = chargeRatio;
        }
    }
    
    private void draw() {
        Canvas canvas = holder.lockCanvas();
        if (canvas == null) return;
        
        // 绘制背景
        canvas.drawColor(Color.parseColor("#2C3E50"));
        
        // 绘制平台
        for (Platform platform : platforms) {
            canvas.drawRoundRect(platform.getRect(), 10, 10, platformPaint);
        }
        
        // 绘制玩家
        canvas.drawCircle(player.x + player.width / 2, player.y + player.height / 2, 
                         player.width / 2, playerPaint);
        
        // 绘制蓄力条
        if (isCharging && !player.isJumping) {
            Paint chargePaint = new Paint();
            chargePaint.setColor(Color.YELLOW);
            float barWidth = 100 * player.chargePower;
            canvas.drawRect(player.x, player.y - 20, player.x + barWidth, player.y - 10, chargePaint);
        }
        
        // 绘制分数
        canvas.drawText("Score: " + score, 30, 80, scorePaint);
        
        // 绘制游戏结束
        if (isGameOver) {
            canvas.drawText("Game Over!", screenWidth / 2, screenHeight / 2, gameOverPaint);
            canvas.drawText("Touch to restart", screenWidth / 2, screenHeight / 2 + 100, scorePaint);
        }
        
        holder.unlockCanvasAndPost(canvas);
    }
    
    private void gameOver() {
        isGameOver = true;
        if (callback != null) {
            callback.onGameOver(score);
        }
    }
    
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                if (isGameOver) {
                    restartGame();
                    return true;
                }
                if (!player.isJumping) {
                    isCharging = true;
                    chargeStartTime = System.currentTimeMillis();
                }
                return true;
                
            case MotionEvent.ACTION_UP:
                if (isCharging && !player.isJumping) {
                    isCharging = false;
                    player.jump(player.chargePower);
                    player.chargePower = 0;
                }
                return true;
        }
        return super.onTouchEvent(event);
    }
    
    // 玩家类
    private class Player {
        float x, y;
        float width = 40, height = 40;
        float velocityX, velocityY;
        float gravity = 0.6f;
        float jumpPower = 15;
        boolean isJumping = false;
        float chargePower = 0;
        
        Player(float x, float y) {
            this.x = x;
            this.y = y;
        }
        
        void update() {
            velocityY += gravity;
            x += velocityX;
            y += velocityY;
            
            // 边界检查
            if (x < 0) x = 0;
            if (x + width > screenWidth) x = screenWidth - width;
            
            // 摩擦力
            velocityX *= 0.98f;
        }
        
        void jump(float power) {
            velocityY = -jumpPower * (0.5f + power * 0.5f);
            isJumping = true;
        }
        
        void land(float platformY) {
            y = platformY - height;
            velocityY = 0;
            isJumping = false;
        }
        
        boolean checkPlatformCollision(Platform platform) {
            return x < platform.x + platform.width &&
                   x + width > platform.x &&
                   y + height > platform.y &&
                   y + height < platform.y + platform.height + 10 &&
                   velocityY >= 0;
        }
    }
    
    // 平台类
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
