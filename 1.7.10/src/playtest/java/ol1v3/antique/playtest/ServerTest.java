package ol1v3.antique.playtest;

/** What is checked on a dedicated server: no client classes here. */
final class ServerTest {
    static void server(Playtest t) {
        // the mod loads but only listens for tooltips
        t.step("server runs without the mod's client code", () -> null);
    }
}
