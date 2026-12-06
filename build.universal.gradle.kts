plugins {
    `java-library`
    id("me.modmuss50.mod-publish-plugin")
}

val modVersion = property("mod.version") as String
val syrupLibraryApiVersion = property("deps.syrup_library") as String
val lombokVersion = property("deps.lombok") as String
val json5Version = property("deps.json5") as String

group = property("mod.group") as String
version = modVersion
base.archivesName = property("mod.id") as String

repositories {
    maven("https://maven.syrupstudios.net/releases/") { name = "Syrup Studios" }
    mavenCentral()
    maven("https://libraries.minecraft.net/")
}

// Annotation stubs for the Forge and NeoForge @Mod types. They compile against
// the loader names but are not packaged in the jar.
val stubs = sourceSets.create("stubs") {
    java.setSrcDirs(listOf(rootProject.file("src/stubs/java")))
}

dependencies {
    compileOnly("net.syrupstudios:syrup_library-api:$syrupLibraryApiVersion")
    compileOnly("com.mojang:brigadier:1.1.8")
    compileOnly("com.google.code.gson:gson:2.10.1")
    compileOnly("org.slf4j:slf4j-api:2.0.1")
    compileOnly("de.marhali:json5-java:$json5Version")
    compileOnly("org.projectlombok:lombok:$lombokVersion")
    annotationProcessor("org.projectlombok:lombok:$lombokVersion")
    compileOnly(stubs.output)
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
    toolchain {
        vendor = JvmVendorSpec.ADOPTIUM
        languageVersion = JavaLanguageVersion.of(17)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(17)
}

tasks.processResources {
    val props = mapOf(
        "version" to modVersion,
        "modId" to project.property("mod.id"),
        "modName" to project.property("mod.name"),
        "modDescription" to project.property("mod.description"),
        "authors" to project.property("mod.authors"),
        "license" to project.property("mod.license"),
        "sources" to project.property("mod.sources"),
        "syrupLibraryVersion" to syrupLibraryApiVersion
    )
    inputs.properties(props)
    filesMatching(listOf("fabric.mod.json", "META-INF/mods.toml", "META-INF/neoforge.mods.toml")) {
        expand(props)
    }
}

tasks.jar {
    from(rootProject.file("LICENSE.md")) { rename("(.*)", "\$1_${project.property("mod.id")}") }
}

tasks.register<Copy>("buildAndCollect") {
    group = "build"
    description = "Builds mod jars and copies results to `build/libs/{mod version}/`"
    inputs.property("version", modVersion)
    from(tasks.named("jar"), tasks.named("sourcesJar"))
    into(rootProject.layout.buildDirectory.file("libs/$modVersion"))
}

val compatibleVersions = findProperty("mod.mc_releases")
    ?.toString()?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
val outputFile = tasks.named<Jar>("jar").flatMap { it.archiveFile }
val changelogText = providers.fileContents(rootProject.layout.projectDirectory.file("CHANGELOG.md")).asText
val curseForgeToken = providers.gradleProperty("publish.curseforge_token")
    .orElse(providers.gradleProperty("CURSEFORGE_TOKEN"))
    .orElse(providers.environmentVariable("CURSEFORGE_TOKEN"))
val modrinthToken = providers.gradleProperty("publish.modrinth_token")
    .orElse(providers.gradleProperty("MODRINTH_TOKEN"))
    .orElse(providers.environmentVariable("MODRINTH_TOKEN"))

publishMods {
    file.set(outputFile)
    dryRun = providers.gradleProperty("publish.dry_run")
        .map { it.toBoolean() || !curseForgeToken.isPresent || !modrinthToken.isPresent }
        .orElse(!curseForgeToken.isPresent || !modrinthToken.isPresent)
    version = modVersion
    displayName = "${project.property("mod.name")} $modVersion"
    changelog = changelogText
    type = when (property("publish.release_type").toString().lowercase()) {
        "stable" -> STABLE
        "beta" -> BETA
        "alpha" -> ALPHA
        else -> throw GradleException("publish.release_type must be stable, beta, or alpha")
    }
    modLoaders.addAll("fabric", "forge", "neoforge")
    curseforge {
        projectId = property("publish.curseforge").toString()
        accessToken = curseForgeToken
        compatibleVersions.forEach { minecraftVersions.add(it) }
        client = true
        server = true
        requires("syrup-library")
    }
    modrinth {
        projectId = property("publish.modrinth").toString()
        accessToken = modrinthToken
        compatibleVersions.forEach { minecraftVersions.add(it) }
        requires { id = "9tBNzmjo" }
    }
}
