package ol1v3.antique.playtest;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.FutureTask;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Runs the checks of {@link ModTest} (client) or {@link ServerTest} (dedicated server) inside the game (./gradlew :version:runClient -Pplaytest), writes
 * playtest-client (or -server)/results.txt and screenshots into the run folder, and closes the game. A second mod, only there in playtest
 * runs and never in the release jar. The game is stopped after {@link #LIMIT_SECONDS} whatever happens.
 */
@Mod(modid = "antiqueplaytest", name = "Playtest", version = "1", acceptableRemoteVersions = "*")
public final class Playtest {
    private static final int LIMIT_SECONDS = 300;

    /** Returns a line for the results; throws to fail. */
    public interface Check {
        String run() throws Exception;
    }

    private static final class Step {
        final String name;
        final Check check;
        final boolean onServer;
        final int wait;

        Step(String name, Check check, boolean onServer, int wait) {
            this.name = name;
            this.check = check;
            this.onServer = onServer;
            this.wait = wait;
        }
    }

    private final File out = new File("playtest-" + System.getProperty("antique.playtest")).getAbsoluteFile();
    private final Deque<Step> steps = new ArrayDeque<Step>();
    private final Queue<FutureTask<String>> serverWork = new ConcurrentLinkedQueue<FutureTask<String>>();
    private final List<String> lines = new ArrayList<String>();
    private FutureTask<String> pending;
    private int waiting, failed;
    private boolean started, done;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        String side = System.getProperty("antique.playtest");
        if (side == null) return;
        out.mkdirs();
        Thread watchdog = new Thread("Playtest watchdog") {
            @Override
            public void run() {
                try {
                    Thread.sleep(LIMIT_SECONDS * 1000L);
                } catch (InterruptedException e) {
                    return;
                }
                System.err.println("[playtest] TIMEOUT, stopping the game");
                if (!done) finish("TIMEOUT after " + LIMIT_SECONDS + " s, at step " + (steps.isEmpty() ? "-" : steps.peek().name));
                Runtime.getRuntime().halt(3);
            }
        };
        watchdog.setDaemon(true);
        watchdog.start();
        MinecraftForge.EVENT_BUS.register(this);
        if (side.equals("client")) {
            MinecraftForge.EVENT_BUS.register(new ClientSide(this));
            ModTest.client(this);
        }
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        if (!"server".equals(System.getProperty("antique.playtest"))) return;
        ServerTest.server(this);
        started = true;
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        FutureTask<String> work;
        while ((work = serverWork.poll()) != null) work.run();
        if (started && !done && "server".equals(System.getProperty("antique.playtest"))) {
            tick();
            if (done) server().initiateShutdown();
        }
    }

    /** One step per tick. Returns true once everything has run and the results are written. */
    boolean tick() {
        if (done) return true;
        if (waiting > 0) {
            waiting--;
            return false;
        }
        Step step = steps.peek();
        if (step == null) {
            finish(null);
            return true;
        }
        try {
            String detail;
            if (step.onServer) {
                if (pending == null) {
                    pending = new FutureTask<String>(step.check::run);
                    serverWork.add(pending);
                }
                if (!pending.isDone()) return false;
                FutureTask<String> ready = pending;
                pending = null;
                detail = ready.get();
            } else {
                detail = step.check == null ? null : step.check.run();
            }
            if (step.check != null) line("ok    " + step.name + (detail == null || detail.isEmpty() ? "" : ": " + detail));
        } catch (Throwable t) {
            Throwable cause = t instanceof java.util.concurrent.ExecutionException ? t.getCause() : t;
            failed++;
            StringWriter trace = new StringWriter();
            if (!(cause instanceof Failure)) cause.printStackTrace(new PrintWriter(trace));
            line("FAIL  " + step.name + ": " + cause.getMessage() + "\n" + trace);
        }
        waiting = step.wait;
        steps.poll();
        return false;
    }

    private void line(String text) {
        System.out.println("[playtest] " + text);
        lines.add(text);
    }

    private synchronized void finish(String problem) {
        if (done) return;
        done = true;
        if (problem != null) {
            failed++;
            line("FAIL  " + problem);
        }
        line(failed == 0 ? "ALL PASSED" : failed + " FAILED");
        try (PrintWriter writer = new PrintWriter(new FileOutputStream(new File(out, "results.txt")))) {
            for (String line : lines) writer.println(line);
        } catch (java.io.IOException e) {
            e.printStackTrace();
        }
    }

    // --- for ModTest ---

    public static MinecraftServer server() {
        return FMLCommonHandler.instance().getMinecraftServerInstance();
    }

    private static final class Failure extends RuntimeException {
        Failure(String message) {
            super(message);
        }
    }

    public static void check(boolean ok, String message) {
        if (!ok) throw new Failure(message);
    }

    public static void same(Object expected, Object got, String what) {
        check(expected == null ? got == null : expected.equals(got), what + ": expected " + expected + ", got " + got);
    }

    /** On the client thread (or the server thread of a dedicated server). */
    public Playtest step(String name, Check check) {
        steps.add(new Step(name, check, false, 2));
        return this;
    }

    /** On the server thread of the single player world. */
    public Playtest onServer(String name, Check check) {
        steps.add(new Step(name, check, true, 5));
        return this;
    }

    public Playtest pause(int ticks) {
        steps.add(new Step("wait", null, false, ticks));
        return this;
    }

    public Playtest shot(final String name) {
        return step("screenshot " + name, () -> ClientSide.screenshot(out, name));
    }

    public Playtest modLoaded(final String id) {
        return step("mod " + id + " is loaded", () -> {
            check(Loader.isModLoaded(id), "not loaded");
            return Loader.instance().getIndexedModList().get(id).getVersion();
        });
    }
}
