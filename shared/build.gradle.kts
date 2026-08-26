plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.apollo)
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
            freeCompilerArgs.addAll(
                "-opt-in=androidx.compose.foundation.style.ExperimentalFoundationStyleApi",
                "-opt-in=androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi",
                "-opt-in=androidx.compose.material3.adaptive.navigationsuite.ExperimentalMaterial3AdaptiveNavigationSuiteApi",
                "-opt-in=androidx.compose.foundation.layout.ExperimentalGridApi"
            )
        }
    }

    
    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "SharedApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.androidx.palette.ktx)

            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
            
            implementation(libs.kotlinx.serialization.json)
        }
        
        commonTest.dependencies {
            implementation(libs.androidx.palette.ktx)

            implementation(kotlin("test"))
        }

        androidMain.dependencies {
            // Jetcaster dependencies
            implementation("androidx.room:room-ktx:2.8.4")
            implementation("androidx.room:room-runtime:2.8.4")
            implementation("androidx.window:window:1.3.0")
            implementation("androidx.window:window-core:1.3.0")
            implementation("com.rometools:rome-modules:2.1.0")
            implementation("com.rometools:rome:2.1.0")
            implementation("androidx.compose.material3.adaptive:adaptive:1.0.0")
            implementation("androidx.compose.material3.adaptive:adaptive-layout:1.0.0")
            implementation("androidx.compose.material3.adaptive:adaptive-navigation:1.0.0")
            implementation("androidx.compose.material3:material3-adaptive-navigation-suite:1.3.0-beta05")
            implementation("androidx.activity:activity-compose:1.9.1")
            implementation("androidx.metrics:metrics-performance:1.0.0-beta01")
            implementation("androidx.profileinstaller:profileinstaller:1.3.1")
            implementation("androidx.tracing:tracing:1.2.0")

            implementation(libs.androidx.palette.ktx)
            implementation(libs.kotlinx.collections.immutable)

            implementation(libs.mwdat.core)
            implementation(libs.mwdat.camera)
            implementation(libs.mwdat.display)
            implementation(libs.liquidglass)
            implementation(libs.androidx.xr.glimmer)
            implementation(libs.androidx.xr.projected)
            implementation(kotlin("reflect"))

            implementation(libs.androidx.foundation)
            implementation(libs.androidx.compose.material.icons.extended)

            implementation(libs.google.material)
            implementation(libs.googleid.library)
            implementation(libs.androidx.identity)
            implementation(libs.androidx.identity.play)
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.lifecycle.runtime.ktx)
            implementation(libs.androidx.activity.compose)
            
            implementation(libs.androidx.compose.ui.tooling.preview)
            
            implementation(libs.androidx.navigation3.runtime)
            implementation(libs.androidx.navigation3.ui)
            implementation(libs.androidx.lifecycle.viewmodel.navigation3)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.adaptive.navigation3)
            implementation(libs.androidx.navigation.compose)
            implementation(libs.androidx.hilt.navigation.compose)
            implementation(libs.androidx.compose.material3.adaptive)
            implementation(libs.androidx.compose.material3.adaptive.layout)
            implementation(libs.androidx.compose.material3.adaptive.navigation)
            implementation(libs.androidx.compose.material3.adaptive.navigation.suite)

            implementation(libs.spotify.auth)
            implementation(libs.retrofit.core)
            implementation(libs.retrofit.gson)
            implementation(libs.okhttp.sse)
            implementation(libs.glide.core)
            implementation(libs.coil.compose)

            implementation(libs.androidx.camera.core)
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.lifecycle)
            implementation(libs.androidx.camera.view)
            implementation(libs.androidx.camera.compose)
            implementation(libs.androidx.camera.extensions)

            implementation(libs.apollo.runtime)
            implementation(libs.kotlinx.coroutines.play.services)

            implementation(libs.supabase.auth)
            implementation(libs.supabase.postgrest)
            implementation(libs.supabase.realtime)
            implementation(libs.supabase.functions)
            implementation(libs.ktor.client.okhttp)

            implementation(libs.timber)
            implementation(libs.hilt.android)
            implementation(libs.androidx.appfunctions)
            implementation(libs.androidx.appfunctions.service)
            
            implementation("com.google.accompanist:accompanist-adaptive:0.37.3")
            implementation("com.google.accompanist:accompanist-permissions:0.37.3")
            
            
            // Engage SDK & WorkManager
            implementation(libs.engage.core)
            implementation(libs.androidx.work.runtime.ktx)
            implementation(libs.play.services.location)
            implementation(libs.recaptcha)
            
            // Media3
            implementation(libs.media3.exoplayer)
            implementation(libs.media3.session)
            implementation(libs.media3.ui)
            implementation(libs.media3.ui.compose)
            implementation(libs.media3.ui.compose.material3)
            
            // Google Play Billing
            implementation(libs.android.billing)
        }
        
        val androidUnitTest = getByName("androidUnitTest") {
            dependencies {
                implementation(libs.junit)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.mockk)
                implementation(libs.robolectric)
                implementation(libs.mwdat.mockdevice)
                implementation(libs.androidx.test.ext.junit)
                implementation(libs.androidx.compose.ui.test.junit4)
                implementation(libs.hilt.testing)
                implementation(libs.androidx.compose.ui.test.manifest)
                implementation(libs.roborazzi.main)
                implementation(libs.roborazzi.compose)
                implementation(libs.roborazzi.junit)
            }
        }
    }
}

android {
    namespace = "com.musically.studio.shared"
    compileSdk = 37

    defaultConfig {
        minSdk = 34
        buildConfigField("String", "WS_BASE_URL", "\"wss://musically-studio.web.app/api/music/ws\"")
    }

    buildTypes {
        debug {
            buildConfigField("String", "SUPABASE_URL", "\"http://10.0.2.2:54321\"")
            buildConfigField("String", "SUPABASE_GRAPHQL_URL", "\"http://10.0.2.2:54321/graphql/v1\"")
            buildConfigField("String", "SUPABASE_ANON_KEY", "\"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZS1kZW1vIiwicm9sZSI6ImFub24iLCJleHAiOjE5ODM4MTI5OTZ9.CRXP1A7WOeoJeXxjNni43kdQwgnWNReilDMblYTn_I0\"")
        }
        release {
            buildConfigField("String", "SUPABASE_URL", "\"https://crcvhdwxcjqpxxaezjna.supabase.co\"")
            buildConfigField("String", "SUPABASE_GRAPHQL_URL", "\"https://crcvhdwxcjqpxxaezjna.supabase.co/graphql/v1\"")
            buildConfigField("String", "SUPABASE_ANON_KEY", "\"sb_publishable_pEqE2BD2iBKp-s-kFrBLkg_cr2uJkpS\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.palette.ktx)

    add("kspAndroid", libs.hilt.compiler)
    add("kspAndroid", libs.androidx.appfunctions.compiler)
}
ksp {
    // Aggregation is handled by the :app module to avoid duplicate class collisions
}

apollo {
    service("service") {
        packageName.set("com.musically.studio.data.graphql")
        introspection {
            endpointUrl.set("http://127.0.0.1:54321/graphql/v1")
            headers.put("apikey", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZS1kZW1vIiwicm9sZSI6ImFub24iLCJleHAiOjE5ODM4MTI5OTZ9.CRXP1A7WOeoJeXxjNni43kdQwgnWNReilDMblYTn_I0")
            schemaFile.set(file("src/commonMain/graphql/schema.graphqls"))
        }
    }
}
