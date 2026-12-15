plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
    id("dev.kikugie.stonecutter")
}

val modId = property("mod_id").toString()
val modName = property("mod_name").toString()
val modVersion = property("mod_version").toString()
val modGroup = property("mod_group").toString()
val modLicense = property("mod_license").toString()
val modAuthor = property("mod_author").toString()

val mcVersion = stonecutter.current.version
val minecraftVersion = property("minecraft_version").toString()
val loaderVersion = property("loader_version").toString()
val fabricApiVersion = property("fabric_api_version").toString()
val modMenuVersion = property("mod_menu_version").toString()
val javaVersion = property("java_version").toString().toInt()

version = "$modVersion+$mcVersion"
group = modGroup

base {
    archivesName = "$modName-$mcVersion"
}

repositories {
    maven("https://maven.fabricmc.net/") { name = "Fabric" }
    maven("https://maven.terraformersmc.com/releases") { name = "Terraformers" }
    mavenCentral()
}

dependencies {
    // Minecraft wird seit 26.x bereits deobfuskiert ausgeliefert -> keine Mappings noetig.
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:$loaderVersion")
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    // Nur zum Kompilieren des Einstellungsbildschirms; die Mod laeuft auch ohne Mod Menu.
    compileOnly("com.terraformersmc:modmenu:$modMenuVersion")
    // Nur im Entwicklungsclient, damit sich der Einstellungsbildschirm testen laesst.
    runtimeOnly("com.terraformersmc:modmenu:$modMenuVersion")

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
    }
}

tasks.processResources {
    val props = mapOf(
        "id" to modId,
        "name" to modName,
        "version" to version,
        "license" to modLicense,
        "author" to modAuthor,
        "minecraft" to mcVersion,
        "loader" to loaderVersion,
        "java" to javaVersion,
    )
    props.forEach { (k, v) -> inputs.property(k, v) }
    filesMatching("fabric.mod.json") { expand(props) }
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.toVersion(javaVersion)
    targetCompatibility = JavaVersion.toVersion(javaVersion)
    toolchain.languageVersion = JavaLanguageVersion.of(javaVersion)
}

tasks.withType<JavaCompile>().configureEach {
    options.release = javaVersion
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:removal"))
}

tasks.jar {
    from(rootProject.file("LICENSE")) {
        rename { "${it}_$modName" }
    }
}
