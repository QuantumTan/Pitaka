package com.pitaka.app.data.update

import com.pitaka.app.domain.model.AvailableUpdate

interface UpdateReleaseSource {
    suspend fun fetchLatestRelease(): Result<AvailableUpdate?>
}
