// Go engine. Not built by Gradle: these tasks run the commands CMakeLists.txt uses, so the
// module shows up in Android Studio and its tasks can be run from the Gradle panel.
plugins {
    base
}

val repoRoot = layout.projectDirectory.dir("..")

tasks.register<Exec>("goTest") {
    group = "verification"
    description = "Runs the Go unit tests (go test ./...)."
    workingDir = projectDir
    commandLine("go", "test", "./...")
}

tasks.register<Exec>("goVet") {
    group = "verification"
    description = "Runs go vet ./..."
    workingDir = projectDir
    commandLine("go", "vet", "./...")
}

tasks.register<Exec>("bindAar") {
    group = "build"
    description = "Builds android/data/libs/kubenexus.aar with gomobile (cmake target jni-go)."
    workingDir = repoRoot.asFile
    commandLine("sh", "-c", "cmake -B build && cmake --build build --target jni-go")
}
