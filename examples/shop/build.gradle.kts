// 他のプラグインから使う見本。e2e/ のテストでも、この通りに動くことを確かめる。
plugins {
    java
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // 別のリポジトリで作るときは compileOnly("me.f0reach.magicaldialog:magicaldialog-api:<version>")
    compileOnly(project(":api"))
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks {
    compileJava { options.encoding = "UTF-8" }
    jar { archiveBaseName.set("MagicalDialogShopExample") }
}
