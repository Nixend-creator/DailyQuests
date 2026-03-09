import java.time.Instant
import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
    java
    id("com.gradleup.shadow")            version "9.3.2"
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.19"
    id("com.diffplug.spotless")          version "7.0.2"
    id("com.github.spotbugs")            version "6.1.7"
    id("jacoco")
}

// ── Versioning ────────────────────────────────────────────────────────────────
// Local dev:  ./gradlew shadowJar                         → "dev"
// CI release: ./gradlew -PpluginVersion=1.0.0 shadowJar   → "1.0.0"
// CI env var: PLUGIN_VERSION=1.0.0 ./gradlew shadowJar    → "1.0.0"
val pluginVersion: String = (findProperty("pluginVersion") as String?)
    ?: System.getenv("PLUGIN_VERSION")
    ?: "1.2.0-stable"

group       = "dev.n1xend"
version     = pluginVersion
description = "Daily & Weekly quests with Streak system for Paper 1.21.4+"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

// ── Repositories ──────────────────────────────────────────────────────────────
repositories {
    mavenCentral()

    // Paper API + userdev bundles
    maven("https://repo.papermc.io/repository/maven-public/")

    // PlaceholderAPI
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")

    // VaultUnlocked (modern Vault fork with Paper 1.21+ support)
    maven("https://repo.codemc.io/repository/creatorfromhell/")

    // MockBukkit + other GitHub-hosted libs
    maven("https://jitpack.io")

    // Cloud Commands 2.x — stable releases (beta.10 is here)
    maven("https://s01.oss.sonatype.org/content/repositories/releases/")

    // Cloud Commands 2.x — snapshots (beta.11+ if needed)
    maven("https://s01.oss.sonatype.org/content/repositories/snapshots/")
}

// ── Dependencies ──────────────────────────────────────────────────────────────
dependencies {

    // ── Paper userdev — full Paper API + NMS access ───────────────────────────
    paperweight.paperDevBundle("1.21.4-R0.1-SNAPSHOT")

    // ── Database ──────────────────────────────────────────────────────────────
    // HikariCP — production-grade JDBC connection pool
    implementation("com.zaxxer:HikariCP:7.0.2")
    // Flyway — schema migration engine; core + MySQL dialect
    // Note: flyway-mysql artifact bundles the MySQL-specific SQL support
    implementation("org.flywaydb:flyway-core:11.8.2")
    implementation("org.flywaydb:flyway-mysql:11.8.2")
    // SQLite — embedded database, zero external dependencies
    implementation("org.xerial:sqlite-jdbc:3.49.1.0")

    // ── Cache ─────────────────────────────────────────────────────────────────
    // Caffeine — high-throughput in-memory cache (W-TinyLFU eviction)
    implementation("com.github.ben-manes.caffeine:caffeine:3.2.0")

    // ── Cloud Commands 2.x ────────────────────────────────────────────────────
    // cloud-bukkit is a transitive dep of cloud-paper, but declared explicitly
    // so PlayerParser and other Bukkit-specific parsers are always on classpath
    implementation("org.incendo:cloud-core:2.0.0")
    implementation("org.incendo:cloud-bukkit:2.0.0-SNAPSHOT")
    implementation("org.incendo:cloud-paper:2.0.0-SNAPSHOT")
    implementation("org.incendo:cloud-annotations:2.0.0-beta.5")

    // ── Soft-dependencies (compileOnly — NOT bundled in shadowJar) ────────────
    // PlaceholderAPI — %dq_streak%, %dq_quests_done%, etc.
    compileOnly("me.clip:placeholderapi:2.11.6")
    // VaultUnlocked — economy API, modern fork of original Vault
    // Exclude org.bukkit to avoid version conflicts with paperweight
    compileOnly("net.milkbowl.vault:VaultUnlockedAPI:2.16") {
        exclude(group = "org.bukkit")
    }
    // LuckPerms — permission node integration (future use)
    compileOnly("net.luckperms:api:5.4")

    // ── Testing ───────────────────────────────────────────────────────────────
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    // Gradle 9 requires explicit junit-platform-launcher on test runtime classpath
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
    testImplementation("org.mockito:mockito-core:5.15.2")
    testImplementation("org.mockito:mockito-subclass:5.15.2")
    testImplementation("org.mockito:mockito-junit-jupiter:5.15.2")
    // MockBukkit 4.x for Paper 1.21 — note: groupId changed from
    // com.github.seeseemelk to org.mockbukkit.mockbukkit in v4
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v1.21:4.106.1")
    // TestContainers — integration tests against real MySQL
    testImplementation("org.testcontainers:mysql:1.20.4")
    testImplementation("org.testcontainers:junit-jupiter:1.20.4")
}

// ── Resources — substitute \${version} in paper-plugin.yml ───────────────────
tasks.processResources {
    val props = mapOf("version" to pluginVersion)
    inputs.properties(props)
    filesMatching("paper-plugin.yml") {
        expand(props)
    }
}

// ── Compilation ───────────────────────────────────────────────────────────────
tasks.withType<JavaCompile> {
    options.release = 21
    options.compilerArgs.addAll(listOf(
        "-Xlint:deprecation",
        "-Xlint:unchecked"
        // NOTE: --enable-preview is intentionally omitted (unstable across JDK builds)
        // NOTE: -Werror is intentionally omitted (breaks on deprecation warnings from deps)
    ))
}

// ── Tests ─────────────────────────────────────────────────────────────────────
tasks.withType<Test> {
    useJUnitPlatform()
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1)
    finalizedBy(tasks.jacocoTestReport)

    // Java 21: Mockito byte-buddy inline mock maker requires reflective access.
    // These flags are needed when using mockito-core without the javaagent.
    jvmArgs(
        "--add-opens=java.base/java.lang=ALL-UNNAMED",
        "--add-opens=java.base/java.util=ALL-UNNAMED",
        "--add-opens=java.base/java.util.concurrent=ALL-UNNAMED"
    )
}

// ── JaCoCo coverage ───────────────────────────────────────────────────────────
tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required  = true   // required by SonarQube / Codecov
        html.required = true   // human-readable report in build/reports/jacoco/
    }
}

tasks.jacocoTestCoverageVerification {
    violationRules {
        // Overall coverage floor
        rule { limit { minimum = "0.80".toBigDecimal() } }
        // Higher bar for core business logic
        rule {
            element = "CLASS"
            includes = listOf(
                "dev.n1xend.dailyquests.service.*",
                "dev.n1xend.dailyquests.database.*"
            )
            limit { minimum = "0.85".toBigDecimal() }
        }
    }
}

// ── ShadowJar ─────────────────────────────────────────────────────────────────
tasks.shadowJar {
    archiveClassifier = ""        // no "-all" suffix
    archiveVersion    = pluginVersion

    // Relocate all bundled libs to avoid classloader conflicts with other plugins
    relocate("com.zaxxer.hikari",    "dev.n1xend.dailyquests.lib.hikari")
    relocate("org.flywaydb",         "dev.n1xend.dailyquests.lib.flyway")
    relocate("com.github.benmanes",  "dev.n1xend.dailyquests.lib.caffeine")
    relocate("org.xerial",           "dev.n1xend.dailyquests.lib.sqlite")
    relocate("org.incendo",          "dev.n1xend.dailyquests.lib.cloud")

    // Remove unused classes (saves ~40% JAR size)
    // Cloud is excluded from minimize: annotation-based parsers use reflection
    minimize {
        exclude(dependency("org.incendo:.*"))
    }
}

// ── JAR Signing ───────────────────────────────────────────────────────────────
// Uses a standalone task with @Inject ExecOperations — exec{} in doLast{} is
// broken in Gradle 8+ configuration cache
abstract class SignJarTask @Inject constructor(
    private val execOps: ExecOperations
) : DefaultTask() {

    @get:InputFile
    abstract val jarFile: RegularFileProperty

    @get:InputFile
    @get:Optional
    abstract val keystoreFile: RegularFileProperty

    @TaskAction
    fun sign() {
        val pass = System.getenv("KEYSTORE_PASS") ?: run {
            logger.lifecycle("[signJar] KEYSTORE_PASS not set — skipping")
            return
        }
        val ks = keystoreFile.orNull?.asFile ?: run {
            logger.warn("[signJar] keystore.jks not found — skipping")
            return
        }
        val jar = jarFile.get().asFile
        execOps.exec {
            commandLine(
                "jarsigner",
                "-keystore", ks.absolutePath,
                "-storepass", pass,
                jar.absolutePath,
                "dailyquests"
            )
        }
        logger.lifecycle("[signJar] Signed: ${jar.name}")
    }
}

tasks.register<SignJarTask>("signJar") {
    group       = "build"
    description = "Sign shadowJar with jarsigner (requires KEYSTORE_PASS env var + keystore.jks)"
    dependsOn(tasks.shadowJar)
    jarFile.set(tasks.shadowJar.flatMap { it.archiveFile })
    keystoreFile.convention(
        layout.projectDirectory.file("keystore.jks").let {
            if (it.asFile.exists()) it else null
        }
    )
}

// ── Code quality ──────────────────────────────────────────────────────────────
spotless {
    java {
        googleJavaFormat("1.19.2")
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
        // Exclude auto-generated files — they are pre-formatted by the generator task
        targetExclude("build/generated/**/*.java")
    }
}
// Gradle 9: spotlessJava may scan generated sources — explicit ordering required
tasks.named("spotlessJava") { dependsOn(generateVersionInfo) }

spotbugs {
    toolVersion   = "4.8.6"
    effort        = com.github.spotbugs.snom.Effort.MAX
    reportLevel   = com.github.spotbugs.snom.Confidence.LOW
    excludeFilter = file("spotbugs-exclude.xml")
}
tasks.spotbugsMain {
    reports.create("html") { required = true }
    reports.create("xml")  { required = true }
}

// ── Build pipeline ────────────────────────────────────────────────────────────
tasks.build    { dependsOn(tasks.shadowJar) }
// paperweight reobf — Gradle 9 requires explicit dependsOn to avoid implicit dependency error
tasks.reobfJar { dependsOn(tasks.jar) }
tasks.assemble { dependsOn(tasks.reobfJar) }

// ── VersionInfo generation ────────────────────────────────────────────────────
// Generates VersionInfo.java with version string + ISO-8601 build timestamp.
// File is regenerated only when pluginVersion changes (tracked via inputs.property).
// IMPORTANT: never create VersionInfo.java in src/ — it lives in build/generated/.
val versionGenDir = layout.buildDirectory.dir("generated/version")

val generateVersionInfo by tasks.registering {
    group       = "build"
    description = "Generate VersionInfo.java from project.version"
    inputs.property("version", pluginVersion)
    outputs.dir(versionGenDir)

    doLast {
        val dir       = versionGenDir.get().asFile.also { it.mkdirs() }
        val buildTime = Instant.now().toString()

        // Generate VersionInfo.java pre-formatted to Google Java Format style
        // so spotlessJavaCheck has nothing to reformat (2-space indent, wrapped javadoc).
        dir.resolve("VersionInfo.java").writeText(
            "package dev.n1xend.dailyquests.version;\n" +
            "\n" +
            "/**\n" +
            " * Auto-generated by Gradle — do NOT edit manually.\n" +
            " *\n" +
            " * @author n1xend\n" +
            " */\n" +
            "public final class VersionInfo {\n" +
            "  private VersionInfo() {}\n" +
            "\n" +
            "  /** Plugin version string, e.g. {@code \"1.0.0\"} or {@code \"dev\"}. */\n" +
            "  public static final String VERSION = \"$pluginVersion\";\n" +
            "\n" +
            "  /** ISO-8601 build timestamp. */\n" +
            "  public static final String BUILD_TIME = \"$buildTime\";\n" +
            "\n" +
            "  /** Full display string: {@code \"DailyQuests v1.0.0\"}. */\n" +
            "  public static String full() {\n" +
            "    return \"DailyQuests v\" + VERSION;\n" +
            "  }\n" +
            "\n" +
            "  /** True if this is a development (non-release) build. */\n" +
            "  public static boolean isDev() {\n" +
            "    return \"dev\".equals(VERSION);\n" +
            "  }\n" +
            "}\n"
        )
    }
}

// Add generated sources to the main source set (replaces any src/ stub)
sourceSets.main { java.srcDir(versionGenDir) }
tasks.compileJava { dependsOn(generateVersionInfo) }
