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
