package com.example.data.local

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import com.example.BuildConfig
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

data class ApkLicenseInfo(
    val applicationId: String,
    val versionName: String,
    val versionCode: Int,
    val buildType: String,
    val isDebugBuild: Boolean,
    val isSigned: Boolean,
    val sha256Fingerprint: String,
    val sha1Fingerprint: String,
    val certificateSubject: String,
    val installerPackage: String?,
    val isGooglePlayInstall: Boolean
)

data class OpenSourceLibraryNotice(
    val name: String,
    val license: String,
    val description: String
)

object ApkLicenseInspector {

    val openSourceLibraries: List<OpenSourceLibraryNotice> = listOf(
        OpenSourceLibraryNotice(
            name = "Jetpack Compose & Material 3",
            license = "Apache-2.0",
            description = "Declarative Android UI toolkit and Material Design 3 components"
        ),
        OpenSourceLibraryNotice(
            name = "AndroidX Media3 (ExoPlayer)",
            license = "Apache-2.0",
            description = "Audio, video, HLS live radio playback, and background MediaSessionService"
        ),
        OpenSourceLibraryNotice(
            name = "Firebase Auth & Cloud Firestore",
            license = "Apache-2.0",
            description = "Cross-device library sync and Google account authentication"
        ),
        OpenSourceLibraryNotice(
            name = "Coil Compose",
            license = "Apache-2.0",
            description = "Asynchronous image and album artwork loading"
        ),
        OpenSourceLibraryNotice(
            name = "OkHttp & Kotlin Coroutines",
            license = "Apache-2.0",
            description = "HTTP networking and structured asynchronous concurrency"
        )
    )

    @Suppress("DEPRECATION")
    fun inspect(context: Context): ApkLicenseInfo {
        val pm = context.packageManager
        val pkgName = context.packageName

        val signatures: List<Signature> = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info: PackageInfo = pm.getPackageInfo(
                    pkgName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signingInfo = info.signingInfo
                if (signingInfo == null) {
                    emptyList()
                } else if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners.toList()
                } else {
                    signingInfo.signingCertificateHistory.toList()
                }
            } else {
                val info: PackageInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                info.signatures?.toList().orEmpty()
            }
        } catch (_: Exception) {
            emptyList()
        }

        val firstCertBytes = signatures.firstOrNull()?.toByteArray()
        val sha256 = firstCertBytes?.let { digestHex(it, "SHA-256") }.orEmpty()
        val sha1 = firstCertBytes?.let { digestHex(it, "SHA-1") }.orEmpty()
        val subjectDn = firstCertBytes?.let { parseSubjectDn(it) }.orEmpty()

        val installerPkg = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkgName).installingPackageName
            } else {
                pm.getInstallerPackageName(pkgName)
            }
        } catch (_: Exception) {
            null
        }

        return ApkLicenseInfo(
            applicationId = BuildConfig.APPLICATION_ID,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildType = BuildConfig.BUILD_TYPE,
            isDebugBuild = BuildConfig.DEBUG,
            isSigned = sha256.isNotEmpty(),
            sha256Fingerprint = sha256,
            sha1Fingerprint = sha1,
            certificateSubject = subjectDn,
            installerPackage = installerPkg,
            isGooglePlayInstall = installerPkg == "com.android.vending"
        )
    }

    private fun digestHex(bytes: ByteArray, algorithm: String): String {
        return try {
            val digest = MessageDigest.getInstance(algorithm).digest(bytes)
            digest.joinToString(":") { b -> "%02X".format(b) }
        } catch (_: Exception) {
            ""
        }
    }

    private fun parseSubjectDn(bytes: ByteArray): String {
        return try {
            val certFactory = CertificateFactory.getInstance("X.509")
            val cert = certFactory.generateCertificate(ByteArrayInputStream(bytes)) as? X509Certificate
            cert?.subjectX500Principal?.name.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}
