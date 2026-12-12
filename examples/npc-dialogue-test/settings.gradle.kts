rootProject.name = "npc-dialogue-test"

includeBuild("../..") {
    dependencySubstitution {
        substitute(module("org.cloudburstmc:cloudburst-api")).using(project(":api"))
    }
}
