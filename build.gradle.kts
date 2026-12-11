plugins {
    id("com.android.application") version "8.6.1" apply false
    id("com.android.library") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}
extra["compileSdkVersion"] = 35
extra["targetSdkVersion"] = 34
extra["minSdk"] = 26
extra["versionCode"] = 3
extra["versionName"] = "1.2.0"
extra["xVersion"] = "1.1.0"
extra["hiddenApiBypass"] = "4.3"
