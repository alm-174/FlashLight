plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.flashlight"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.flashlight"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            manifestPlaceholders["fb_auto_log"] = "false"
        }
        release {
            manifestPlaceholders["fb_auto_log"] = "true"
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    flavorDimensions += "default"
    productFlavors {
        create("appDebug") {
            dimension = "default"
            manifestPlaceholders["ad_app_id"] = "ca-app-pub-3940256099942544~3347511713"
            buildConfigField("String", "native_splash", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_splash_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_splash", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_splash_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_full_splash", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_full_splash_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "app_open_resume", "\"ca-app-pub-3940256099942544/9257395921\"")
            buildConfigField("String", "native_language", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_select", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_select_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd1", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd1_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd2", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd2_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd3", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd3_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd4", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd4_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd12_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd12_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd23_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd23_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd34_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd34_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_start", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_start_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_permission", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_permission_select", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_home", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_home_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_custom", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_feature", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_card_select_app", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_all", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "banner_collap_edit", "\"ca-app-pub-3940256099942544/2014213617\"")
            buildConfigField("String", "inter_back", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_full_after_inter", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "reward_function", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "reward_function_2f", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "inter_play", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_apply", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_apply_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_click", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_setting", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("Boolean", "build_debug", "true")
        }
        create("appProduct") {
            dimension = "default"
            manifestPlaceholders["ad_app_id"] = "ca-app-pub-3940256099942544~3347511713"
            buildConfigField("String", "native_splash", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_splash_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_splash", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_splash_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_full_splash", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_full_splash_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "app_open_resume", "\"ca-app-pub-3940256099942544/9257395921\"")
            buildConfigField("String", "native_language", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_select", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_language_select_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd1", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd1_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd2", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd2_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd3", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd3_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd4", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd4_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd12_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd12_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd23_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd23_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd34_full", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_obd34_full_2f", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_start", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_start_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_permission", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_permission_select", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "inter_home", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_home_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_custom", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_feature", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_card_select_app", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "native_all", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "banner_collap_edit", "\"ca-app-pub-3940256099942544/2014213617\"")
            buildConfigField("String", "inter_back", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "native_full_after_inter", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "reward_function", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "reward_function_2f", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "inter_play", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_apply", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_apply_2f", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_click", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "inter_setting", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("Boolean", "build_debug", "false")
        }
    }
}

dependencies {

    implementation(project(":ads"))
    implementation("com.adjust.sdk:adjust-android:5.5.0")
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.generativeai)
    implementation(libs.material)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.coil)
    implementation(libs.androidx.browser)
    implementation(libs.play.review.ktx)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    implementation(libs.play.services.ads)
    implementation("com.facebook.shimmer:shimmer:0.5.0")

    val cameraxVersion = "1.4.1"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")   // chứa PreviewView

    implementation(platform(libs.firebase.bom))
    implementation("com.google.firebase:firebase-config")
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")

    implementation("com.facebook.android:facebook-android-sdk:18.1.3")
}
