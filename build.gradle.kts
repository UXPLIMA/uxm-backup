plugins {
    id("uxm.paper-plugin")
}

group = "com.uxplima"
version = project.findProperty("projectVersion")?.toString() ?: "0.0.1-SNAPSHOT"

uxplima {
    slug = "backup"
}

repositories {
    maven("https://repo.extendedclip.com/releases/")
}

dependencies {
    implementation(uxm.uxmlib.common)
    implementation(uxm.uxmlib.command)
    implementation(uxm.uxmlib.item)
    implementation(uxm.uxmlib.gui)
    implementation(uxm.uxmlib.menu)
    implementation(uxm.uxmlib.storage)
    implementation(uxm.uxmlib.integration)
    implementation(uxm.uxmlib.bedrock)
    implementation(uxm.uxmlib.condition)
    implementation(uxm.configurate.hocon)
    implementation(uxm.bstats.bukkit)
    implementation(libs.jsch)
    implementation(libs.commons.net)
    compileOnly(uxm.placeholderapi)
}

tasks.shadowJar {
    relocate("com.jcraft.jsch", "com.uxplima.backup.libs.jsch")
    relocate("org.apache.commons.net", "com.uxplima.backup.libs.commonsnet")
    relocate("org.apache.commons.io", "com.uxplima.backup.libs.commonsio")
}
