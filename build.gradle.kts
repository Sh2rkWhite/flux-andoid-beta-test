plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false
    id("com.google.gms.google-services") version "4.4.2" apply false
}

// CI helper: collect compiler errors from every task and print them as ONE GitHub annotation
// (GitHub shows at most 10 annotations per step; this keeps the whole list readable).
val fluxErrors: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf<String>())
allprojects {
    tasks.configureEach {
        val collect = StandardOutputListener { chunk ->
            chunk.toString().lines().forEach { line ->
                val l = line.trim()
                if (l.startsWith("e: ") || l.contains("error:") || l.startsWith("ERROR:")) fluxErrors.add(l)
            }
        }
        logging.addStandardOutputListener(collect)
        logging.addStandardErrorListener(collect)
    }
}
@Suppress("DEPRECATION")
gradle.buildFinished {
    if (fluxErrors.isNotEmpty()) {
        val body = fluxErrors.distinct().take(120).joinToString("%0A") {
            it.replace("%", "%25").replace("\r", "").replace("file:///home/runner/work/FluxBetaANDROID/FluxBetaANDROID/", "")
        }
        println("::error title=Compile errors (${fluxErrors.distinct().size})::$body")
    }
}
