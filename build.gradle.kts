import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.artifact.ArtifactTransformationRequest
import com.infinity.kairos.build.VersionManager
import java.io.File
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.sqldelight)
}

abstract class VersionedApkTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val inputDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:Input
    abstract val versionName: Property<String>

    @get:Input
    abstract val gitRevision: Property<String>

    @get:Internal
    abstract val transformationRequest: Property<ArtifactTransformationRequest<VersionedApkTask>>

    @TaskAction
    fun versionApks() {
        val outputDir = outputDirectory.get().asFile
        outputDir.deleteRecursively()
        if (!outputDir.mkdirs() && !outputDir.isDirectory) {
            throw GradleException("Could not create APK output directory: $outputDir")
        }

        transformationRequest.get().submit(this) { artifact ->
            val source = File(artifact.outputFile)
            val target = File(
                outputDir,
                "Kairos-v${versionName.get()}-${gitRevision.get()}.apk",
            )
            source.copyTo(target, overwrite = true)
            target
        }
    }
}

val appVersion = VersionManager.load(
    projectDir = rootDir,
    gitHashOverride = providers.gradleProperty("gitHash").orNull,
)

group = "com.infinity.kairos"
version = appVersion.name

kotlin {
    jvm()
    androidTarget()
    iosArm64()
    iosSimulatorArm64()
    jvmToolchain(21)

    targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget>().configureEach {
        binaries.framework {
            baseName = "KairosKit"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.tyme4kt)
            implementation(libs.sqldelight.runtime)
            implementation(libs.filekit.dialogs.compose)
            implementation(libs.sqldelight.coroutines)
            implementation(compose.runtime)
            implementation(compose.animation)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)
        }
        androidMain.dependencies {
            implementation(libs.activity.compose)
            implementation(libs.sqldelight.android.driver)
        }
        iosMain.dependencies {
            implementation(libs.sqldelight.native.driver)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

android {
    namespace = "com.infinity.kairos"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.infinity.kairos"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersion.code
        versionName = appVersion.androidVersionName
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.versionName.set(appVersion.androidVersionName)
        }

        val versionedApkTask = tasks.register<VersionedApkTask>(
            "version${variant.name.replaceFirstChar { it.titlecase() }}Apk",
        ) {
            versionName.set(appVersion.name)
            gitRevision.set(appVersion.gitRevision)
        }

        val transformationRequest = variant.artifacts
            .use(versionedApkTask)
            .wiredWithDirectories(
                VersionedApkTask::inputDirectory,
                VersionedApkTask::outputDirectory,
            )
            .toTransformMany(SingleArtifact.APK)
        versionedApkTask.configure {
            this.transformationRequest.set(transformationRequest)
        }
    }
}

tasks.register("printAppVersion") {
    group = "help"
    description = "Prints the app version and Git revision used for Android builds."
    doLast {
        logger.lifecycle("Kairos ${appVersion.androidVersionName} (${appVersion.code})")
    }
}

sqldelight {
    databases {
        create("KairosDatabase") {
            packageName.set("com.infinity.kairos.data.db")
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
            verifyMigrations.set(true)
        }
    }
}
