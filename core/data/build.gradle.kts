plugins {
    alias(libs.plugins.pek.android.library)
}

android {
    namespace = "az.pekstudios.pekapex.core.data"
}

dependencies {
    api(projects.core.model)

    // Brings Gson.
    implementation(libs.retrofit.converter.gson)

    testImplementation(libs.truth)
}
