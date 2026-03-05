// [!] pluginManagement ОБЯЗАН быть первым блоком — иначе Gradle игнорирует его
pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

rootProject.name = "DailyQuests"
