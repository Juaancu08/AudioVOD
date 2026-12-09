import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.navigation.safeargs)
    alias(libs.plugins.apollo)
}

kotlin {
    jvmToolchain(21)
}

// AudioVOD: la firma de Reswitch. En este PC, privado/firma/firma.properties (la crea tools/crear-firma.ps1); en GitHub,
// el almacén y la contraseña llegan por RESWITCH_ALMACEN_ARCHIVO y RESWITCH_CONTRASENA (.github/workflows/publicar.yml).
// Sin ella no se compila la versión final: con otra firma, los aparatos no podrían actualizarse.
val firmaReswitch: Map<String, String>? = System.getenv("RESWITCH_ALMACEN_ARCHIVO")?.takeIf { it.isNotBlank() }?.let {
    mapOf("almacen" to it, "contrasena" to System.getenv("RESWITCH_CONTRASENA").orEmpty(), "alias" to "reswitch")
} ?: rootProject.file("../privado/firma/firma.properties").takeIf { it.exists() }?.let { f ->
    val p = Properties().apply { f.reader(Charsets.UTF_8).use { load(it) } }
    mapOf(
        "almacen" to File(f.parentFile, p.getProperty("almacen", "reswitch.jks")).path,
        "contrasena" to p.getProperty("contrasena", ""),
        "alias" to p.getProperty("alias", "reswitch"),
    )
}

// AudioVOD: la dirección del servidor va dentro de la app (docs/PLAN.md). En GitHub, del secreto RESWITCH_SERVIDOR
// (publicar.yml); en este PC, de privado/servidor.txt. Sin ella, la app no tiene servidor (salvo el enlace escondido de
// pruebas, GuardarServidorActivity). Nunca en git: el repositorio es público.
val servidorReswitch: String = (System.getenv("RESWITCH_SERVIDOR")?.takeIf { it.isNotBlank() }
    ?: rootProject.file("../privado/servidor.txt").takeIf { it.exists() }?.readText())?.trim()?.trimEnd('/').orEmpty()
require(servidorReswitch.isEmpty() || Regex("^https://[A-Za-z0-9.-]+(:[0-9]+)?$").matches(servidorReswitch)) {
    "La dirección del servidor (RESWITCH_SERVIDOR o privado/servidor.txt) tiene que ser https://dominio, sin nada detrás"
}

android {
    signingConfigs {
        getByName("debug") {
            keyAlias = "debug"
            keyPassword = "123456"
            storeFile = file("debug-keystore.jks")
            storePassword = "123456"
        }
        if (firmaReswitch != null) {
            create("reswitch") {
                storeFile = file(firmaReswitch.getValue("almacen"))
                storePassword = firmaReswitch.getValue("contrasena")
                keyAlias = firmaReswitch.getValue("alias")
                keyPassword = firmaReswitch.getValue("contrasena")
            }
        }
    }
    namespace = "com.github.andreyasadchy.xtra"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.mvrex.reswitch" // AudioVOD: el paquete de Reswitch (hasta la 0.2.3, com.audiovod.tv)
        minSdk = 24
        targetSdk = 37
        // AudioVOD: la versión sale del archivo VERSION de la raíz del repositorio (la misma para la extensión).
        // El número interno crece con ella y siempre supera al de Xtra (121), para poder instalar encima.
        val audiovodVersion = rootProject.file("../VERSION").takeIf { it.exists() }?.readText()?.trim() ?: "0.0.0"
        val partes = audiovodVersion.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        versionCode = 200000 + partes.getOrElse(0) { 0 } * 10000 + partes.getOrElse(1) { 0 } * 100 + partes.getOrElse(2) { 0 }
        versionName = audiovodVersion
        buildConfigField("String", "AUDIOVOD_VERSION", "\"$audiovodVersion\"")
        buildConfigField("String", "RESWITCH_SERVIDOR", "\"$servidorReswitch\"")
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-DEBUG"
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isShrinkResources = true
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("reswitch")
        }
    }
    buildFeatures {
        buildConfig = true
        compose = true
        viewBinding = true
    }
    androidResources {
        generateLocaleConfig = true
    }
    lint {
        disable += "ContentDescription"
    }
    // AudioVOD: en las pruebas del PC, Android (p. ej. Log) no hace nada en vez de fallar
    testOptions.unitTests.isReturnDefaultValues = true
    packaging.jniLibs.excludes.addAll(listOf(
        "lib/x86/libtranslate_jni.so",
        "lib/x86/liblanguage_id_l2c_jni.so",
        "lib/x86_64/libtranslate_jni.so",
        "lib/x86_64/liblanguage_id_l2c_jni.so",
        "lib/armeabi-v7a/libtranslate_jni.so",
        "lib/armeabi-v7a/liblanguage_id_l2c_jni.so",
    ))
}

dependencies {
    compileOnly("com.google.j2objc:j2objc-annotations:3.0.0") // OkHttpDataSource SettableFuture
    implementation("com.google.mlkit:language-id:17.0.6")
    implementation("com.google.mlkit:translate:17.0.3")

    implementation(libs.material)
    implementation(libs.markwon.core)
    implementation(libs.markwon.linkify)

    implementation(libs.activity)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.coordinatorlayout)
    implementation(libs.core)
    implementation(libs.fragment)
    implementation(libs.lifecycle.service)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)
    implementation(libs.paging.runtime)
    implementation(libs.preference.ktx)
    implementation(libs.recyclerview)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.room.paging)
    implementation(libs.swiperefreshlayout)
    implementation(libs.viewpager2)
    implementation(libs.webkit)
    implementation(libs.work.runtime)

    implementation(libs.cronet.api)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.conscrypt)
    implementation(libs.serialization.json)
    implementation(libs.apollo.api)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.ui)
    implementation(libs.media3.session)

    implementation(libs.coil)
    implementation(libs.coil.gif)
    implementation(libs.coil.okhttp)

    implementation(libs.glide)
    ksp(libs.glide.ksp)
    implementation(libs.glide.okhttp)
    implementation(libs.glide.webpdecoder)

    implementation(libs.coroutines)

    // AudioVOD: interfaz de tele
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3) // AudioVOD: pantallas del móvil en Material 3 Expressive
    implementation(libs.activity.compose)
    implementation(libs.coil.compose)

    // AudioVOD: pruebas en el PC de la lógica sin Android (app/src/test, las lanza tools/check.ps1)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

// AudioVOD: sin la firma de Reswitch, la versión final no se empaqueta (saldría sin firmar o con otra).
tasks.configureEach {
    if (name == "packageRelease") doFirst {
        if (firmaReswitch == null) throw GradleException(
            "Falta la firma de Reswitch: privado/firma/firma.properties (tools/crear-firma.ps1) o, en GitHub, " +
                "los secretos RESWITCH_ALMACEN y RESWITCH_CONTRASENA. Ver docs/HERRAMIENTAS.md."
        )
    }
}

apollo {
    @Suppress("ApolloEndpointNotConfigured")
    service("service") {
        packageName.set("com.github.andreyasadchy.xtra.graphql")
    }
}

// Delete large build log files from ~/.gradle/daemon/X.X/daemon-XXX.out.log
// Source: https://discuss.gradle.org/t/gradle-daemon-produces-a-lot-of-logs/9905
File("${project.gradle.gradleUserHomeDir.absolutePath}/daemon/${project.gradle.gradleVersion}").listFiles()?.forEach {
    if (it.name.endsWith(".out.log")) {
        // println("Deleting gradle log file: $it") // Optional debug output
        it.delete()
    }
}