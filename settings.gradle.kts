rootProject.name = "ltr8-http-structured-fields"

// ltr8-number, ltr8-datetime and ltr8-bytes hold what this library imports in commits no release holds yet. Each is
// built from its port's repository at the commit DEPENDENCY_PINS names, which scripts/fetch-deps.sh puts in .deps/,
// and Gradle takes its jar for the module the build file names: nothing is published, and no clone's working tree is
// read. Once the three are released, this goes, and the build file names their versions.
val pins = file("DEPENDENCY_PINS").readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
for (line in pins) {
    val (repository, pin) = line.split(Regex("\\s+"))
    val tree = file(".deps/$repository")
    val fetched = file(".deps/$repository.pin")
    if (!tree.isDirectory || !fetched.isFile || fetched.readText().trim() != pin) {
        throw GradleException(
            "$repository is not in .deps/ at $pin, the commit DEPENDENCY_PINS names: run scripts/fetch-deps.sh"
        )
    }
    includeBuild(tree)
}
