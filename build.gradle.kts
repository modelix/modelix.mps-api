import org.jetbrains.kotlin.gradle.dsl.kotlinExtension

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
}

version = file("version.txt").takeIf { it.exists() }?.readText()?.trim() ?: "0.0.1-SNAPSHOT"
println("Version: $version")

allprojects {
    repositories {
        maven { url = uri("https://artifacts.itemis.cloud/repository/maven-mps/") }
        mavenCentral()
        mavenLocal()
    }
}

// https://artifacts.itemis.cloud/service/rest/repository/browse/maven-mps/com/jetbrains/mps/
val mpsVersions = mapOf<Int, String>(
    203 to "2020.3.6",
    211 to "2021.1.4",
    212 to "2021.2.6",
    213 to "2021.3.5",
    222 to "2022.2.4",
    223 to "2022.3.3",
    232 to "2023.2.2",
    233 to "2023.3.2",
    241 to "2024.1.1",
    243 to "2024.3",
    251 to "2025.1.2",
    261 to "2026.1.1",
)

fun Project.mpsLibJars(extractMps: TaskProvider<Sync>) =
    files(extractMps).asFileTree.matching { include("lib/*.jar") }

var previousMajorVersions_: List<Int> = emptyList()
for ((majorVersion, fullVersion) in mpsVersions) {
    val previousMajorVersions = previousMajorVersions_

    project("impl$majorVersion") {
        apply(plugin = "org.jetbrains.kotlin.jvm")
        val mpsZip = configurations.create("mpsZip")
        dependencies {
            mpsZip("com.jetbrains:mps:$fullVersion")
        }
        val extractMps = tasks.register<Sync>("extractMps") {
            from({ zipTree(mpsZip.singleFile) })
            into(layout.buildDirectory.dir("mps"))
        }

        dependencies {
            "implementation"(project(":api"))
            for (previousMajorVersion in previousMajorVersions) {
                "implementation"(project(":impl$previousMajorVersion"))
            }
            "compileOnly"(mpsLibJars(extractMps))
        }

        kotlinExtension.apply {
            jvmToolchain(11)
        }
    }

    previousMajorVersions_ += majorVersion
}

project(":lib") {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    dependencies {
        for (mpsMajorVersion in mpsVersions.keys) {
            "implementation"(project(":impl$mpsMajorVersion"))
        }
        "compileOnly"(mpsLibJars(project.project(":impl${mpsVersions.keys.last()}").tasks.named<Sync>("extractMps")))
    }
}

project(":api") {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    dependencies {
        "compileOnly"(mpsLibJars(project.project(":impl${mpsVersions.keys.last()}").tasks.named<Sync>("extractMps")))
    }
}
