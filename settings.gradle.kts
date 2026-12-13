pluginManagement {
    resolutionStrategy {
        eachPlugin {
            when (requested.id.id) {
                "com.android.application" -> useModule("com.android.tools.build:gradle:${requested.version}")
                "com.android.library" -> useModule("com.android.tools.build:gradle:${requested.version}")
                "org.jetbrains.kotlin.android" -> useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:${requested.version}")
            }
        }
    }
    repositories { google(); maven("https://maven.aliyun.com/repository/gradle-plugin"); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); maven("https://maven.aliyun.com/repository/google"); maven("https://maven.aliyun.com/repository/central"); maven("https://jitpack.io"); mavenCentral() }
}
rootProject.name = "Kumbau"
include(":app", ":Bcore", ":black-reflection", ":compiler")
project(":Bcore").projectDir = file("third_party/blackbox/Bcore")
project(":black-reflection").projectDir = file("third_party/blackbox/black-reflection")
project(":compiler").projectDir = file("third_party/blackbox/compiler")

// ---------------------------------------------------------------------------------------------
// Virtual Root (su) hook for guest apps.
//
// The BlackBox submodule is left untouched in git. Before every build the native hook that lives
// in patches/blackbox/ is copied into the submodule checkout and wired into Android.mk and
// BoxCore.cpp. The step is idempotent; if an anchor line is missing in the pinned BlackBox
// version it only prints a warning and the build continues without the hook.
// ---------------------------------------------------------------------------------------------
run {
    val nativeDir = file("third_party/blackbox/Bcore/src/main/cpp")
    val patchHooks = file("patches/blackbox/cpp/Hook")
    if (!nativeDir.isDirectory || !patchHooks.isDirectory) return@run

    patchHooks.listFiles()?.forEach { src ->
        src.copyTo(File(nativeDir, "Hook/${src.name}"), overwrite = true)
    }

    val mk = File(nativeDir, "Android.mk")
    if (mk.isFile) {
        val text = mk.readText()
        if (!text.contains("Hook/SuHook.cpp")) {
            val patched = text.replaceFirst("JniHook/JniHook.cpp", "Hook/SuHook.cpp \\\nJniHook/JniHook.cpp")
            if (patched == text) println("WARNING [virtual-root]: Android.mk anchor not found; su hook not compiled")
            else mk.writeText(patched)
        }
    }

    val core = File(nativeDir, "BoxCore.cpp")
    if (core.isFile) {
        var text = core.readText()
        if (!text.contains("SuHook::init")) {
            if (!text.contains("#include <Hook/SuHook.h>")) {
                text = text.replace("#include <Hook/DexFileHook.h>", "#include <Hook/DexFileHook.h>\n#include <Hook/SuHook.h>")
            }
            text = text.replace("DexFileHook::init(env);", "DexFileHook::init(env);\n    SuHook::init(env);")
            if (!text.contains("SuHook::init")) println("WARNING [virtual-root]: BoxCore.cpp anchor not found; su hook not installed")
            else core.writeText(text)
        }
    }
}
