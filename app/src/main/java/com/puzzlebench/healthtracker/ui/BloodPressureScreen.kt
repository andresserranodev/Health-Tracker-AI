package com.puzzlebench.healthtracker.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.puzzlebench.healthtracker.download.GemmaModelStore
import com.puzzlebench.healthtracker.imaging.ImageProcessor
import com.puzzlebench.healthtracker.ui.components.RecordFormDialog
import com.puzzlebench.healthtracker.ui.components.SourceDialog

/**
 * Connects the page to the [BloodPressureViewModel], the model download and the camera and gallery
 * launchers. What is drawn lives in [BloodPressureContent] and the components package.
 */
@Composable
fun BloodPressureScreen(
    viewModel: BloodPressureViewModel = viewModel(
        factory = bloodPressureViewModelFactory(LocalContext.current),
    ),
    modelStore: GemmaModelStore = GemmaModelStore.get(LocalContext.current),
) {
    val latest by viewModel.latestRecord.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val modelState by modelStore.state.collectAsStateWithLifecycle()
    val strategy by viewModel.strategy.collectAsStateWithLifecycle()
    val runs by viewModel.runs.collectAsStateWithLifecycle()
    val canRerun by viewModel.canRerun.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val images = remember { ImageProcessor(context.applicationContext) }
    val snackbarHost = remember { SnackbarHostState() }
    var pendingCapture by rememberSaveable { mutableStateOf<Uri?>(null) }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingCapture
        pendingCapture = null
        if (saved && uri != null) {
            viewModel.onPhotoSelected(uri.toString())
        } else {
            uri?.let(images::discard)
            viewModel.onPhotoCancelled()
        }
    }

    fun launchCamera() {
        val uri = images.newCaptureUri()
        pendingCapture = uri
        takePicture.launch(uri)
    }

    val requestCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else viewModel.onCameraPermissionDenied()
    }

    fun takePhoto() {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            viewModel.onCameraUnavailable()
            return
        }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) launchCamera() else requestCamera.launch(Manifest.permission.CAMERA)
    }

    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onPhotoSelected(uri.toString()) else viewModel.onPhotoCancelled()
    }

    LaunchedEffect(uiState) {
        val state = uiState
        if (state is UiState.Error) {
            snackbarHost.showSnackbar(resources.getString(state.reason.messageRes()))
            viewModel.onErrorShown()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { innerPadding ->
        BloodPressureContent(
            latest = latest,
            strategy = strategy,
            runs = runs,
            canRerun = canRerun,
            loading = uiState == UiState.Loading,
            modelState = modelState,
            onStrategy = viewModel::onStrategySelected,
            onRerun = viewModel::onRerunClicked,
            onAddRecord = viewModel::onAddRecordClicked,
            onDownloadModel = modelStore::download,
            onCancelDownload = modelStore::cancel,
            onDeleteModel = modelStore::delete,
            modifier = Modifier.padding(innerPadding),
        )
    }

    when (val state = uiState) {
        UiState.PickingSource -> SourceDialog(
            onTakePhoto = {
                viewModel.onSourceDismissed()
                takePhoto()
            },
            onChooseGallery = {
                viewModel.onSourceDismissed()
                pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = viewModel::onSourceDismissed,
        )
        is UiState.FormReady -> RecordFormDialog(
            draft = state.draft,
            onSave = viewModel::onFormSaved,
            onCancel = viewModel::onFormCancelled,
        )
        else -> Unit
    }
}
