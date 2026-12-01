package com.mhagent.neonpegps;

import android.app.Activity;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import java.util.*;

public class MainActivity extends Activity {
    // Game state
    private float ballX, ballY;
    private float ballVX, ballVY; // velocity
    private float pullStartX, pullStartY;
    private float pullEndX, pullEndY;
    private boolean isPulling = false;
    
    // Pegs (neon discs)
    private static final int NUM_PEGS = 20;
    private float[] pegX = new float[NUM_PEGS];
    private float[] pegY = new float[NUM_PEGS];
    private static final float PEG_RADIUS = 20f;
    
    // Game objects
    private int score = 0;
    private float targetX, targetY;
    private static final float TARGET_RADIUS = 30f;
    
    // Particles / effects
    private ArrayList<Particle> particles = new ArrayList<>();
    
    // Background gradient
    private Paint bgPaint = new Paint();
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // Set up fullscreen view
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        
        // Initialize background paint for gradient
        bgPaint.setShader(new Shader.LinearGradient(
            0, 0, getWidth(), getHeight(),
            new int[]{Color.BLACK, Color.DARK_GRAY, Color.BLUE},
            null, Shader.TileMode.CLAMP));
        
        // Initialize game
        initGame();
        
        // Set content view - we'll draw ourselves
        setContentView(new GameView(this));
    }
    
    private void initGame() {
        // Initialize ball at bottom center
        ballX = getWidth() / 2f;
        ballY = getHeight() - 100;
        ballVX = 0;
        ballVY = 0;
        
        // Initialize pegs in a randomized pattern
        Random rand = new Random();
        for (int i = 0; i < NUM_PEGS; i++) {
            pegX[i] = 100 + (i * (getWidth() - 200) / NUM_PEGS) + rand.nextFloat() * 50;
            pegY[i] = 100 + rand.nextFloat() * 200;
        }
        
        // Initialize gold target at top
        targetX = getWidth() / 2f;
        targetY = 100;
        score = 0;
        
        // Clear particles
        particles.clear();
    }
    
    class GameView extends View implements SurfaceHolder.Callback {
        private SurfaceHolder holder;
        private boolean running = false;
        private Thread gameThread;
        
        public GameView(Activity activity) {
            super(activity);
            holder = getHolder();
            holder.addCallback(this);
        }
        
        @Override
        public void surfaceCreated(SurfaceHolder holder) {
            running = true;
            gameThread = new Thread(new GameLoop());
            gameThread.start();
        }
        
        @Override
        public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            // Reinitialize game if needed
        }
        
        @Override
        public void surfaceDestroyed(SurfaceHolder holder) {
            running = false;
            boolean retry = true;
            while (retry) {
                try {
                    gameThread.join();
                    retry = false;
                } catch (InterruptedException e) {
                    // try again
                }
            }
        }
        
        class GameLoop implements Runnable {
            @Override
            public void run() {
                long frameStart, frameTime;
                while (running) {
                    frameStart = System.nanoTime();
                    
                    update();
                    draw();
                    
                    frameTime = (System.nanoTime() - frameStart) / 1000000;
                    try {
                        Thread.sleep(Math.max(1, 16 - frameTime));
                    } catch (InterruptedException e) {
                        running = false;
                    }
                }
            }
        }
        
        private void update() {
            if (!isPulling) {
                // Apply gravity
                ballVY += 0.5f; // gravity
                ballY += ballVY;
                ballX += ballVX;
                
                // Wall collision
                if (ballX < 20) {
                    ballX = 20;
                    ballVX = -ballVX * 0.8f; // damping
                }
                if (ballX > getWidth() - 20) {
                    ballX = getWidth() - 20;
                    ballVX = -ballVX * 0.8f;
                }
                
                // Peg collision
                for (int i = 0; i < NUM_PEGS; i++) {
                    float dx = ballX - pegX[i];
                    float dy = ballY - pegY[i];
                    float dist = (float) Math.sqrt(dx * dx + dy * dy);
                    if (dist < PEG_RADIUS) {
                        // Reflect ball
                        float nx = dx / dist;
                        float ny = dy / dist;
                        ballVX = ballVX - 2 * ballVX * nx * 0.9f;
                        ballVY = ballVY - 2 * ballVY * ny * 0.9f;
                        ballX = pegX[i] + nx * PEG_RADIUS; // prevent sticking
                        ballY = pegY[i] + ny * PEG_RADIUS;
                        
                        // Add particles
                        addParticles(pegX[i], pegY[i], Color.GREEN);
                        score += 10;
                    }
                }
                
                // Target collision
                float dx = ballX - targetX;
                float dy = ballY - targetY;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                if (dist < TARGET_RADIUS + PEG_RADIUS / 2) {
                    // Hit the gold target!
                    score += 100;
                    initGame(); // restart
                }
                
                // Ball fell off bottom - lose/start over
                if (ballY > getHeight() + 50) {
                    initGame();
                }
            }
        }
        
        private void draw() {
            if (!holder.getSurface().isValid()) {
                return;
            }
            
            Canvas canvas = holder.lockCanvas();
            
            // Draw background gradient
            canvas.drawRect(0, 0, getWidth(), getHeight(), bgPaint);
            
            // Draw stars (simple)
            Paint starPaint = new Paint();
            starPaint.setColor(Color.WHITE);
            for (int i = 0; i < 50; i++) {
                float sx = (float) (Math.random() * getWidth());
                float sy = (float) (Math.random() * getHeight() * 0.6);
                canvas.drawCircle(sx, sy, 1 + Math.random() * 2, starPaint);
            }
            
            // Draw pegs (neon discs)
            Paint pegPaint = new Paint();
            pegPaint.setColor(Color.argb(255, 0, 255, 255)); // Cyan neon
            pegPaint.setStyle(Paint.Style.FILL);
            pegPaint.setAntiAlias(true);
            for (int i = 0; i < NUM_PEGS; i++) {
                canvas.drawCircle(pegX[i], pegY[i], PEG_RADIUS, pegPaint);
            }
            
            // Draw gold target
            Paint targetPaint = new Paint();
            targetPaint.setColor(Color.YELLOW);
            targetPaint.setStyle(Paint.Style.FILL);
            targetPaint.setAntiAlias(true);
            canvas.drawCircle(targetX, targetY, TARGET_RADIUS, targetPaint);
            
            // Draw ball
            Paint ballPaint = new Paint();
            ballPaint.setColor(Color.WHITE);
            ballPaint.setStyle(Paint.Style.FILL);
            ballPaint.setAntiAlias(true);
            canvas.drawCircle(ballX, ballY, 15, ballPaint);
            
            // Draw particles
            Paint particlePaint = new Paint();
            particlePaint.setColor(Color.GREEN);
            particlePaint.setStyle(Paint.Style.FILL);
            for (Particle p : particles) {
                particlePaint.setAlpha(p.alpha);
                canvas.drawCircle(p.x, p.y, p.size, particlePaint);
            }
            
            // Draw UI
            Paint textPaint = new Paint();
            textPaint.setColor(Color.WHITE);
            textPaint.setTextSize(40);
            textPaint.setAntiAlias(true);
            canvas.drawText("Points: " + score, 20, 50, textPaint);
            canvas.drawText("Pull down to launch", 20, getHeight() - 20, textPaint);
            
            holder.unlockCanvasAndPost(canvas);
        }
        
        private void addParticles(float x, float y, int color) {
            Random rand = new Random();
            for (int i = 0; i < 10; i++) {
                particles.add(new Particle(
                    x + (rand.nextFloat() - 0.5f) * 50,
                    y + (rand.nextFloat() - 0.5f) * 50,
                    5 + rand.nextFloat() * 5,
                    color,
                    rand.nextFloat() * 3 + 1
                ));
            }
        }
        
        class Particle {
            float x, y;
            float size;
            int alpha;
            
            Particle(float x, float y, float size, int color, float duration) {
                this.x = x;
                this.y = y;
                this.size = size;
                // Fade out over time
                alpha = 255;
            }
        }
        
        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    isPulling = true;
                    pullStartX = event.getX();
                    pullStartY = event.getY();
                    ballVX = 0;
                    ballVY = 0;
                    break;
                case MotionEvent.ACTION_UP:
                    isPulling = false;
                    // Calculate launch velocity based on pull distance
                    float pullDistX = pullEndX - pullStartX;
                    float pullDistY = pullEndY - pullStartY;
                    
                    // Apply impulse - pull down launches up!
                    ballVX = pullDistX * 0.5f;
                    ballVY = pullDistY * 0.5f; // negative because pull down = positive Y upwards in screen coords
                    // Actually, since Y increases downward, pulling down gives positive VY
                    // We want to launch upward, so invert
                    ballVY = -ballVY;
                    
                    break;
                case MotionEvent.ACTION_MOVE:
                    pullEndX = event.getX();
                    pullEndY = event.getY();
                    break;
            }
            return true;
        }
    }
    
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Pass touch to the content view
        return false;
    }
}