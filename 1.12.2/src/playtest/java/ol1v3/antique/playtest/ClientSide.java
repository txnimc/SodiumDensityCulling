package ol1v3.antique.playtest;

import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.util.MouseHelper;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.Display;

/** The client's half of {@link Playtest}: makes a flat creative world, runs the steps in it, closes the game. */
public final class ClientSide {
    private final Playtest playtest;
    private boolean asked, closing;
    private int settle = 60;

    ClientSide(Playtest playtest) {
        this.playtest = playtest;
        // out of the way: off the screen (-Dantique.show=true keeps it), and it never takes the mouse
        if (!Boolean.getBoolean("antique.show")) Display.setLocation(-4000, -4000);
    }

    @SubscribeEvent
    public void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || closing) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!asked) {
            if (!(mc.currentScreen instanceof GuiMainMenu)) return;
            asked = true;
            mc.mouseHelper = new MouseHelper() {
                @Override
                public void grabMouseCursor() {
                }

                @Override
                public void ungrabMouseCursor() {
                }

                @Override
                public void mouseXYChange() {
                    deltaX = deltaY = 0;
                }
            };
            mc.getSaveLoader().flushCache();
            mc.getSaveLoader().deleteWorldDirectory("playtest");
            mc.launchIntegratedServer("playtest", "playtest",
                new WorldSettings(0L, GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
            return;
        }
        if (mc.world == null || mc.player == null) return;
        if (settle > 0) {
            settle--;
            return;
        }
        if (playtest.tick()) {
            closing = true;
            mc.shutdown();
        }
    }

    static String screenshot(File folder, String name) {
        Minecraft mc = Minecraft.getMinecraft();
        ScreenShotHelper.saveScreenshot(folder, name + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        Playtest.check(new File(folder, "screenshots/" + name + ".png").isFile(), "no file was written");
        return null;
    }
}
