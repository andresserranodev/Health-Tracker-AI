package com.puzzlebench.healthtracker.ui

import com.puzzlebench.healthtracker.R

/** The snackbar text for each reason a reading can fail. */
internal fun ErrorReason.messageRes(): Int = when (this) {
    ErrorReason.CameraPermissionDenied -> R.string.error_camera_permission
    ErrorReason.CameraUnavailable -> R.string.error_camera_unavailable
    ErrorReason.Unsupported -> R.string.error_unsupported
    ErrorReason.ImageUnreadable -> R.string.error_image_unreadable
    ErrorReason.ExtractionFailed -> R.string.error_extraction_failed
    ErrorReason.ModelNotDownloaded -> R.string.error_model_missing
}
