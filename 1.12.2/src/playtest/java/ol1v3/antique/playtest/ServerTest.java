package ol1v3.antique.playtest;

/** What is checked on a dedicated server: no client classes here. */
final class ServerTest {
    static void server(Playtest t) {
        // clientSideOnly: Forge leaves the mod out on a server, which must start all the same
        t.step("server runs without the mod's client code", () -> null);
    }
}
