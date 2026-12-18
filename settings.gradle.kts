import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

rootProject.name = "fdaddontemplate"

val apiDefaults = java.util.Properties().apply {
    file("gradle/version.properties").inputStream().use { load(it) }
}
val sourceOverride = providers.gradleProperty("farmersDelightSource").orNull
val farmersDelightCheckout = file(sourceOverride ?: "../FarmersDelight")
check(sourceOverride == null || farmersDelightCheckout.resolve("settings.gradle.kts").isFile) {
    "farmersDelightSource must point to a FarmersDelight checkout"
}
val farmersDelightRepository = "https://github.com/IOVEYOUMC0/Farmersdelight-Plugin.git"
// This public revision includes the delivery receipt used by the example container.
val farmersDelightRevision = apiDefaults.getProperty("farmersDelightRevision")
require(farmersDelightRevision.matches(Regex("[0-9a-f]{40}")))

fun git(directory: File, vararg args: String): String {
    val result = providers.exec {
        workingDir(directory)
        commandLine("git", *args)
        isIgnoreExitValue = true
    }
    val output = result.standardOutput.asText.get().trim()
    if (result.result.get().exitValue == 0) return output
    error("Could not retrieve the FarmersDelight API source: " + result.standardError.asText.get().trim())
}

val apiCheckout = if (farmersDelightCheckout.resolve("settings.gradle.kts").isFile) {
    farmersDelightCheckout
} else {
    val sources = file(".gradle/farmersdelight-source")
    val checkout = sources.resolve(farmersDelightRevision)
    checkout.mkdirs()
    FileChannel.open(sources.resolve("checkout.lock").toPath(),
        StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
        channel.lock().use {
            // A detached checkout records the full commit, even if Git is unavailable on a later build.
            val head = checkout.resolve(".git/HEAD")
            val checkedOut = checkout.resolve("settings.gradle.kts").isFile &&
                head.isFile && head.readText().trim() == farmersDelightRevision
            if (!checkedOut) {
                check(!gradle.startParameter.isOffline) {
                    "Supply -PfarmersDelightSource=<checkout> or build online once with Git installed."
                }
                git(checkout, "init", "--quiet")
                git(checkout, "-c", "http.version=HTTP/1.1", "fetch", "--quiet", "--depth=1",
                    farmersDelightRepository, farmersDelightRevision)
                check(git(checkout, "rev-parse", "FETCH_HEAD") == farmersDelightRevision)
                git(checkout, "checkout", "--quiet", "--detach", "FETCH_HEAD")
            }
        }
    }
    checkout
}

val versionFile = apiCheckout.resolve("gradle/version.properties")
val apiVersion = if (versionFile.isFile) {
    val supplied = java.util.Properties().apply { versionFile.inputStream().use { load(it) } }
    supplied.getProperty("version")
} else {
    apiDefaults.getProperty("farmersDelightApiVersion")
}
val farmersDelightCoordinate = "com.huidu.farmersdelight:farmersdelight-plugin:$apiVersion"

includeBuild(apiCheckout) {
    name = "farmersdelight-plugin"
    dependencySubstitution {
        substitute(module("com.huidu.farmersdelight:farmersdelight-plugin")).using(project(":"))
    }
}

gradle.beforeProject {
    extensions.extraProperties.set("farmersDelightSource", apiCheckout)
    pluginManager.withPlugin("java") {
        dependencies.add("compileOnly", farmersDelightCoordinate)
    }
}
