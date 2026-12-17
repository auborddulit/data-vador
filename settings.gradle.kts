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
    }
}
rootProject.name = "WidgetConso4G"
include(":app")

// Kit graphisme commun (sous-module Git, voir kit-graphisme-app/BRANCHER-LE-KIT.md) : couleurs et textes communs.
include(":kit-base")
project(":kit-base").projectDir = file("kit-graphisme-app/kit-base")
