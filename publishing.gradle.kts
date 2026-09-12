plugins.apply("maven-publish")

group = providers.gradleProperty("duomotion.group").getOrElse("com.github.Pathrinarayanan")
version = providers.gradleProperty("duomotion.version").getOrElse("0.1.0")

extensions.configure<org.gradle.api.publish.PublishingExtension>("publishing") {
    publications {
        register<org.gradle.api.publish.maven.MavenPublication>("release") {
            afterEvaluate { from(components["release"]) }
            artifactId = project.name
            pom {
                name.set(project.name)
                description.set("DuoMotion — folding-glass UI effect for Android Compose.")
                url.set("https://github.com/Pathrinarayanan/duomotion")
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    }
                }
            }
        }
    }
}
