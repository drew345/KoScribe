plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val startupExperimentArm = providers.gradleProperty("koscribeStartupArm").orElse("OFF").get()
require(startupExperimentArm in setOf("OFF", "HOLD", "COLLAPSE", "PANEL", "OVERLAY", "RESELECT", "REVIEW")) {
    "koscribeStartupArm must be OFF, HOLD, COLLAPSE, PANEL, OVERLAY, RESELECT, or REVIEW"
}
val visualTest = providers.gradleProperty("koscribeVisualTest").orElse("false").get()
require(visualTest == "true" || visualTest == "false") {
    "koscribeVisualTest must be true or false"
}
require(visualTest != "true" || startupExperimentArm == "REVIEW") {
    "koscribeVisualTest requires koscribeStartupArm=REVIEW"
}
val speechInput = providers.gradleProperty("koscribeSpeech").orElse("false").get()
require(speechInput == "true" || speechInput == "false") {
    "koscribeSpeech must be true or false"
}
require(speechInput != "true" || (startupExperimentArm == "REVIEW" && visualTest == "false")) {
    "koscribeSpeech requires secure REVIEW and koscribeVisualTest=false"
}
val translationInput = providers.gradleProperty("koscribeTranslation").orElse("false").get()
require(translationInput == "true" || translationInput == "false") {
    "koscribeTranslation must be true or false"
}
require(translationInput != "true" ||
    (speechInput == "true" && startupExperimentArm == "REVIEW" && visualTest == "false")) {
    "koscribeTranslation requires speech input, secure REVIEW, and koscribeVisualTest=false"
}
val autoInsert = providers.gradleProperty("koscribeAutoInsert").orElse("false").get()
require(autoInsert == "true" || autoInsert == "false") {
    "koscribeAutoInsert must be true or false"
}
require(autoInsert != "true" || (startupExperimentArm == "REVIEW" && visualTest == "false")) {
    "koscribeAutoInsert requires secure REVIEW and koscribeVisualTest=false"
}
val karrotServiceProbe = providers.gradleProperty("koscribeKarrotServiceProbe").orElse("false").get()
require(karrotServiceProbe == "true" || karrotServiceProbe == "false") {
    "koscribeKarrotServiceProbe must be true or false"
}
require(karrotServiceProbe != "true" ||
    (startupExperimentArm == "REVIEW" && visualTest == "false")) {
    "koscribeKarrotServiceProbe requires secure REVIEW and koscribeVisualTest=false"
}
val karrotEmptyConnectionProbe = providers.gradleProperty("koscribeKarrotEmptyConnectionProbe")
    .orElse("false").get()
require(karrotEmptyConnectionProbe == "true" || karrotEmptyConnectionProbe == "false") {
    "koscribeKarrotEmptyConnectionProbe must be true or false"
}
require(karrotEmptyConnectionProbe != "true" ||
    (startupExperimentArm == "REVIEW" && visualTest == "false")) {
    "koscribeKarrotEmptyConnectionProbe requires secure REVIEW and koscribeVisualTest=false"
}
val karrotNoReadProbe = providers.gradleProperty("koscribeKarrotNoReadProbe").orElse("false").get()
require(karrotNoReadProbe == "true" || karrotNoReadProbe == "false") {
    "koscribeKarrotNoReadProbe must be true or false"
}
require(karrotNoReadProbe != "true" ||
    (startupExperimentArm == "REVIEW" && visualTest == "false")) {
    "koscribeKarrotNoReadProbe requires secure REVIEW and koscribeVisualTest=false"
}
val reviewSurfaceProbe = providers.gradleProperty("koscribeReviewSurfaceProbe").orElse("OFF").get()
val stableOverlayAuto = providers.gradleProperty("koscribeStableOverlayAuto").orElse("false").get()
val relativeEmptyInsert = providers.gradleProperty("koscribeRelativeEmptyInsert").orElse("false").get()
val relativeEmptyReplay = providers.gradleProperty("koscribeRelativeEmptyReplay").orElse("false").get()
require(relativeEmptyReplay in setOf("true", "false"))
val relativeEmptyCompare = providers.gradleProperty("koscribeRelativeEmptyCompare").orElse("false").get()
require(relativeEmptyCompare in setOf("true", "false"))
require(relativeEmptyCompare != "true" || relativeEmptyReplay == "true") {
    "Relative empty comparison requires the no-write relative empty replay"
}
val karrotReadOnlyDecision = providers.gradleProperty("koscribeKarrotReadOnlyDecision").orElse("false").get()
require(karrotReadOnlyDecision in setOf("true", "false")) {
    "koscribeKarrotReadOnlyDecision must be true or false"
}
val readOnlyDecisionTarget = providers.gradleProperty("koscribeReadOnlyDecisionTarget")
    .orElse("KARROT").get()
require(readOnlyDecisionTarget in setOf("KARROT", "CHATGPT", "GMAIL")) {
    "koscribeReadOnlyDecisionTarget must be KARROT, CHATGPT, or GMAIL"
}
require(readOnlyDecisionTarget == "KARROT" || karrotReadOnlyDecision == "true") {
    "ChatGPT and Gmail read-only targets require the isolated read-only decision arm"
}
val karrotManualTrial = providers.gradleProperty("koscribeKarrotManualTrial").orElse("false").get()
require(karrotManualTrial in setOf("true", "false")) {
    "koscribeKarrotManualTrial must be true or false"
}
val instagramReviewNoWrite = providers.gradleProperty("koscribeInstagramReviewNoWrite").orElse("false").get()
require(instagramReviewNoWrite in setOf("true", "false")) {
    "koscribeInstagramReviewNoWrite must be true or false"
}
val instagramEnglishPreview = providers.gradleProperty("koscribeInstagramEnglishPreview").orElse("false").get()
require(instagramEnglishPreview in setOf("true", "false")) {
    "koscribeInstagramEnglishPreview must be true or false"
}
val manualCompatibility = providers.gradleProperty("koscribeManualCompatibility").orElse("false").get()
require(manualCompatibility in setOf("true", "false")) {
    "koscribeManualCompatibility must be true or false"
}
val manualCompatibilityFixture = providers.gradleProperty("koscribeManualCompatibilityFixture")
    .orElse("false").get()
require(manualCompatibilityFixture in setOf("true", "false")) {
    "koscribeManualCompatibilityFixture must be true or false"
}
val quietDailyReview = startupExperimentArm == "REVIEW" && speechInput == "true" &&
    translationInput == "true" && reviewSurfaceProbe == "OFF" && stableOverlayAuto == "false" &&
    relativeEmptyInsert == "false" && relativeEmptyReplay == "false" &&
    relativeEmptyCompare == "false" && karrotReadOnlyDecision == "false" &&
    karrotManualTrial == "false" && instagramReviewNoWrite == "false" &&
    listOf(visualTest, autoInsert, karrotServiceProbe, karrotEmptyConnectionProbe,
        karrotNoReadProbe).all { it == "false" }
// The established quiet daily REVIEW flags select this writer; explicit OFF still wins.
val karrotReviewedInsert = providers.gradleProperty("koscribeKarrotReviewedInsert")
    .orElse(if (quietDailyReview) "DAILY_BOTH" else "OFF").get()
require(karrotReviewedInsert in setOf("OFF", "FIXTURE", "KARROT", "DAILY", "DAILY_BOTH", "EN_FIXTURE", "CHATGPT_EN", "CHATGPT_SPEECH")) {
    "koscribeKarrotReviewedInsert must be OFF, FIXTURE, KARROT, DAILY, DAILY_BOTH, EN_FIXTURE, CHATGPT_EN, or CHATGPT_SPEECH"
}
val focusedEmptyFixture = providers.gradleProperty("koscribeFocusedEmptyFixture").orElse("false").get()
require(focusedEmptyFixture in setOf("true", "false")) {
    "koscribeFocusedEmptyFixture must be true or false"
}
require(focusedEmptyFixture != "true" || karrotReviewedInsert == "FIXTURE") {
    "Focused empty editor checks require the signed, API-free reviewed FIXTURE"
}
require(karrotReviewedInsert == "OFF" || (startupExperimentArm == "REVIEW" &&
    reviewSurfaceProbe == "OFF" && stableOverlayAuto == "false" &&
    relativeEmptyInsert == "false" && relativeEmptyReplay == "false" &&
    relativeEmptyCompare == "false" && karrotReadOnlyDecision == "false" &&
    karrotManualTrial == "false" && instagramReviewNoWrite == "false" &&
    listOf(visualTest, autoInsert, karrotServiceProbe, karrotEmptyConnectionProbe,
        karrotNoReadProbe).all { it == "false" } &&
    (karrotReviewedInsert !in setOf("FIXTURE", "EN_FIXTURE", "CHATGPT_EN") ||
        (speechInput == "false" && translationInput == "false")) &&
    (karrotReviewedInsert != "CHATGPT_SPEECH" ||
        (speechInput == "true" && translationInput == "false")) &&
    (karrotReviewedInsert !in setOf("KARROT", "DAILY", "DAILY_BOTH") ||
        (speechInput == "true" && translationInput == "true")))) {
    "Reviewed Insert requires isolated secure REVIEW; fixture/ChatGPT EN modes are API-free, ChatGPT speech uses speech only, and KARROT/DAILY use speech/translation"
}
require(instagramEnglishPreview != "true" ||
    (quietDailyReview && karrotReviewedInsert == "DAILY_BOTH")) {
    "Instagram English preview requires the secure daily REVIEW speech, translation, and DAILY_BOTH writer configuration"
}
require(manualCompatibility != "true" ||
    (quietDailyReview && karrotReviewedInsert == "DAILY_BOTH" &&
        instagramEnglishPreview == "true")) {
    "Manual compatibility requires secure daily REVIEW, speech, translation, DAILY_BOTH, and Instagram English preview"
}
require(manualCompatibilityFixture != "true" ||
    (startupExperimentArm == "REVIEW" && reviewSurfaceProbe == "OFF" &&
        stableOverlayAuto == "false" && relativeEmptyInsert == "false" &&
        relativeEmptyReplay == "false" && relativeEmptyCompare == "false" &&
        karrotReadOnlyDecision == "false" && karrotManualTrial == "false" &&
        instagramReviewNoWrite == "false" && instagramEnglishPreview == "false" &&
        manualCompatibility == "false" && karrotReviewedInsert == "OFF" &&
        listOf(visualTest, speechInput, translationInput, autoInsert, karrotServiceProbe,
            karrotEmptyConnectionProbe, karrotNoReadProbe).all { it == "false" })) {
    "Manual compatibility fixture requires API-free secure REVIEW with writers, probes, and other experiments off"
}
require(instagramReviewNoWrite != "true" || (startupExperimentArm == "REVIEW" &&
    reviewSurfaceProbe == "OFF" && stableOverlayAuto == "false" &&
    relativeEmptyInsert == "false" && relativeEmptyReplay == "false" &&
    relativeEmptyCompare == "false" && karrotReadOnlyDecision == "false" &&
    karrotManualTrial == "false" &&
    listOf(visualTest, speechInput, translationInput, autoInsert, karrotServiceProbe,
        karrotEmptyConnectionProbe, karrotNoReadProbe).all { it == "false" })) {
    "Instagram review observation requires API-free REVIEW with every other experiment and destination writer disabled"
}
require(karrotManualTrial != "true" || (startupExperimentArm == "REVIEW" &&
    reviewSurfaceProbe == "OFF" && stableOverlayAuto == "false" &&
    relativeEmptyInsert == "false" && relativeEmptyReplay == "false" &&
    relativeEmptyCompare == "false" && karrotReadOnlyDecision == "false" &&
    listOf(visualTest, speechInput, translationInput, autoInsert, karrotServiceProbe,
        karrotEmptyConnectionProbe, karrotNoReadProbe).all { it == "false" })) {
    "Karrot manual trial requires API-free secure REVIEW with every other experiment disabled"
}
require(karrotReadOnlyDecision != "true" || (relativeEmptyReplay == "true" &&
    relativeEmptyCompare == "false" && startupExperimentArm == "OFF" &&
    reviewSurfaceProbe == "OFF" && stableOverlayAuto == "false" && relativeEmptyInsert == "false" &&
    listOf(visualTest, speechInput, translationInput, autoInsert, karrotServiceProbe,
        karrotEmptyConnectionProbe, karrotNoReadProbe).all { it == "false" })) {
    "Karrot read-only decision requires replay with OFF startup, no comparison, and every writer/other experiment disabled"
}
require(relativeEmptyReplay != "true" || (startupExperimentArm == "OFF" &&
    reviewSurfaceProbe == "OFF" && stableOverlayAuto == "false" && relativeEmptyInsert == "false" &&
    listOf(visualTest, speechInput, translationInput, autoInsert, karrotServiceProbe,
        karrotEmptyConnectionProbe, karrotNoReadProbe).all { it == "false" })) {
    "Relative empty replay requires OFF, API-free, and every writer/other experiment disabled"
}
require(relativeEmptyInsert in setOf("true", "false"))
require(relativeEmptyInsert != "true" || (startupExperimentArm == "REVIEW" &&
    reviewSurfaceProbe == "OFF" && stableOverlayAuto == "false" &&
    listOf(visualTest, speechInput, translationInput, autoInsert, karrotServiceProbe,
        karrotEmptyConnectionProbe, karrotNoReadProbe).all { it == "false" })) {
    "Relative empty insertion requires secure API-free REVIEW with other experiments disabled"
}
require(stableOverlayAuto in setOf("true", "false"))
require(stableOverlayAuto != "true" || (startupExperimentArm == "REVIEW" && reviewSurfaceProbe == "OFF" &&
    listOf(visualTest, speechInput, translationInput, autoInsert, karrotServiceProbe,
        karrotEmptyConnectionProbe, karrotNoReadProbe).all { it == "false" })) {
    "Stable overlay sample requires secure REVIEW with other experiments disabled"
}
require(reviewSurfaceProbe in setOf("OFF", "ACTIVITY", "OVERLAY")) {
    "koscribeReviewSurfaceProbe must be OFF, ACTIVITY, or OVERLAY"
}
require(reviewSurfaceProbe == "OFF" || (startupExperimentArm == "REVIEW" &&
    listOf(visualTest, speechInput, translationInput, autoInsert, karrotServiceProbe,
        karrotEmptyConnectionProbe, karrotNoReadProbe).all { it == "false" })) {
    "Review surface probe requires secure REVIEW with every other experiment disabled"
}

android {
    namespace = "com.koscribe.prototype"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.koscribe.prototype"
        minSdk = 33
        targetSdk = 36
        versionCode = 2
        versionName = "0.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures { buildConfig = true }
    buildTypes {
        getByName("debug") {
            buildConfigField("String", "STARTUP_EXPERIMENT_ARM", "\"$startupExperimentArm\"")
            buildConfigField("boolean", "VISUAL_TEST", visualTest)
            buildConfigField("boolean", "SPEECH_INPUT", speechInput)
            buildConfigField("boolean", "TRANSLATION_INPUT", translationInput)
            buildConfigField("boolean", "AUTO_INSERT", autoInsert)
            buildConfigField("boolean", "KARROT_SERVICE_PROBE", karrotServiceProbe)
            buildConfigField("boolean", "KARROT_EMPTY_CONNECTION_PROBE", karrotEmptyConnectionProbe)
            buildConfigField("boolean", "KARROT_NO_READ_PROBE", karrotNoReadProbe)
            buildConfigField("String", "REVIEW_SURFACE_PROBE", "\"$reviewSurfaceProbe\"")
            buildConfigField("boolean", "STABLE_OVERLAY_AUTO", stableOverlayAuto)
            buildConfigField("boolean", "RELATIVE_EMPTY_INSERT", relativeEmptyInsert)
            buildConfigField("String", "KARROT_REVIEWED_INSERT_TARGET", "\"$karrotReviewedInsert\"")
            buildConfigField("boolean", "RELATIVE_EMPTY_REPLAY", relativeEmptyReplay)
            buildConfigField("boolean", "RELATIVE_EMPTY_COMPARE", relativeEmptyCompare)
            buildConfigField("boolean", "KARROT_READ_ONLY_DECISION", karrotReadOnlyDecision)
            buildConfigField("String", "READ_ONLY_DECISION_TARGET", "\"$readOnlyDecisionTarget\"")
            buildConfigField("boolean", "KARROT_MANUAL_TRIAL", karrotManualTrial)
            buildConfigField("boolean", "INSTAGRAM_REVIEW_NO_WRITE", instagramReviewNoWrite)
            buildConfigField("boolean", "INSTAGRAM_ENGLISH_PREVIEW",
                if (manualCompatibilityFixture == "true") "true" else instagramEnglishPreview)
            buildConfigField("boolean", "MANUAL_COMPATIBILITY",
                if (manualCompatibilityFixture == "true") "true" else manualCompatibility)
            buildConfigField("boolean", "MANUAL_COMPATIBILITY_FIXTURE", manualCompatibilityFixture)
            buildConfigField("boolean", "FOCUSED_EMPTY_FIXTURE", focusedEmptyFixture)
        }
        getByName("release") {
            buildConfigField("String", "STARTUP_EXPERIMENT_ARM", "\"OFF\"")
            buildConfigField("boolean", "VISUAL_TEST", "false")
            buildConfigField("boolean", "SPEECH_INPUT", "false")
            buildConfigField("boolean", "TRANSLATION_INPUT", "false")
            buildConfigField("boolean", "AUTO_INSERT", "false")
            buildConfigField("boolean", "KARROT_SERVICE_PROBE", "false")
            buildConfigField("boolean", "KARROT_EMPTY_CONNECTION_PROBE", "false")
            buildConfigField("boolean", "KARROT_NO_READ_PROBE", "false")
            buildConfigField("String", "REVIEW_SURFACE_PROBE", "\"OFF\"")
            buildConfigField("boolean", "STABLE_OVERLAY_AUTO", "false")
            buildConfigField("boolean", "RELATIVE_EMPTY_INSERT", "false")
            buildConfigField("String", "KARROT_REVIEWED_INSERT_TARGET", "\"OFF\"")
            buildConfigField("boolean", "RELATIVE_EMPTY_REPLAY", "false")
            buildConfigField("boolean", "RELATIVE_EMPTY_COMPARE", "false")
            buildConfigField("boolean", "KARROT_READ_ONLY_DECISION", "false")
            buildConfigField("String", "READ_ONLY_DECISION_TARGET", "\"OFF\"")
            buildConfigField("boolean", "KARROT_MANUAL_TRIAL", "false")
            buildConfigField("boolean", "INSTAGRAM_REVIEW_NO_WRITE", "false")
            buildConfigField("boolean", "INSTAGRAM_ENGLISH_PREVIEW", "false")
            buildConfigField("boolean", "MANUAL_COMPATIBILITY", "false")
            buildConfigField("boolean", "MANUAL_COMPATIBILITY_FIXTURE", "false")
            buildConfigField("boolean", "FOCUSED_EMPTY_FIXTURE", "false")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
