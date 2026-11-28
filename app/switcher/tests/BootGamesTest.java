import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Host-side state-machine checks; rendering and Linux touch need a device. */
public class BootGamesTest {
    private static int state(BootGames g) throws Exception {
        Field f = BootGames.class.getDeclaredField("screen"); f.setAccessible(true); return f.getInt(g);
    }
    private static void tap(BootGames g, float x, float y) throws Exception {
        Method m = BootGames.class.getDeclaredMethod("touch", float.class, float.class, float.class, float.class);
        m.setAccessible(true); m.invoke(g, x, y, x, y);
    }
    private static void expect(BootGames g, int expected) throws Exception {
        if (state(g) != expected) throw new AssertionError("expected " + expected + ", got " + state(g));
    }
    public static void main(String[] args) throws Exception {
        BootGames g = new BootGames(); expect(g, 0); tap(g, .5f, .72f); expect(g, 1);
        tap(g, .5f, .38f); expect(g, 2); tap(g, .1f, .08f); expect(g, 1);
        tap(g, .5f, .59f); expect(g, 3); tap(g, .5f, .55f); expect(g, 3);
        tap(g, .1f, .08f); expect(g, 1); tap(g, .1f, .08f); expect(g, 0);
        System.out.println("Boot game menu and controls: OK");
    }
}
