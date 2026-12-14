plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.skie) apply false
    id("arclight.design.system")
}

designSystem {
    tokens = layout.projectDirectory.file("design/tokens.json")
    icons = layout.projectDirectory.dir("design/icons")
    composePackage = "studio.gooofy.arclight.ui.theme"
    composeDirectory = layout.projectDirectory.dir("ui-compose/src/commonMain/kotlin/studio/gooofy/arclight/ui/theme")
    swiftFile = layout.projectDirectory.file("appleApp/Arclight/Theme/Tokens.swift")
    xcassetsIconsDirectory = layout.projectDirectory.dir("appleApp/Arclight/Assets.xcassets/Icons")
}
