import xyz.jpenilla.runpaper.task.RunServer

plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

val minecraftVersion = "26.2"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.extendedclip.com/releases/")
    maven("https://repo.opencollab.dev/main/") {
        content { includeGroupByRegex("org\\.(geysermc|cloudburstmc).*") }
    }
}

dependencies {
    implementation(project(":api"))
    implementation(project(":core"))
    compileOnly("io.papermc.paper:paper-api:$minecraftVersion.build.135-stable")
    compileOnly("me.clip:placeholderapi:2.12.3") { isTransitive = false }
    // 正式版の配布がなく、SNAPSHOT だけが公開されている
    compileOnly("org.geysermc.geyser:api:2.13.0-SNAPSHOT")

    testImplementation("io.papermc.paper:paper-api:$minecraftVersion.build.135-stable")
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

// デザイナー（Vite）をビルドし、jar の web/ に同梱する。
val designerDir = rootProject.layout.projectDirectory.dir("designer")

val installDesigner = tasks.register<Exec>("installDesigner") {
    workingDir(designerDir)
    commandLine("pnpm", "install", "--frozen-lockfile")
    inputs.files(
        designerDir.file("package.json"),
        designerDir.file("pnpm-lock.yaml"),
        designerDir.file("pnpm-workspace.yaml"),
    )
    outputs.file(designerDir.file("node_modules/.modules.yaml"))
}

val buildDesigner = tasks.register<Exec>("buildDesigner") {
    dependsOn(installDesigner)
    workingDir(designerDir)
    commandLine("pnpm", "run", "build")
    inputs.dir(designerDir.dir("src"))
    inputs.files(
        designerDir.file("index.html"),
        designerDir.file("package.json"),
        designerDir.file("vite.config.ts"),
        designerDir.file("tsconfig.json"),
        designerDir.file("postcss.config.cjs"),
        rootProject.layout.projectDirectory.file("core/src/main/resources/font-widths.txt"),
        rootProject.layout.projectDirectory.file("core/src/main/resources/shaders/figure.glsl"),
    )
    outputs.dir(designerDir.dir("dist"))
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.release.set(25)
    }
    compileTestJava {
        options.encoding = "UTF-8"
    }
    processResources {
        val props = mapOf("version" to project.version.toString())
        inputs.properties(props)
        filesMatching("paper-plugin.yml") { expand(props) }
        from(buildDesigner) { into("web") }
        // 同梱フォントは SIL OFL 1.1。再配布にはライセンス文の添付が必要。
        for (font in listOf("@fontsource/dotgothic16", "@fontsource/rocknroll-one", "@fontsource-variable/noto-sans-jp")) {
            from(designerDir.file("node_modules/$font/LICENSE")) {
                into("licenses")
                rename { font.substringAfter('/') + ".txt" }
            }
        }
    }
    jar {
        archiveBaseName.set("MagicalDialog")
        from(project(":api").sourceSets.main.map { it.output })
        from(project(":core").sourceSets.main.map { it.output })
        from(rootProject.files("LICENSE", "THIRD_PARTY_NOTICES.md")) { into("licenses") }
    }
    test {
        useJUnitPlatform()
    }
    // Minecraft なしでデザイナーを動かす。designer/e2e から使う。
    register<JavaExec>("designerServer") {
        mainClass.set("me.f0reach.magicaldialog.web.DesignerServer")
        classpath = sourceSets.test.get().runtimeClasspath
        javaLauncher.set(project.javaToolchains.launcherFor(java.toolchain))
        args("8124")
    }
    // e2e/ のテストが使うサーバー。設定ファイルはテスト側が書く。普段の runServer とはフォルダーを分ける。
    register<RunServer>("e2eServer") {
        // Geyser がそのまま接続できる版どうしを組み合わせる。新しい Geyser には新しいサーバーか ViaVersion が要る
        minecraftVersion("26.3")
        runDirectory.set(layout.buildDirectory.dir("e2e-server"))
        pluginJars.from(jar.flatMap { it.archiveFile })
        // 他のプラグインから使えることを確かめる
        pluginJars.from(project(":examples:shop").tasks.named<Jar>("jar").flatMap { it.archiveFile })
        downloadPlugins.url("https://download.geysermc.org/v2/projects/geyser/versions/2.12.1/builds/1279/downloads/spigot")
        jvmArgs("-Dcom.mojang.eula.agree=true", "-Xmx2G")
        standardInput = System.`in`
    }
    runServer {
        minecraftVersion(minecraftVersion)
    }
}
