import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import gd.buildlogic.AndroidConfig
import gd.buildlogic.configureCommonKotlinCompileOptions
import gd.buildlogic.configureKmpLibrary
import gd.buildlogic.libs
import gd.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

@Suppress("unused")
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            configureCommonKotlinCompileOptions()

            with(pluginManager) {
                apply(libs.pluginId("kotlin-multiplatform"))
                apply(libs.pluginId("android-library"))
                apply("gd.spotless")
            }

            extensions.configure<KotlinMultiplatformExtension> {
                configureKmpLibrary()
                explicitApi()

                @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
                abiValidation {
                    filters {
                        exclude {
                            annotatedWith.add("io.github.arthurkun.generic.datastore.core.InternalGenericDatastoreApi")
                        }
                    }
                }

                applyDefaultHierarchyTemplate()

                targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
                    compileSdk {
                        version = release(AndroidConfig.COMPILE_SDK) {
                            minorApiLevel = AndroidConfig.COMPILE_SDK_MINOR
                        }
                    }
                    minSdk = AndroidConfig.MIN_SDK
                }

                iosArm64()
                iosSimulatorArm64()

                jvm()

                compilerOptions {
                    freeCompilerArgs.addAll(
                        "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
                        "-Xexpect-actual-classes",
                        "-opt-in=io.github.arthurkun.generic.datastore.core.InternalGenericDatastoreApi",
                    )
                }
            }
        }
    }
}
