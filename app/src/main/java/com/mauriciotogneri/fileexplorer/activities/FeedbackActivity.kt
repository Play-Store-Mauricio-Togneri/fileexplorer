package com.mauriciotogneri.fileexplorer.activities

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mauriciotogneri.fileexplorer.R
import com.mauriciotogneri.fileexplorer.data.util.AnalyticsTracker
import com.mauriciotogneri.fileexplorer.data.util.ErrorReporter
import com.mauriciotogneri.fileexplorer.data.util.isNetworkError
import com.mauriciotogneri.fileexplorer.ui.components.ButtonsOnlyDialogProperties
import com.mauriciotogneri.fileexplorer.ui.screens.main.MainViewModel
import com.mauriciotogneri.fileexplorer.ui.theme.AppBarTitleStyle
import com.mauriciotogneri.fileexplorer.ui.theme.FileExplorerTheme
import com.mauriciotogneri.fileexplorer.ui.theme.ThemeManager
import com.mauriciotogneri.fileexplorer.util.DeviceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.TimeZone

class FeedbackActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AnalyticsTracker.trackScreenFeedback()

        setContent {
            val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.Factory())
            val themeMode by mainViewModel.themeMode.collectAsState(initial = ThemeManager.currentTheme)

            FileExplorerTheme(themeMode = themeMode) {
                FeedbackScreen(
                    onBackClick = { finish() },
                    onSubmitSuccess = { finish() }
                )
            }
        }
    }

}

/**
 * @param httpClient injectable so instrumentation tests can hold a request open and observe the
 *   real in-flight UI (spinner, disabled field and button) instead of asserting against a mock-up
 *   of it. Production always uses the shared lazy client.
 *
 *   It is a provider rather than the client itself because this constructor runs during composition:
 *   `OkHttpClient()` resolves the platform trust manager in its own constructor, which reads the
 *   system CA store from disk, so taking the client by value would put that read on the main thread.
 *   The provider is only invoked from [submitFeedback]'s IO coroutine.
 */
class FeedbackViewModel(
    application: Application,
    private val httpClient: () -> OkHttpClient = { client }
) : AndroidViewModel(application) {
    private val context: Context get() = getApplication()

    private val _feedbackText = MutableStateFlow("")
    val feedbackText: StateFlow<String> = _feedbackText.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private var hasTrackedTypingStarted = false

    fun updateFeedbackText(text: String) {
        if (text.length <= MAX_CHARACTERS) {
            val wasEmpty = _feedbackText.value.isEmpty()
            _feedbackText.value = text
            if (wasEmpty && text.isNotEmpty() && !hasTrackedTypingStarted) {
                hasTrackedTypingStarted = true
                AnalyticsTracker.trackFeedbackTypingStarted()
            }
        }
    }

    fun submitFeedback(onSuccess: () -> Unit, onError: () -> Unit) {
        if (_feedbackText.value.isBlank() || _isSubmitting.value) return

        _isSubmitting.value = true

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val jsonObject = buildPayload()
                val body = jsonObject.toString().toRequestBody("application/json".toMediaType())
                val request = Request.Builder()
                    .url(FEEDBACK_URL)
                    .post(body)
                    .build()

                // Any reply means the request reached the server, and the feedback script can
                // answer with an error status after it has already stored the message. So the
                // status code is ignored: only failing to reach the server counts as an error.
                httpClient().newCall(request).execute().close()
                launch(Dispatchers.Main) {
                    _isSubmitting.value = false
                    AnalyticsTracker.trackFeedbackSubmitSuccess()
                    onSuccess()
                }
            } catch (e: Exception) {
                // A network-level failure (offline, DNS, timeout, TLS) is an expected,
                // unactionable condition, not a bug — the user already sees the error
                // Toast and the failure is tracked via analytics. Only unexpected
                // failures (e.g. a bug building the payload) are worth reporting.
                if (!isNetworkError(e)) {
                    ErrorReporter.error(e, "submit_feedback")
                }
                launch(Dispatchers.Main) {
                    _isSubmitting.value = false
                    AnalyticsTracker.trackFeedbackSubmitError()
                    onError()
                }
            }
        }
    }

    private fun buildPayload(): JSONObject {
        val displayMetrics = context.resources.displayMetrics
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (activityManager == null) {
            ErrorReporter.warning(
                IllegalStateException("ActivityManager service unavailable"),
                "build_feedback_payload"
            )
        }
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memoryInfo)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val storageAvailableMb = statFs.availableBytes / (1024 * 1024)
        val storageTotalMb = statFs.totalBytes / (1024 * 1024)

        val ramAvailableMb = memoryInfo.availMem / (1024 * 1024)
        val ramTotalMb = memoryInfo.totalMem / (1024 * 1024)

        val isDarkMode =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }

        return JSONObject().apply {
            put("message", _feedbackText.value.trim())
            put("device", JSONObject().apply {
                put("model", Build.MODEL)
                put("manufacturer", Build.MANUFACTURER)
                put("board", Build.BOARD)
                put("resolution", "${displayMetrics.widthPixels}x${displayMetrics.heightPixels}")
                put("name", Build.DEVICE)
                put("brand", Build.BRAND)
                put("density", displayMetrics.densityDpi)
                put("abi", Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown")
                put("emulator", DeviceInfo.isEmulator())
                put("darkMode", isDarkMode)
            })
            put("system", JSONObject().apply {
                put("version", Build.VERSION.RELEASE)
                put("api", Build.VERSION.SDK_INT)
                put("language", Locale.getDefault().toLanguageTag())
                put("timezone", TimeZone.getDefault().id)
            })
            put("ram", JSONObject().apply {
                put("available", ramAvailableMb)
                put("total", ramTotalMb)
            })
            put("storage", JSONObject().apply {
                put("available", storageAvailableMb)
                put("total", storageTotalMb)
            })
            put("app", JSONObject().apply {
                put("versionName", packageInfo.versionName ?: "unknown")
                put("versionCode", versionCode)
            })
        }
    }

    fun trackCancelWithText() {
        AnalyticsTracker.trackFeedbackCancelWithText()
    }

    fun trackCloseWithoutSubmit() {
        AnalyticsTracker.trackFeedbackCloseWithoutSubmit()
    }

    fun trackDiscardDialogChoice(choice: String) {
        AnalyticsTracker.trackFeedbackDiscardDialogChoice(choice)
    }

    class Factory(
        private val application: Application,
        private val httpClient: () -> OkHttpClient = { client }
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FeedbackViewModel(application, httpClient) as T
        }
    }

    companion object {
        const val MAX_CHARACTERS = 1000
        private const val FEEDBACK_URL =
            "https://script.google.com/macros/s/AKfycbx0BVD60IansT53N_m0C_QJTvTQaEyPYV5YM0hT9Zz9aM7uO7rXhz8R2Su7ce2uT5mD/exec"
        private val client by lazy { OkHttpClient() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeedbackScreen(
    onBackClick: () -> Unit,
    onSubmitSuccess: () -> Unit,
    viewModel: FeedbackViewModel = viewModel(factory = FeedbackViewModel.Factory(LocalContext.current.applicationContext as Application))
) {
    val context = LocalContext.current
    val feedbackText by viewModel.feedbackText.collectAsState()
    val isSubmitting by viewModel.isSubmitting.collectAsState()
    var showDiscardDialog by remember { mutableStateOf(false) }
    var hasSubmitBeenPressed by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val errorMessage = stringResource(R.string.feedback_error)
    val successMessage = stringResource(R.string.feedback_success)

    val hasContent = feedbackText.isNotBlank()

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    val handleBack = {
        if (hasContent && !hasSubmitBeenPressed) {
            viewModel.trackCancelWithText()
            showDiscardDialog = true
        } else {
            if (!hasSubmitBeenPressed) {
                viewModel.trackCloseWithoutSubmit()
            }
            onBackClick()
        }
    }

    BackHandler(enabled = true) {
        handleBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.drawer_feedback),
                        style = AppBarTitleStyle
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { handleBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = feedbackText,
                onValueChange = viewModel::updateFeedbackText,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .focusRequester(focusRequester),
                enabled = !isSubmitting,
                placeholder = {
                    Text(
                        text = stringResource(R.string.feedback_hint),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences
                ),
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            stringResource(
                                R.string.feedback_character_count_format,
                                feedbackText.length,
                                FeedbackViewModel.MAX_CHARACTERS
                            )
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    hasSubmitBeenPressed = true
                    viewModel.submitFeedback(
                        onSuccess = {
                            Toast.makeText(context, successMessage, Toast.LENGTH_SHORT).show()
                            onSubmitSuccess()
                        },
                        onError = {
                            hasSubmitBeenPressed = false
                            Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
                        }
                    )
                },
                enabled = hasContent && !isSubmitting,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(R.string.feedback_submit))
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = {
                viewModel.trackDiscardDialogChoice("keep_editing")
                showDiscardDialog = false
            },
            properties = ButtonsOnlyDialogProperties,
            title = {
                Text(
                    text = stringResource(R.string.feedback_discard_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = { Text(stringResource(R.string.feedback_discard_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.trackDiscardDialogChoice("discard")
                    viewModel.trackCloseWithoutSubmit()
                    showDiscardDialog = false
                    onBackClick()
                }) {
                    Text(
                        text = stringResource(R.string.feedback_discard),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.trackDiscardDialogChoice("keep_editing")
                    showDiscardDialog = false
                }) {
                    Text(stringResource(R.string.feedback_keep_editing))
                }
            }
        )
    }
}
