package com.puzzlebench.healthtracker.download

enum class DownloadFailure { Network, Storage }

sealed interface ModelState {
    data object NotDownloaded : ModelState
    data class Downloading(val bytes: Long, val total: Long) : ModelState
    data object Ready : ModelState
    data class Failed(val reason: DownloadFailure) : ModelState
}
