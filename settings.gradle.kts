pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy {
        eachPlugin {
            // The Spotless plugin marker is only on the plugin portal, but the plugin itself is
            // on Maven Central. Mapping it keeps the build working when the portal is unreachable.
            if (requested.id.id == "com.diffplug.spotless") {
                useModule("com.diffplug.spotless:spotless-plugin-gradle:${requested.version}")
            }
        }
    }
}

rootProject.name = "wallet-ledger-spring"
