plugins {
    `java-library`
}

val modVersion = "0.7.0"
val syrupLibraryApiVersion = "0.7.0"
val lombokVersion = "1.18.38"

group = "net.syrupstudios"
version = modVersion
base.archivesName = "syrup_essentials-universal"

repositories {
    mavenLocal()
    mavenCentral()
    maven("https://libraries.minecraft.net/")
}

// Annotation stubs for the Forge and NeoForge @Mod types. They compile against
// the loader names but are not packaged in the jar.
val stubs = sourceSets.create("stubs")

dependencies {
    compileOnly("net.syrupstudios:syrup_library-api:$syrupLibraryApiVersion")
    compileOnly("com.mojang:brigadier:1.1.8")
    compileOnly("com.google.code.gson:gson:2.10.1")
    compileOnly("org.slf4j:slf4j-api:2.0.1")
    compileOnly("de.marhali:json5-java:3.0.0")
    compileOnly("org.projectlombok:lombok:$lombokVersion")
    annotationProcessor("org.projectlombok:lombok:$lombokVersion")
    compileOnly(stubs.output)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(17)
}

tasks.processResources {
    val props = mapOf(
        "version" to modVersion,
        "modId" to "syrup_essentials",
        "modName" to "Syrup Essentials",
        "modDescription" to "Syrup Studio's Essentials Mod adding commands for players and server operators",
        "authors" to "SodaSyrup",
        "license" to "RSL-1.0",
        "sources" to "https://github.com/Syrup-Studios/syrup-essentials",
        "syrupLibraryVersion" to syrupLibraryApiVersion
    )
    inputs.properties(props)
    filesMatching(listOf("fabric.mod.json", "META-INF/mods.toml", "META-INF/neoforge.mods.toml")) {
        expand(props)
    }
}

tasks.jar {
    from(rootProject.file("LICENSE.md")) { rename("(.*)", "\$1_syrup_essentials") }
}
