import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Process;
import android.view.Surface;
import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;

/** Root-only, framework-independent handoff layer. No ActivityManager or app permissions. */
public final class OneOSBootStatus {
    private static Object call(Object o, String name, Class<?>[] types, Object... args) throws Exception {
        return o.getClass().getMethod(name, types).invoke(o, args);
    }
    private static String read(File dir, String name, String fallback) {
        try { return new String(Files.readAllBytes(new File(dir, name).toPath()), "UTF-8").trim(); }
        catch (Exception e) { return fallback; }
    }
    public static void main(String[] args) {
        try { run(args); } catch (Throwable failure) { failure.printStackTrace(System.err); }
    }
    private static void run(String[] args) throws Exception {
        if (args.length < 2 || args.length > 3 || Process.myUid() != 0) throw new IllegalArgumentException("root and a status directory required");
        long started = android.os.SystemClock.elapsedRealtime();
        boolean published = false;
        File dir = new File(args[0]);
        String generation = args[1];
        if (!generation.equals(read(dir, "generation", ""))) { System.err.println("Retired handoff generation " + generation); return; }
        System.err.println("Starting OneOS handoff " + generation + " in " + dir);
        Class<?> sc = Class.forName("android.view.SurfaceControl");
        Object builder = Class.forName("android.view.SurfaceControl$Builder").getConstructor().newInstance();
        call(builder, "setName", new Class<?>[]{String.class}, "OneOS handoff status");
        call(builder, "setBLASTLayer", new Class<?>[]{});
        Object layer = call(builder, "build", new Class<?>[]{});
        System.err.println("Handoff layer created");
        Object transaction = Class.forName("android.view.SurfaceControl$Transaction").getConstructor().newInstance();
        call(transaction, "setLayer", new Class<?>[]{sc, int.class}, layer, 2_000_000_000);
        call(transaction, "setLayerStack", new Class<?>[]{sc, int.class}, layer, 0);
        call(transaction, "show", new Class<?>[]{sc}, layer);
        // SurfaceFlinger's Skia RenderEngine (Android 16) treats an RGBA_8888 layer whose alpha is exactly
        // 1.0 as opaque, converts it to RGB_888x and then cannot wrap its GL_RGBA8 texture; it aborts and the
        // panel goes black at the handoff (the Tab S8+, 2026-11-28). setOpaque(false) alone does not keep it
        // out of that path here, so the alpha is a hair under 1: premultiplied composition, no conversion,
        // and the boot screen is 0.1% dimmer at worst.
        call(transaction, "setOpaque", new Class<?>[]{sc, boolean.class}, layer, false);
        call(transaction, "setAlpha", new Class<?>[]{sc, float.class}, layer, 0.999f);
        call(transaction, "apply", new Class<?>[]{});
        System.err.println("Handoff transaction applied");
        int[] size = dimensions();
        System.err.println("Handoff size " + size[0] + "x" + size[1]);
        Class<?> blast = Class.forName("android.graphics.BLASTBufferQueue");
        Object queue;
        try {
            queue = blast.getConstructor(String.class, sc, int.class, int.class, int.class)
                .newInstance("OneOS handoff buffers", layer, size[0], size[1], 1);
        } catch (NoSuchMethodException changed) {
            queue = blast.getConstructor(String.class, boolean.class).newInstance("OneOS handoff buffers", false);
            call(queue, "update", new Class<?>[]{sc, int.class, int.class, int.class}, layer, size[0], size[1], 1);
        }
        System.err.println("Handoff queue created");
        Surface surface = (Surface) call(queue, "createSurface", new Class<?>[]{});
        Bitmap icon = BitmapFactory.decodeFile(new File(dir, "icon.png").getPath());
        if (icon == null) throw new IllegalStateException("OneOS icon missing");
        Typeface.class.getMethod("loadPreinstalledSystemFontMap").invoke(null);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        // Only the logo: no game, no buttons, no title, no status line. The third argument is still the
        // layer's upper bound in seconds (boot_status.sh "ios").
        // The third argument (iOS 27, boot_status.sh "ios"): this layer's upper bound in seconds.
        long bound = 600;
        if (args.length == 3) try { bound = Math.max(10, Math.min(7200, Long.parseLong(args[2]))); } catch (NumberFormatException plain) { }
        long deadline = android.os.SystemClock.elapsedRealtime() + bound * 1000;
        try {
            while (generation.equals(read(dir, "generation", "")) && !new File(dir, "stop").exists() && android.os.SystemClock.elapsedRealtime() < deadline) {
                // iOS 27: OneiOS's display helper sets the display's projection to the panel's active mode when it
                // connects (the switch then leaves a "native" file here). The layer space is that mode's pixels
                // from then on, not the logical size One UI's display manager last gave.
                int[] current = null;
                if (new File(dir, "native").exists()) try { current = mode(); } catch (Exception unreadable) { }
                if (current == null) current = dimensions();
                if (current[0] != size[0] || current[1] != size[1]) {
                    size = current;
                    call(queue, "update", new Class<?>[]{sc, int.class, int.class, int.class}, layer, size[0], size[1], 1);
                }
                Canvas canvas = surface.lockCanvas(null);
                try {
                    canvas.drawColor(Color.rgb(1, 1, 2));
                    // The logo alone, centred: no title, no status, no hint and no game. The way back is the
                    // session's own (the return watcher and oneios_return.sh), not a control on this layer.
                    boolean wide = size[0] > size[1];
                    float unit = Math.min(size[0] / (wide ? 1230f : 412f), size[1] / 928f);
                    float edge = 180 * unit;
                    canvas.drawBitmap(icon, null, new RectF((size[0]-edge)/2, (size[1]-edge)/2, (size[0]+edge)/2, (size[1]+edge)/2), paint);
                } finally { surface.unlockCanvasAndPost(canvas); }
                // Readiness is published only after posting a real frame.
                if (!generation.equals(read(dir, "generation", ""))) break;
                File ready = new File(dir, "ready." + Process.myPid());
                try (FileWriter out = new FileWriter(ready)) { out.write(Process.myPid() + " " + generation + "\n"); }
                if (!ready.renameTo(new File(dir, "ready"))) throw new IllegalStateException("Cannot publish live frame readiness");
                if (!published) {
                    System.err.println("First frame posted after " + (android.os.SystemClock.elapsedRealtime() - started) + " ms; pid " + Process.myPid());
                    published = true;
                }
                Thread.sleep(150);
            }
        } finally {
            // Stop the producer and drain its buffers. The layer itself is NOT removed: SurfaceFlinger (Android 16)
            // checks the layer of every buffer transaction in transactionReadyBufferCheck, a BLASTBufferQueue
            // transaction already sent can arrive after remove, and the null layer then aborts the compositor
            // (the Tab S8+, 2026-11-28). release()/destroy() stop new buffers; hiding the layer takes it off the
            // screen, and the process holds it (below) until the return kills it.
            try { surface.release(); } catch (Exception ignored) { }
            try { call(queue, "destroy", new Class<?>[]{}); } catch (Exception ignored) { }
            try {
                call(transaction, "setVisibility", new Class<?>[]{sc, boolean.class}, layer, false);
                call(transaction, "setAlpha", new Class<?>[]{sc, float.class}, layer, 0f);
                call(transaction, "apply", new Class<?>[]{});
            } catch (Exception ignored) { }
        }
        // The layer outlives the boot screen: a queued buffer transaction can still reach SurfaceFlinger after
        // this process would exit, and client death removes the layer just like remove does. The return's
        // bootui_end kills this process, after the session, when no boot buffer is left.
        while (layer != null) Thread.sleep(60000);
    }
    /** One centred line; a single word wider than the screen is shrunk for this line only. */
    private static void line(Canvas canvas, Paint p, String s, int width, float y, float unit) {
        float size = p.getTextSize();
        fit(p, s, width - 40*unit);
        canvas.drawText(s, width/2f, y, p);
        p.setTextSize(size);
    }
    /** Whole words to lines of at most width; what does not fit in max lines ends in an ellipsis. */
    private static java.util.List<String> wrap(Paint p, String s, float width, int max) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        String line = "";
        for (String word : s.split(" ")) {
            if (word.isEmpty()) continue;
            String next = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && p.measureText(next) > width) { out.add(line); line = word; }
            else line = next;
        }
        if (!line.isEmpty()) out.add(line);
        if (out.size() > max) {
            String last = out.get(max - 1) + "…";
            while (out.size() >= max) out.remove(out.size() - 1);
            out.add(last);
        }
        return out;
    }
    private static void fit(Paint p, String s, float width) {
        float measured = p.measureText(s);
        if (measured > width) p.setTextSize(p.getTextSize() * width / measured);
    }
    private static int[] dimensions() throws Exception {
        try {
            Class<?> dm = Class.forName("android.hardware.display.DisplayManagerGlobal");
            Object instance = dm.getMethod("getInstance").invoke(null);
            Object info = dm.getMethod("getDisplayInfo", int.class).invoke(instance, 0);
            return new int[]{info.getClass().getField("logicalWidth").getInt(info), info.getClass().getField("logicalHeight").getInt(info)};
        } catch (Exception unavailable) {
            int[] mode = mode();
            if (mode == null) throw unavailable;
            return mode;
        }
    }
    /** The first physical display's active mode, or null when it names none. */
    private static int[] mode() throws Exception {
        Class<?> sc = Class.forName("android.view.SurfaceControl");
        long[] ids = (long[])sc.getMethod("getPhysicalDisplayIds").invoke(null);
        Object info = sc.getMethod("getDynamicDisplayInfo", long.class).invoke(null, ids[0]);
        int active = info.getClass().getField("activeDisplayModeId").getInt(info);
        Object[] modes = (Object[])info.getClass().getField("supportedDisplayModes").get(info);
        for (Object mode : modes) if (mode.getClass().getField("id").getInt(mode) == active)
            return new int[]{mode.getClass().getField("width").getInt(mode), mode.getClass().getField("height").getInt(mode)};
        return null;
    }
}
