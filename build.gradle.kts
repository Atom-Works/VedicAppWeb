plugins {
    kotlin("jvm") version "2.2.21"
    kotlin("plugin.spring") version "2.2.21"
    kotlin("plugin.serialization") version "2.2.21"
    id("org.springframework.boot") version "4.1.3"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.telugupanchangam"
version = "0.1.0"

val vedicAppDir = gradle.extra["vedicAppDir"] as File
val appMain = vedicAppDir.resolve("app/src/main")

// Keep the engine's build output inside this project, so a web build never touches the Android project's build folders.
project(":engine") { layout.buildDirectory.set(rootProject.layout.buildDirectory.dir("engine-module")) }

java { toolchain { languageVersion.set(JavaLanguageVersion.of(17)) } }
kotlin { compilerOptions { freeCompilerArgs.add("-Xjsr305=strict") } }

// App files with no Android imports are compiled into the website as they are (one source of truth).
val sharedKotlin by tasks.registering(Sync::class) {
    from(appMain.resolve("kotlin")) {
        include("com/telugupanchangam/app/core/ui/Format.kt")
        include("com/telugupanchangam/app/core/special/DaySpecials.kt")
        include("com/telugupanchangam/app/feature/services/vastu/VastuZones.kt")
    }
    into(layout.buildDirectory.dir("shared-kotlin"))
}
sourceSets.main { kotlin.srcDir(sharedKotlin) }

// The app's city list, Telugu font, pooja/book guides and policy text, taken from the Android project at build time —
// one source of truth, so a change made in the app's assets shows up here on the next build.
tasks.processResources {
    from(appMain.resolve("assets/cities.tsv")) { into("shared") }
    from(appMain.resolve("res/font")) { into("static/fonts") }
    from(appMain.resolve("assets/pujas.json")) { into("shared") }
    from(appMain.resolve("assets/books.json")) { into("shared") }
    from(appMain.resolve("assets/astro_rules.txt")) { into("shared") }
    from(appMain.resolve("assets/privacy_policy.md")) { into("shared") }
    from(appMain.resolve("assets/terms_of_use.md")) { into("shared") }
}

dependencies {
    implementation(project(":engine"))

    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.commonmark:commonmark:0.33.0")
    // Draws the "scan to download" QR code from the published release.
    implementation("com.google.zxing:core:3.5.3")
    // Purohit directory/booking: the same Firestore project the Android app writes to, so this dashboard
    // sees exactly what the app does. See FirestoreConfig for how the service account is supplied.
    implementation("com.google.firebase:firebase-admin:9.12.0")
    implementation("org.flywaydb:flyway-mysql")
    runtimeOnly("com.mysql:mysql-connector-j")
    // In-memory database for the "demo" profile (bootRun only) and for tests. It is not packed into the release jar.
    developmentOnly("com.h2database:h2")
    testRuntimeOnly("com.h2database:h2")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    systemProperty("file.encoding", "UTF-8")
}
