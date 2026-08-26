import java.io.File
import java.net.URLClassLoader

val jars = File(System.getProperty("user.home") + "/.gradle/caches/modules-2/files-2.1/io.github.jan-tennert.supabase").walkTopDown().filter { it.extension == "jar" && it.name.contains("functions-kt") }.toList()
val cl = URLClassLoader(jars.map { it.toURI().toURL() }.toTypedArray())
val cls = cl.loadClass("io.github.jan.supabase.functions.Functions")
cls.methods.forEach { println(it) }
