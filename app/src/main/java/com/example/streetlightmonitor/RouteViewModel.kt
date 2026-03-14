package com.example.streetlightmonitor

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.example.streetlightmonitor.data.EventEntity
import com.example.streetlightmonitor.data.EventRepository
import com.example.streetlightmonitor.network.ApiClient
import com.example.streetlightmonitor.network.IncidentDto
import com.example.streetlightmonitor.work.UploadWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RouteUiState(
    val routeStarted: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,

    val eventsCount: Int = 0,
    val unsentCount: Int = 0,

    val lastMean: Double? = null,
    val lastProbability: Double? = null,

    val uploadStatus: String? = null,
    val error: String? = null,

    // ✅ Incidents
    val incidentsStatus: String? = null,
    val incidents: List<IncidentDto> = emptyList()
)

class RouteViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(RouteUiState())
    val uiState: StateFlow<RouteUiState> = _uiState

    private var locationJob: Job? = null
    private var countJob: Job? = null
    private var unsentJob: Job? = null

    private var repository: EventRepository? = null
    private var lastEventAtMs: Long = 0L

    fun updatePermissions(cameraGranted: Boolean, locationGranted: Boolean) {
        _uiState.update {
            it.copy(
                hasCameraPermission = cameraGranted,
                hasLocationPermission = locationGranted,
                error = null
            )
        }
    }

    fun startRoute(appContext: Context) {
        val state = _uiState.value
        if (!state.hasLocationPermission) {
            _uiState.update { it.copy(error = "Нет разрешения на геолокацию") }
            return
        }
        if (!state.hasCameraPermission) {
            _uiState.update { it.copy(error = "Нет разрешения на камеру") }
            return
        }

        if (repository == null) repository = EventRepository(appContext)
        val repo = repository!!

        if (countJob == null) {
            countJob = viewModelScope.launch {
                repo.observeCount().collect { cnt ->
                    _uiState.update { it.copy(eventsCount = cnt) }
                }
            }
        }

        if (unsentJob == null) {
            unsentJob = viewModelScope.launch {
                repo.observeUnsentCount().collect { cnt ->
                    _uiState.update { it.copy(unsentCount = cnt) }
                }
            }
        }

        _uiState.update { it.copy(routeStarted = true, error = null) }

        if (locationJob == null) {
            val tracker = LocationTracker(appContext)
            locationJob = viewModelScope.launch {
                tracker.locationUpdates().collect { loc ->
                    _uiState.update {
                        it.copy(latitude = loc.latitude, longitude = loc.longitude)
                    }
                }
            }
        }
    }

    fun stopRoute() {
        _uiState.update { it.copy(routeStarted = false, error = null) }
        locationJob?.cancel()
        locationJob = null
    }

    fun onFrameAnalyzed(frameId: Long, features: ImageFeatures, probability: Double) {
        _uiState.update {
            it.copy(lastMean = features.mean, lastProbability = probability)
        }

        val now = System.currentTimeMillis()
        val state = _uiState.value
        if (!state.routeStarted) return

        val probThreshold = 0.60
        val darkMeanThreshold = 0.22
        val suspicious = (probability >= probThreshold) || (features.mean <= darkMeanThreshold)
        if (!suspicious) return

        val hasCoords = state.latitude != null && state.longitude != null
        if (!hasCoords) {
            _uiState.update { it.copy(error = "Подозрение есть, но GPS ещё не получен — жду координаты") }
            return
        }

        if (now - lastEventAtMs < 3000L) return
        lastEventAtMs = now

        val repo = repository ?: return
        val event = EventEntity(
            createdAtMs = now,
            latitude = state.latitude!!,
            longitude = state.longitude!!,
            probability = probability,
            frameId = frameId,
            sent = false
        )

        viewModelScope.launch { repo.addEvent(event) }
        _uiState.update { it.copy(error = null) }
    }

    fun sendDataNow(appContext: Context) {
        if (repository == null) repository = EventRepository(appContext)
        val repo = repository!!

        viewModelScope.launch {
            val unsent = repo.getUnsent()
            if (unsent.isEmpty()) {
                _uiState.update { it.copy(uploadStatus = "Нет неотправленных событий", error = null) }
                return@launch
            }

            _uiState.update { it.copy(uploadStatus = "Отправляю ${unsent.size} событий...", error = null) }

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequest.Builder(UploadWorker::class.java)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(appContext).enqueueUniqueWork(
                "upload_events",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    fun loadIncidents() {
        viewModelScope.launch {
            _uiState.update { it.copy(incidentsStatus = "Загружаю инциденты...", error = null) }
            try {
                val resp = ApiClient.api.getIncidents(
                    epsM = 120.0,
                    minSamples = 2,
                    probThreshold = 0.6
                )
                _uiState.update {
                    it.copy(
                        incidentsStatus = "Инциденты: ${resp.incidents.size}, шум: ${resp.noisePoints}",
                        incidents = resp.incidents,
                        error = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Не удалось загрузить инциденты: ${e.message}") }
            }
        }
    }
}