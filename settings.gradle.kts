import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

rootProject.name = "fdaddontemplate"

val farmersDelightCheckout = file("../FarmersDelight")
val farmersDelightCoordinate = "com.huidu.farmersdelight:farmersdelight-plugin:1.0.4"
val farmersDelightRepository = "https://github.com/IOVEYOUMC0/Farmersdelight-Plugin.git"
// This public revision contains the compat-ce, rule and lifecycle APIs used by the examples.
val farmersDelightRevision = "ad7a5a927638cab343fa1e1b6026b1e8bbb33c03"

fun git(directory: File, vararg args: String, ignoreFailure: Boolean = false): String {
    val result = providers.exec {
        workingDir(directory)
        commandLine("git", *args)
        isIgnoreExitValue = true
    }
    val output = result.standardOutput.asText.get().trim()
    if (result.result.get().exitValue == 0) return output
    if (ignoreFailure) return ""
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
            val checkedOut = checkout.resolve(".git").isDirectory &&
                checkout.resolve("settings.gradle.kts").isFile &&
                git(checkout, "rev-parse", "HEAD", ignoreFailure = true) == farmersDelightRevision
            if (!checkedOut) {
                check(!gradle.startParameter.isOffline) {
                    "The FarmersDelight API source is missing. Run the build online once to fetch it."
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

includeBuild(apiCheckout) {
    name = "farmersdelight-plugin"
    dependencySubstitution {
        substitute(module("com.huidu.farmersdelight:farmersdelight-plugin")).using(project(":"))
    }
}

gradle.beforeProject {
    extensions.extraProperties.set("farmersDelightSource", apiCheckout)
    afterEvaluate {
        dependencies.add("compileOnly", farmersDelightCoordinate)
    }
}
