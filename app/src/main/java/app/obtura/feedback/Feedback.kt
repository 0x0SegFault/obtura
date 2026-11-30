package app.obtura.feedback

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.net.toUri
import app.obtura.LockGate
import java.io.File

/**
 * Bug reports and feature ideas. Obtura has no internet permission: it opens a GitHub form in the
 * user's browser, pre-filled with the app version and phone model. The user sees everything
 * before sending, and nothing is sent without their action.
 */
object Feedback {
    private const val REPO = "https://github.com/0x0SegFault/obtura"
    private const val MAX_REPORT = 3000

    /** Anonymous form (reports/ folder, Scaleway function in Paris). Null until it is deployed: the app then offers GitHub only. */
    val ANONYMOUS_FORM_URL: String? = null

    enum class Kind(val formValue: String) { BUG("bug"), FEATURE("feature"), CAMERA("camera") }

    /** Last line of every anonymous issue. Same text as reports/report.js (a test checks it). */
    const val FOOTER = "_Sent anonymously._"

    /** A random follow-up code (32 hex characters). Only its hash goes in the issue. */
    fun newFollowUpCode(): String {
        val bytes = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /** Status page of one anonymous report, opened in the browser (Obtura itself has no internet). */
    fun followUri(code: String): Uri? =
        ANONYMOUS_FORM_URL?.trimEnd('/')?.plus("/follow")?.toUri()?.buildUpon()?.appendQueryParameter("code", code)?.build()

    /** What the issue will contain, as shown in the app before the browser opens. The summary is written in the form. */
    fun preview(context: Context, kind: Kind, what: String?): String = buildString {
        append(when (kind) { Kind.BUG -> "Bug: …"; Kind.FEATURE -> "Idea: …"; Kind.CAMERA -> "Camera: …" }).append("\n\n")
        append(if (what.isNullOrBlank()) "…" else what.take(MAX_REPORT)).append("\n\n---\n")
        append("App version: ").append(version(context)).append('\n')
        append("Device: ").append(device()).append("\n\n")
        append(FOOTER)
    }

    val anonymousFormAvailable: Boolean get() = ANONYMOUS_FORM_URL != null

    fun anonymousFormUri(context: Context, kind: Kind, what: String? = null, followUp: String? = null, crash: Boolean = false): Uri? =
        ANONYMOUS_FORM_URL?.toUri()?.buildUpon()
            ?.appendQueryParameter("kind", kind.formValue)
            ?.apply { if (followUp != null) appendQueryParameter("followUp", followUp) }
            ?.apply { if (crash) appendQueryParameter("crash", "1") }
            ?.appendQueryParameter("version", version(context))
            ?.appendQueryParameter("device", device())
            ?.apply { if (what != null) appendQueryParameter("what", what.take(MAX_REPORT)) }
            ?.build()

    fun githubUri(context: Context, kind: Kind, what: String? = null): Uri = when (kind) {
        Kind.BUG -> bugReportUri(context, what)
        Kind.FEATURE -> featureRequestUri()
        Kind.CAMERA -> "$REPO/issues/new".toUri().buildUpon().appendQueryParameter("template", "camera.yml")
            .apply { if (what != null) appendQueryParameter("details", what.take(MAX_REPORT)) }.build()
    }

    fun version(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"

    fun device(): String = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    fun bugReportUri(context: Context, what: String? = null): Uri =
        "$REPO/issues/new".toUri().buildUpon()
            .appendQueryParameter("template", "bug_report.yml")
            .appendQueryParameter("version", version(context))
            .appendQueryParameter("device", device())
            .apply { if (what != null) appendQueryParameter("what", what.take(MAX_REPORT)) }
            .build()

    fun featureRequestUri(): Uri =
        "$REPO/issues/new".toUri().buildUpon().appendQueryParameter("template", "feature_request.yml").build()

    /** @return false when no browser is installed. */
    fun open(context: Context, uri: Uri): Boolean {
        LockGate.skipNextLock()
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}

/**
 * Private crash capture, instead of an online crash reporter. A crash writes the technical error
 * (no personal data) to a local file. On the next launch the app offers to report it; the user
 * reads the text in the browser form before sending.
 */
object CrashLog {
    private const val MAX_LINES = 40

    private fun file(context: Context) = File(context.noBackupFilesDir, "last_crash.txt")

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { file(app).writeText(report(app, error)) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun pending(context: Context): String? = file(context).takeIf { it.exists() }?.readText()

    fun clear(context: Context) {
        file(context).delete()
    }

    /**
     * Crash text without messages: the first line (app version and phone), error types and code lines.
     * Exception messages can contain user text, so they are removed.
     */
    fun anonymize(trace: String): String = trace.lines().mapIndexedNotNull { i, raw ->
        val line = raw.trimEnd()
        when {
            i == 0 && line.startsWith("Obtura") -> line
            line.trimStart().startsWith("at ") -> "    " + line.trimStart()
            line.trimStart().startsWith("...") -> "    " + line.trimStart()
            line.startsWith("Caused by:") -> "Caused by: " + line.removePrefix("Caused by:").trim().substringBefore(':').trim()
            Regex("^[a-zA-Z_][\\w.$]*(Exception|Error|Throwable)\\b.*").matches(line) -> line.substringBefore(':').trim()
            else -> null
        }
    }.take(MAX_LINES).joinToString("\n")

    private fun report(context: Context, error: Throwable): String {
        val stack = error.stackTraceToString().lineSequence().take(MAX_LINES).joinToString("\n")
        return "Obtura ${Feedback.version(context)} · ${Feedback.device()}\n\n$stack"
    }
}
