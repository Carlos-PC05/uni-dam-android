pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
// Sin foojay-resolver-convention: el proyecto no declara toolchains de Java
// (compila con el JDK del daemon, fijado en gradle-daemon-jvm.properties) y
// resolverlo desde el portal de plugins provocaba fallos transitorios en CI.
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "aplicacion"
include(":app")
