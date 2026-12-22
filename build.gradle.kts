plugins {
    id("java-library")
    id("maven-publish")
    id("signing")
}

group = "io.ltr8"
// No version is set until the owner agrees one is ready to be released, so Gradle's own "unspecified" stands. The
// release change sets it; centralBundle below refuses to bundle without one.

repositories {
    mavenCentral()
}

java {
    // Part of the publication, not an extra: a consumer reading this API in an IDE is the audience.
    withSourcesJar()
    withJavadocJar()
}

dependencies {
    implementation("io.ltr8:ltr8-unicode-units:1.0.0")
    // Built from .deps/ at the commits DEPENDENCY_PINS names (settings.gradle.kts), so none takes a version here.
    implementation("io.ltr8:ltr8-number")
    implementation("io.ltr8:ltr8-datetime")
    implementation("io.ltr8:ltr8-bytes")
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    // Java 21 is the baseline whichever JDK runs the build: javac refuses a language feature or an API newer than it.
    options.release.set(21)
    // -module: javac lints a module name with a component ending in a digit, and `ltr8` is the name.
    // -serial: no ltr8 library is meant to be serialized, so none declares a serialVersionUID.
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-module", "-Xlint:-serial"))
}

tasks.withType<Javadoc> {
    options.encoding = "UTF-8"
    // Every doclint group except `missing`: an obvious accessor is clearer undocumented than wrapped in a restatement
    // of its name. Gradle has no doclint setting, so the flag rides in the key and `-quiet` is a filler value.
    (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:all,-missing", "-quiet")
}

tasks.withType<Test> {
    useJUnitPlatform()
    // The conformance reader reads these as it runs, so a run is stale once the pin or the suite fetched has moved.
    inputs.file("SUITE_PIN").withPropertyName("suitePin").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files(fileTree(".suite")).withPropertyName("suite").withPathSensitivity(PathSensitivity.RELATIVE)
}

// Each jar is redistributed on its own, the sources and the Javadoc too, so each carries the terms it is under.
tasks.withType<Jar> {
    metaInf {
        from("LICENSE", "NOTICE")
    }
}

// Maven Central takes a release as one archive laid out as a Maven repository, uploaded whole. This directory is that
// layout, so the release is published here and zipped rather than sent to a remote repository.
val centralStaging = layout.buildDirectory.dir("central-staging")

publishing {
    repositories {
        maven {
            name = "centralStaging"
            url = uri(centralStaging)
        }
    }
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            // A dependency built from .deps/ is declared with no version, and the POM names the one it resolved to.
            versionMapping {
                allVariants {
                    fromResolutionResult()
                }
            }
            pom {
                name.set(project.name)
                description.set("The Structured Field Values of RFC 9651: Lists, Dictionaries and Items, read and written")
                url.set("https://github.com/ltr8-io/ltr8-http-structured-fields-java")
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    }
                }
                developers {
                    developer {
                        name.set("David Ryan")
                        organization.set("Litterat Pty Ltd")
                        organizationUrl.set("https://litterat.io/")
                    }
                }
                scm {
                    url.set("https://github.com/ltr8-io/ltr8-http-structured-fields-java")
                    connection.set("scm:git:https://github.com/ltr8-io/ltr8-http-structured-fields-java.git")
                    developerConnection.set("scm:git:ssh://git@github.com/ltr8-io/ltr8-http-structured-fields-java.git")
                }
                // The project's hub takes the issues of every port, so that a report is answered in each.
                issueManagement {
                    system.set("GitHub")
                    url.set("https://github.com/ltr8-io/ltr8-http-structured-fields/issues")
                }
            }
        }
    }
}

signing {
    // A key passed as a property (ORG_GRADLE_PROJECT_signingKey, ascii-armoured) serves a machine with no keyring;
    // without one the signer is the gpg on the path, so a private key need not leave its keyring.
    val signingKey = providers.gradleProperty("signingKey")
    if (signingKey.isPresent) {
        // A key with no passphrase is given the empty one: Gradle configures no signer at all for a null.
        useInMemoryPgpKeys(signingKey.get(), providers.gradleProperty("signingPassword").getOrElse(""))
    } else {
        useGpgCmd()
    }
    sign(publishing.publications["mavenJava"])
}

// Only Maven Central asks for signatures. Signing whenever a publication is published would make
// `publishToMavenLocal` need a key, on a contributor's machine and in CI.
tasks.withType<Sign>().configureEach {
    onlyIf("only the bundle for Maven Central is signed") { gradle.taskGraph.hasTask(":centralBundle") }
}

val emptyCentralStaging = tasks.register<Delete>("emptyCentralStaging") {
    delete(centralStaging)
}

// The bundle is everything in the directory, so a version published there earlier would ride along with this one.
tasks.named("publishMavenJavaPublicationToCentralStagingRepository") {
    dependsOn(emptyCentralStaging)
}

tasks.register<Zip>("centralBundle") {
    group = "publishing"
    description = "Builds the signed archive of this version that Maven Central takes as an upload."
    dependsOn("publishMavenJavaPublicationToCentralStagingRepository")
    from(centralStaging)
    // The index of a repository's versions, which Maven Central keeps itself.
    exclude("**/maven-metadata.xml*")
    destinationDirectory.set(layout.buildDirectory.dir("central"))
    archiveClassifier.set("central-bundle")
}

// Maven Central refuses a snapshot only once it is uploaded, and a version left unset is no release either. Refusing
// here, before any task runs, keeps a signature from being made over a version that is not a release.
gradle.taskGraph.whenReady {
    val release = version.toString()
    if (hasTask(":centralBundle") && (release == Project.DEFAULT_VERSION || release.endsWith("-SNAPSHOT"))) {
        throw GradleException("$release is not a release version: Maven Central takes releases only")
    }
}
