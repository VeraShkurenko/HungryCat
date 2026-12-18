buildscript {
    dependencies {
        // AGP 9 має вбудований Kotlin 2.2, а бібліотеки вже зібрані новішим, тому піднімаємо версію
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
}
