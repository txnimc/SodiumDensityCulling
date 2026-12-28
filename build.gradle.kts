import java.time.Duration
import com.gtnewhorizons.retrofuturagradle.MinecraftExtension
import com.gtnewhorizons.retrofuturagradle.mcp.ReobfuscatedJar
import com.gtnewhorizons.retrofuturagradle.minecraft.RunMinecraftTask

// Forge 1.12.2 and 1.7.10 (RetroFuturaGradle). Each version is a project of its own: <version>/src.
//   ./gradlew build                                     release jars in <version>/build/libs (no classifier)
//   ./gradlew :1.12.2:runClient                         play
//   ./gradlew :1.12.2:runClient -Pplaytest              automated check in a flat world, then quits
//   ./gradlew :1.12.2:runServer -Pplaytest              dedicated server: starts, checks, stops
//   ./gradlew :1.12.2:runObfClient -Pplaytest           the same with the release jar in a real, obfuscated game
//   ./gradlew :1.12.2:runObfServer -Pplaytest
// Results: <run folder>/playtest-client (or -server)/results.txt and screenshots beside it.
plugins {
    java
    id("com.gtnewhorizons.retrofuturagradle") version "2.0.10" apply false
}

fun prop(name: String) = providers.gradleProperty(name).get()

subprojects {
    apply(plugin = "java-library")
    apply(plugin = "com.gtnewhorizons.retrofuturagradle")

    val mc = name
    val coremod = findProperty("coremod") as String?
    val playtest = rootProject.hasProperty("playtest")

    group = prop("mod.group")
    version = prop("mod.version")

    configure<BasePluginExtension> { archivesName.set("${prop("mod.id")}-forge-$mc") }

    configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(8))
            vendor.set(JvmVendorSpec.AZUL)
        }
    }

    configure<MinecraftExtension> {
        mcVersion.set(mc)
        username.set("Developer")
    }

    repositories { mavenCentral() }

    val main = the<SourceSetContainer>()["main"]
    val test = the<SourceSetContainer>()["test"]
    // code without Minecraft classes, the same for every version
    main.java.srcDir(rootProject.file("common/src/main/java"))
    test.java.srcDir(rootProject.file("common/src/test/java"))
    // checks that run inside the game: never part of the release jar
    val checks = the<SourceSetContainer>().create("playtest") {
        java.srcDir("src/playtest/java")
        compileClasspath += main.output + main.compileClasspath
        runtimeClasspath += main.output + main.runtimeClasspath
    }

    dependencies {
        "testImplementation"("org.junit.jupiter:junit-jupiter:5.13.4")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher:1.13.4")
    }

    tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }

    val meta = mapOf(
        "id" to prop("mod.id"), "name" to prop("mod.name"), "version" to prop("mod.version"), "mcversion" to mc,
        "author" to prop("mod.author"), "description" to prop("mod.description"), "homepage" to prop("mod.homepage"))
    tasks.named<ProcessResources>("processResources") {
        inputs.properties(meta)
        filesMatching("mcmod.info") { expand(meta) }
    }

    tasks.named<Jar>("jar") {
        from(rootProject.files(rootProject.fileTree(rootDir) { include("LICENSE*") }))
        if (coremod != null) manifest.attributes(
            "FMLCorePlugin" to coremod, "FMLCorePluginContainsFMLMod" to "true")
    }

    val playtestJar = tasks.register<Jar>("playtestJar") {
        from(checks.output)
        archiveClassifier.set("playtest-dev")
    }
    val reobfPlaytestJar = tasks.named<ReobfuscatedJar>("reobfPlaytestJar") {
        archiveClassifier.set("playtest")
        referenceClasspath.from(main.output)
    }

    // In a dev run the mod is on the class path, where FML does not read the manifest. Never in the obfuscated runs: the
    // name is looked up before the jar in mods/ is added, and the launcher remembers that it was not found.
    if (coremod != null) listOf("runClient", "runServer").forEach {
        tasks.named<RunMinecraftTask>(it) { systemProperty("fml.coreMods.load", coremod) }
    }

    if (playtest) {
        tasks.named<Copy>("prepareObfModsFolder") { from(reobfPlaytestJar) }
        listOf("runClient", "runServer").forEach { tasks.named<RunMinecraftTask>(it) { classpath(playtestJar) } }
        listOf("runClient" to "client", "runObfClient" to "client", "runServer" to "server", "runObfServer" to "server").forEach { (task, side) ->
            tasks.named<RunMinecraftTask>(task) {
                systemProperty("antique.playtest", side)
                maxHeapSize = "2G"
                // Gradle's own limit, should the game's watchdog fail
                timeout.set(Duration.ofMinutes(8))
                doFirst {
                    val dir = workingDir
                    dir.resolve("playtest-$side").deleteRecursively()
                    dir.mkdirs()
                    if (side == "server") {
                        dir.resolve("world").deleteRecursively()
                        dir.resolve("eula.txt").writeText("eula=true\n")
                        dir.resolve("server.properties").writeText(
                            "online-mode=false\nserver-port=0\nlevel-type=FLAT\ngenerate-structures=false\nview-distance=4\nmax-tick-time=-1\n")
                    } else {
                        dir.resolve("options.txt").writeText(
                            "pauseOnLostFocus:false\nrenderDistance:8\nguiScale:2\nsoundCategory_master:0.0\ntutorialStep:none\nlang:" +
                                (if (mc == "1.7.10") "en_US" else "en_us") + "\n")
                    }
                }
                doLast {
                    val results = workingDir.resolve("playtest-$side/results.txt")
                    if (!results.isFile) throw GradleException("the game wrote no $results")
                    val text = results.readText()
                    println(text)
                    if (!text.trimEnd().endsWith("ALL PASSED")) throw GradleException("playtest failed: $results")
                }
            }
        }
    }
}
