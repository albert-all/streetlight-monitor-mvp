package com.example.streetlightmonitor

import android.Manifest
import android.os.Bundle
import org.maplibre.android.MapLibre
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // ✅ ВАЖНО: инициализация MapLibre (делаем 1 раз)
        MapLibre.getInstance(this)

        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    RouteScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun RouteScreen(modifier: Modifier = Modifier, vm: RouteViewModel = viewModel()) {
    val appContext = LocalContext.current.applicationContext
    val state by vm.uiState.collectAsState()
    var showMap by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { result ->
            val camera = result[Manifest.permission.CAMERA] == true
            val fine = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
            val coarse = result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            val location = fine || coarse

            vm.updatePermissions(cameraGranted = camera, locationGranted = location)
            if (camera && location) vm.startRoute(appContext)
        }
    )

    if (showMap) {
        IncidentsMapScreenMapLibre(
            incidents = state.incidents,
            myLat = state.latitude,
            myLon = state.longitude,
            onBack = { showMap = false },
            onRefresh = { vm.loadIncidents() }
        )
        return
    }

    val locationText = if (state.latitude != null && state.longitude != null) {
        "Координаты: ${"%.6f".format(state.latitude)} , ${"%.6f".format(state.longitude)}"
    } else "Координаты: нет данных"

    val statusText = if (state.routeStarted) "Маршрут запущен" else "Маршрут остановлен"
    val meanText = state.lastMean?.let { "Mean яркость: ${"%.3f".format(it)}" } ?: "Mean яркость: нет"
    val pText = state.lastProbability?.let { "Вероятность: ${"%.3f".format(it)}" } ?: "Вероятность: нет"

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Ночной мониторинг фонарей", style = MaterialTheme.typography.headlineSmall)
        Text(statusText)
        Text(locationText)

        Text("Найдено событий: ${state.eventsCount}")
        Text("Неотправленных: ${state.unsentCount}")
        Text(meanText)
        Text(pText)

        if (state.routeStarted) {
            CameraPreview(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                onAnalysisResult = { frameId, features, p ->
                    vm.onFrameAnalyzed(frameId, features, p)
                }
            )
        } else {
            Text("Камера будет отображаться после старта маршрута")
        }

        state.uploadStatus?.let { Text(it) }
        state.incidentsStatus?.let { Text(it) }
        state.error?.let { Text("Ошибка: $it") }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.CAMERA,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                modifier = Modifier.weight(1f)
            ) { Text("Начать") }

            Button(
                onClick = { vm.stopRoute() },
                modifier = Modifier.weight(1f)
            ) { Text("Стоп") }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { vm.sendDataNow(appContext) },
                modifier = Modifier.weight(1f)
            ) { Text("Отправить") }

            Button(
                onClick = {
                    vm.stopRoute()        // ✅ гарантированно остановили камеру и GPS-стрим
                    vm.loadIncidents()    // подгружаем точки
                    showMap = true        // открываем карту
                },
                modifier = Modifier.weight(1f)
            ) { Text("Карта") }
        }
    }
}