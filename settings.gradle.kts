pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://api.xposed.info/") }
        // 若国内网络连 api.xposed.info 慢，可保留下面备用镜像：
        maven { url = uri("https://artifactory.appodeal.com/appodeal-public/") }
    }
}
rootProject.name = "AdQaProbe"
include(":app")