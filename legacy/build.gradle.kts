import java.time.Duration

plugins {
    idea
    java
    id("gg.essential.loom") version "1.15.50"
    id("dev.architectury.architectury-pack200") version "0.1.3"
    id("com.gradleup.shadow") version "9.6.1"
}

// Forge 1.8.9 build, reusing ToggleSprint's working Loom setup. This is a separate Gradle
// build from the 26.3 multiloader project because Essential Loom (Forge 1.8.9) and
// Architectury Loom (26.3) cannot share one plugin classpath, and this game needs a Java 8
// toolchain while the 26.3 modules need Java 25.

val baseGroup: String by project
val modid: String by project
val modname: String by project
val version: String by project
val mcVersion: String by project

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
}

repositories {
    mavenCentral()
    maven("https://repo.spongepowered.org/maven/")
}

val shadowImpl: Configuration by configurations.creating {
    configurations.implementation.get().extendsFrom(this)
}

// The queue list, the search and the config file are shared with the 26.3 modules.
val sharedFiles: List<File> = listOf("playsuggest-codes.properties")
    .map { rootProject.file("../common/src/main/resources/$it") }
sourceSets.main {
    java.srcDir("../common/src/main/java")
    java.include("**/legacy/**", "**/PlayCatalogue.java", "**/PlayCode.java", "**/PlaySuggestSettings.java")
}
sharedFiles.forEach { require(it.isFile) { "Missing the shared resource ${it.absolutePath}" } }

dependencies {
    minecraft("com.mojang:minecraft:1.8.9")
    mappings("de.oceanlabs.mcp:mcp_stable:22-1.8.9")
    forge("net.minecraftforge:forge:1.8.9-11.15.1.2318-1.8.9")

    // Forge 1.8.9 does not ship Mixin, so the mod bundles it, as the legacy template does.
    shadowImpl("org.spongepowered:mixin:0.7.11-SNAPSHOT") {
        isTransitive = false
    }
    annotationProcessor("org.spongepowered:mixin:0.8.5-SNAPSHOT")
    annotationProcessor("com.google.code.gson:gson:2.14.0")
    annotationProcessor("com.google.guava:guava:33.6.0-jre")
    annotationProcessor("org.ow2.asm:asm-tree:9.10.1")
    annotationProcessor("org.ow2.asm:asm-commons:9.10.1")

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.3")
}

// This Forge version predates GameTest. A separate development-only mod checks a real client.
val clientChecks by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output + configurations.compileClasspath.get()
    runtimeClasspath += sourceSets.main.get().output + configurations.runtimeClasspath.get()
}
val clientChecksJar by tasks.registering(Jar::class) {
    archiveBaseName.set(modid)
    archiveClassifier.set("client-checks")
    destinationDirectory.set(layout.buildDirectory.dir("client-check-mod"))
    from(clientChecks.output)
}

loom {
    runs {
        named("client") {
            property("mixin.debug", "true")
            programArgs("--tweakClass", "org.spongepowered.asm.launch.MixinTweaker")
        }
        create("clientChecks") {
            client()
            runDir("build/client-checks")
            programArgs(
                "--mods",
                clientChecksJar.get().archiveFile.get().asFile
                    .relativeTo(file("build/client-checks")).path
            )
            vmArgs("-Xmx2G")
        }
    }
    forge {
        pack200Provider.set(dev.architectury.pack200.java.Pack200Adapter())
        mixinConfig("mixins.$modid.json")
    }
    @Suppress("UnstableApiUsage")
    mixin {
        defaultRefmapName.set("mixins.$modid.refmap.json")
    }
}

// Essential Loom's xvfb wrapper drops the Java classpath. Wrap Gradle with xvfb-run instead.
tasks.withType<net.fabricmc.loom.task.AbstractRunTask>().configureEach {
    useXvfb.set(false)
}

tasks.named("runClientChecks") {
    dependsOn(clientChecksJar)
    timeout.set(Duration.ofMinutes(5))
    val result = layout.buildDirectory.file("client-checks/result.txt")
    doFirst {
        result.get().asFile.delete()
        delete("build/client-checks/config", "build/client-checks/saves")
        val options = layout.buildDirectory.file("client-checks/options.txt").get().asFile
        options.parentFile.mkdirs()
        options.writeText("soundCategory_master:0.0\npauseOnLostFocus:false\n")
    }
    doLast {
        val text = result.get().asFile.let { if (it.isFile) it.readText() else "no result" }
        check(text.startsWith("PASS")) { "Client checks failed: $text" }
    }
}

tasks.compileJava {
    dependsOn(tasks.processResources)
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}

tasks.withType<Jar> {
    archiveBaseName.set(modid)
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest.attributes(
        "FMLCorePluginContainsFMLMod" to "true",
        "ForceLoadAsMod" to "true",
        "TweakClass" to "org.spongepowered.asm.launch.MixinTweaker",
        "MixinConfigs" to "mixins.$modid.json"
    )
}

tasks.processResources {
    inputs.property("modid", modid)
    inputs.property("modname", modname)
    inputs.property("version", project.version)
    inputs.property("mcversion", mcVersion)
    filesMatching("mcmod.info") {
        expand(inputs.properties)
    }
    from(sharedFiles)
    rename("(.+_at.cfg)", "META-INF/$1")
}

val remapJar by tasks.named<net.fabricmc.loom.task.RemapJarTask>("remapJar") {
    archiveBaseName.set("$modid-1.8.9")
    archiveClassifier.set("")
    inputFile.set(tasks.shadowJar.get().archiveFile)
}

tasks.shadowJar {
    destinationDirectory.set(layout.buildDirectory.dir("badjars"))
    archiveClassifier.set("all-dev")
    configurations = listOf(shadowImpl)
    exclude("META-INF/versions/**")
}

tasks.jar {
    archiveClassifier.set("nodeps")
    destinationDirectory.set(layout.buildDirectory.dir("badjars"))
}

tasks.assemble.get().dependsOn(tasks.remapJar)

// Essential Loom 1.15.50 gives the Mixin annotation processor no mappings for Forge 1.8.9, so
// member selectors cannot be remapped and no refmap is written. Loom itself generates the srg
// to MCP mapping; invert it into the MCP to srg mapping that ForgeGradle's reobf step feeds the
// processor, and the processor can write the production refmap Loom remaps for runClient.
val playSuggestMixinMappings = layout.buildDirectory.file("playsuggest/mcp-to-srg.srg")
val playSuggestMixinMappingsTask = tasks.register("playSuggestMixinMappings") {
    val output = playSuggestMixinMappings
    val cache = gradle.gradleUserHomeDir.resolve("caches/essential-loom/$mcVersion")
    inputs.property("cache", cache.absolutePath)
    outputs.file(output)
    doLast {
        val source = cache.walkTopDown().firstOrNull { it.name == "mappings-srg-named.srg" }
            ?: error("No mappings-srg-named.srg under $cache; let Loom set up 1.8.9 first")
        val inverted = source.readLines().map { line ->
            val parts = line.split(" ")
            if (line.startsWith("MD: ") && parts.size == 5) {
                "${parts[0]} ${parts[3]} ${parts[4]} ${parts[1]} ${parts[2]}"
            } else if (line.startsWith("FD: ") && parts.size == 3) {
                "${parts[0]} ${parts[2]} ${parts[1]}"
            } else {
                line
            }
        }
        output.get().asFile.parentFile.mkdirs()
        output.get().asFile.writeText(inverted.joinToString("\n") + "\n")
    }
}

tasks.withType<JavaCompile> {
    dependsOn(playSuggestMixinMappingsTask)
    val refmap = layout.buildDirectory.file("resources/main/mixins.$modid.refmap.json")
    doFirst {
        options.compilerArgs.addAll(listOf(
            "-AmappingTypes=searge",
            "-AreobfSrgFile=${playSuggestMixinMappings.get().asFile.absolutePath}",
            "-AoutRefMapFile=${refmap.get().asFile.absolutePath}"
        ))
    }
}
