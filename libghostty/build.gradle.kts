// Ghostty terminal library (Zig). Not built by Gradle: the task runs the CMake target,
// so the module shows up in Android Studio and can be run from the Gradle panel.
plugins {
    base
}

tasks.register<Exec>("zigBuild") {
    group = "build"
    description = "Builds libghostty_jni.so for every ABI (cmake target jni-zig)."
    workingDir = layout.projectDirectory.dir("..").asFile
    commandLine("sh", "-c", "cmake -B build && cmake --build build --target jni-zig")
}

tasks.register<Exec>("zigFmtCheck") {
    group = "verification"
    description = "Checks Zig formatting (zig fmt --check)."
    workingDir = projectDir
    commandLine("zig", "fmt", "--check", "build.zig", "src")
}
