// Bukkit に依存しない部分。デザインの検証、リソースパックの生成、キャンバスの組み立て。
plugins {
    `java-library`
}


repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

// 実行時は Paper に含まれるものを使う。版を Paper に合わせるため BOM の値を直接書く。
dependencies {
    compileOnlyApi("net.kyori:adventure-api:5.2.0")
    compileOnlyApi("net.kyori:adventure-text-minimessage:5.2.0")
    compileOnlyApi("net.kyori:adventure-text-serializer-legacy:5.2.0")
    compileOnlyApi("com.google.code.gson:gson:2.14.0")

    testImplementation("io.papermc.paper:paper-api:26.2.build.135-stable")
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks {
    withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
    test { useJUnitPlatform() }
}
