package com.landsofjail.assistant.capture

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.landsofjail.assistant.service.GameForegroundMonitorService
import com.landsofjail.assistant.data.SupabaseAuthRepository
import com.landsofjail.assistant.data.isValidSupabaseUserId
import com.landsofjail.assistant.data.isSupabaseAccessTokenValid
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CapturedScreenPayload(
    val imageFileUri: String,
    val profileId: String
)

/** Fatal VM/process/linkage failures must not be downgraded to a retryable file-cleanup miss. */
internal fun rethrowFatalCaptureSourceDeleteFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
}

/**
 * Activité lancée UNIQUEMENT lorsque l'utilisateur appuie sur « Analyser l’écran ».
 * Affiche la demande d'autorisation système visible MediaProjection, puis délègue
 * la capture unique au service au premier plan conforme Android 14/15.
 */
class ScreenCaptureConsentActivity : ComponentActivity() {

    companion object {
        private val _pendingCapture = MutableStateFlow<CapturedScreenPayload?>(null)
        val pendingCapture = _pendingCapture.asStateFlow()
        private const val STATE_REQUESTED_PROFILE_ID = "screen_capture_requested_profile_id"
        private val ownedCaptureFileName = Regex("capture_[0-9]+_[0-9]+\\.jpg")

        fun publishCapture(payload: CapturedScreenPayload) {
            _pendingCapture.value = payload
        }

        fun consumeCapture() {
            _pendingCapture.value = null
        }

        /**
         * Deletes only the temporary MediaProjection source after the durable
         * analysis queue has copied it into analysis-captures. A failed staging
         * operation must keep the source so it can be retried after process death.
         */
        internal fun deleteStagedCaptureSource(context: Context, uriText: String): Boolean {
            val ownedFile = runCatching {
                val uri = Uri.parse(uriText)
                // Only plain local file URIs are eligible for deletion. A file URI
                // carrying an authority, query, or fragment is ambiguous and must fail closed.
                if (uri.scheme != "file" || uri.isOpaque ||
                    !uri.authority.isNullOrEmpty() ||
                    uri.query != null || uri.fragment != null
                ) return false
                val path = uri.path?.takeIf { it.startsWith("/") } ?: return false
                val file = File(path).canonicalFile
                val captureDirectory = File(context.filesDir, "captures").canonicalFile
                file.takeIf { it.parentFile == captureDirectory && it.isFile && ownedCaptureFileName.matches(it.name) }
            }.getOrElse { error ->
                rethrowFatalCaptureSourceDeleteFailure(error)
                return false
            } ?: return false
            return runCatching { ownedFile.delete() }.getOrElse { error ->
                rethrowFatalCaptureSourceDeleteFailure(error)
                false
            }
        }
    }

    private var requestedProfileId: String = "profile-main"
    private lateinit var projectionManager: MediaProjectionManager


    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val session = SupabaseAuthRepository(this).currentSession()
        val authenticated = session != null &&
            isValidSupabaseUserId(session.user_id) &&
            isSupabaseAccessTokenValid(session.access_token, System.currentTimeMillis())
        if (authenticated && result.resultCode == Activity.RESULT_OK && result.data != null) {
            GameForegroundMonitorService.runSingleCapture(
                context = applicationContext,
                resultCode = result.resultCode,
                resultData = result.data!!,
                profileId = requestedProfileId
            )
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = SupabaseAuthRepository(this).currentSession()
        if (session == null ||
            !isValidSupabaseUserId(session.user_id) ||
            !isSupabaseAccessTokenValid(session.access_token, System.currentTimeMillis())
        ) {
            finish()
            return
        }
        requestedProfileId = savedInstanceState
            ?.getString(STATE_REQUESTED_PROFILE_ID)
            ?.takeIf { it.isNotBlank() }
            ?: getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
                .getString("active_profile_id", "profile-main")
                ?.takeIf { it.isNotBlank() }
            ?: "profile-main"
        projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        // ActivityResultRegistry restores an in-flight system result across activity
        // recreation. Launch only on the original creation, never a second consent UI.
        if (savedInstanceState == null) {
            projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_REQUESTED_PROFILE_ID, requestedProfileId)
        super.onSaveInstanceState(outState)
    }
}
