import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Games shown only on the temporary iOS handoff. Touch is observed, never grabbed. */
final class BootGames {
    private final Random random = new Random();
    private final ArrayDeque<Integer> snake = new ArrayDeque<>();
    private int screen = 0, direction = 1, nextDirection = 1, food, score;
    private float bird, velocity, pipe, gap;
    private long lastTick;
    private volatile boolean running = true;
    private volatile Process input;
    private int maxX = 1, maxY = 1;
    private float downX, downY;
    private boolean touching;
    private int width = 1, height = 1;

    void start() {
        Thread t = new Thread(this::readTouch, "OneiOS boot touch");
        t.setDaemon(true);
        t.start();
    }
    void stop() { running = false; Process p = input; if (p != null) p.destroy(); }

    private void readTouch() {
        try {
            Process list = new ProcessBuilder("/system/bin/getevent", "-lp").redirectErrorStream(true).start();
            String path = null, candidate = null; boolean direct = false; int x = 1, y = 1;
            Pattern max = Pattern.compile("max\\s+(\\d+)");
            try (BufferedReader in = new BufferedReader(new InputStreamReader(list.getInputStream()))) {
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.startsWith("add device ")) {
                        if (direct && x > 1 && y > 1) { path = candidate; break; }
                        int i = line.indexOf("/dev/input/event"); candidate = i < 0 ? null : line.substring(i).trim();
                        direct = false; x = y = 1;
                    } else if (line.contains("name:") && line.toLowerCase().contains("touchscreen")) direct = true;
                    else if (line.contains("ABS_MT_POSITION_X")) { Matcher m = max.matcher(line); if (m.find()) x = Integer.parseInt(m.group(1)); }
                    else if (line.contains("ABS_MT_POSITION_Y")) { Matcher m = max.matcher(line); if (m.find()) y = Integer.parseInt(m.group(1)); }
                }
            }
            list.destroy();
            if (path == null && direct && x > 1 && y > 1) path = candidate;
            if (path == null || !running) return;
            maxX = x; maxY = y;
            input = new ProcessBuilder("/system/bin/getevent", "-l", path).redirectErrorStream(true).start();
            int px = -1, py = -1; boolean pressed = false, released = false;
            try (BufferedReader in = new BufferedReader(new InputStreamReader(input.getInputStream()))) {
                String line;
                while (running && (line = in.readLine()) != null) {
                    String[] parts = line.trim().split("\\s+");
                    if (parts.length < 3) continue;
                    String type = parts[parts.length-2], val = parts[parts.length-1];
                    if (type.equals("ABS_MT_POSITION_X")) px = Integer.parseUnsignedInt(val, 16);
                    else if (type.equals("ABS_MT_POSITION_Y")) py = Integer.parseUnsignedInt(val, 16);
                    else if (type.equals("BTN_TOUCH")) { if (val.equals("DOWN")) pressed = true; else if (val.equals("UP")) released = true; }
                    else if (type.equals("SYN_REPORT") && px >= 0 && py >= 0) {
                        float nx = Math.max(0, Math.min(1, (float)px / maxX));
                        float ny = Math.max(0, Math.min(1, (float)py / maxY));
                        synchronized (this) {
                            if (width > height) { float old = nx; nx = ny; ny = 1 - old; }
                            if (pressed && !touching) { downX = nx; downY = ny; touching = true; }
                            if (released && touching) { touch(downX, downY, nx, ny); touching = false; }
                        }
                        pressed = released = false;
                    }
                }
            }
        } catch (Exception e) { System.err.println("Boot games touch unavailable: " + e); }
    }
    private void resetSnake() {
        snake.clear(); snake.add(5 * 12 + 5); snake.add(5 * 12 + 4); snake.add(5 * 12 + 3);
        direction = nextDirection = 1; score = 0; newFood(); lastTick = 0;
    }
    private void newFood() {
        for (int i=0; i<200; i++) { int p=random.nextInt(144); if (!snake.contains(p)) { food=p; return; } }
    }
    private void resetBird() { bird=.48f; velocity=0; pipe=1.05f; gap=.5f; score=0; lastTick=0; }
    private void touch(float x, float y, float endX, float endY) {
        if (screen == 0) { if (y > .58f && y < .82f) screen = 1; return; }
        if (y < .14f) { screen = screen == 1 ? 0 : 1; return; }
        if (screen == 1) { if (y > .28f && y < .48f) { screen=2; resetSnake(); } else if (y >= .48f && y < .70f) { screen=3; resetBird(); } return; }
        if (screen == 4) { screen=2; resetSnake(); return; }
        if (screen == 5) { screen=3; resetBird(); return; }
        if (screen == 3) { velocity=-.025f; return; }
        float dx=endX-x, dy=endY-y;
        if (Math.abs(dx)+Math.abs(dy)<.04f) { dx=x-.5f; dy=y-.55f; }
        int d = Math.abs(dx)>Math.abs(dy) ? (dx>0?1:3) : (dy>0?2:0);
        if ((d+2)%4 != direction) nextDirection=d;
    }
    synchronized void draw(Canvas c, Paint p, int w, int h, long now) {
        width=w; height=h;
        float u=Math.min(w,h), left=(w-u*.80f)/2, top=h*.24f, field=u*.80f;
        if (screen == 0) { button(c,p,"Games",w*.5f,h*.72f,u*.30f,u*.09f); return; }
        p.setColor(Color.rgb(8,10,18)); c.drawColor(Color.rgb(8,10,18));
        text(c,p,"‹ Back",w*.15f,h*.09f,u*.04f);
        if (screen == 1) {
            text(c,p,"Games",w*.5f,h*.24f,u*.065f);
            button(c,p,"Snake",w*.5f,h*.38f,u*.46f,u*.13f);
            button(c,p,"Flappy Bird",w*.5f,h*.59f,u*.46f,u*.13f); return;
        }
        if (screen == 2 && (lastTick==0 || now-lastTick>=180)) { lastTick=now; stepSnake(); }
        if (screen == 3 && (lastTick==0 || now-lastTick>=35)) { lastTick=now; stepBird(); }
        text(c,p,(screen==2||screen==4?"Snake":"Flappy Bird")+"  ·  "+score,w*.5f,h*.17f,u*.045f);
        p.setColor(Color.rgb(22,28,42)); c.drawRoundRect(new RectF(left,top,left+field,top+field),u*.02f,u*.02f,p);
        if (screen==2 || screen==4) {
            float cell=field/12; p.setColor(Color.rgb(255,105,107)); c.drawCircle(left+(food%12+.5f)*cell,top+(food/12+.5f)*cell,cell*.35f,p);
            p.setColor(Color.rgb(100,224,157)); for (int q:snake) c.drawRoundRect(new RectF(left+(q%12)*cell+2,top+(q/12)*cell+2,left+(q%12+1)*cell-2,top+(q/12+1)*cell-2),5,5,p);
            text(c,p,"Swipe to turn",w*.5f,top+field+u*.08f,u*.034f);
        } else {
            p.setColor(Color.rgb(100,224,157)); float px=left+pipe*field, gapY=top+gap*field, pw=field*.15f;
            c.drawRect(px,top,px+pw,gapY-field*.17f,p); c.drawRect(px,gapY+field*.17f,px+pw,top+field,p);
            p.setColor(Color.rgb(255,215,96)); c.drawCircle(left+field*.25f,top+bird*field,field*.045f,p);
            text(c,p,"Tap to fly",w*.5f,top+field+u*.08f,u*.034f);
        }
        if (screen==4 || screen==5) text(c,p,"Game over — tap to retry",w*.5f,top+field*.53f,u*.04f);
    }
    private void stepSnake() {
        direction=nextDirection; int head=snake.peekFirst(), x=head%12, y=head/12;
        if(direction==0)y--; if(direction==1)x++; if(direction==2)y++; if(direction==3)x--;
        int n=y*12+x;
        if(x<0||x>=12||y<0||y>=12||snake.contains(n)) { screen=4; return; }
        snake.addFirst(n); if(n==food) { score++; newFood(); } else snake.removeLast();
    }
    private void stepBird() {
        velocity=Math.min(.035f,velocity+.0015f); bird+=velocity; pipe-=.009f;
        if (pipe < -.16f) { pipe=1.02f; gap=.3f+random.nextFloat()*.4f; score++; }
        if (bird<0 || bird>1 || (pipe<.30f && pipe+.15f>.20f && Math.abs(bird-gap)>.13f)) screen=5;
    }
    private static void text(Canvas c, Paint p, String s, float x, float y, float size) {
        p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(size); c.drawText(s,x,y,p);
    }
    private static void button(Canvas c, Paint p, String s, float x, float y, float w, float h) {
        p.setColor(Color.rgb(62,99,185)); c.drawRoundRect(new RectF(x-w/2,y-h/2,x+w/2,y+h/2),h/2,h/2,p);
        text(c,p,s,x,y+h*.17f,h*.45f);
    }
}
