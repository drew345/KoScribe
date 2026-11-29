package com.koscribe.prototype

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle

/** Ear Test starts for result; KoScribe alone asks for the user's opt-in. */
class EarTranslationLinkActivity : Activity() {
    companion object {
        fun trustedEarTest(pm: PackageManager): Boolean = pm.hasSigningCertificate(
            EarTranslationContract.EAR_PACKAGE,
            EarTranslationContract.EAR_CERT_SHA256.chunked(2).map { it.toInt(16).toByte() }.toByteArray(),
            PackageManager.CERT_INPUT_SHA256)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action != EarTranslationContract.LINK_ACTION ||
            callingPackage != EarTranslationContract.EAR_PACKAGE ||
            !trustedEarTest(packageManager)) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        if (EarTranslationStore.get(this).isEnabled()) {
            AlertDialog.Builder(this)
                .setTitle("Korean Ear Test is connected")
                .setMessage("KoScribe is saving completed Korean sentences for Korean Ear Test. Stop saving and disconnect to revoke its access. Saved sentences remain private in KoScribe.")
                .setNegativeButton("Cancel") { _, _ -> setResult(RESULT_CANCELED); finish() }
                .setNeutralButton("Stop saving") { _, _ ->
                    EarTranslationStore.get(this).setEnabled(false)
                    setResult(RESULT_CANCELED)
                    finish()
                }
                .setPositiveButton("Reconnect") { _, _ -> returnGrant() }
                .setOnCancelListener { setResult(RESULT_CANCELED); finish() }
                .show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Connect Korean Ear Test?")
            .setMessage("KoScribe will save the final Korean text when you Copy it or when Insert is confirmed. Korean Ear Test can read those sentences on this phone. This is off until you allow it. You can stop saving and revoke access in KoScribe settings.")
            .setNegativeButton("Cancel") { _, _ -> setResult(RESULT_CANCELED); finish() }
            .setPositiveButton("Allow") { _, _ ->
                EarTranslationStore.get(this).setEnabled(true)
                returnGrant()
            }
            .setOnCancelListener { setResult(RESULT_CANCELED); finish() }
            .show()
    }

    private fun returnGrant() {
        val uri = EarTranslationContract.URI
        setResult(RESULT_OK, Intent().apply {
            data = uri
            clipData = ClipData.newUri(contentResolver, "Korean sentences", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        })
        finish()
    }
}
