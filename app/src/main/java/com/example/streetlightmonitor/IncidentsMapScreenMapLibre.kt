package com.example.streetlightmonitor

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.streetlightmonitor.network.IncidentDto
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraState
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.Position
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidentsMapScreenMapLibre(
    incidents: List<IncidentDto>,
    myLat: Double?,
    myLon: Double?,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    val startLat = incidents.firstOrNull()?.centerLat ?: myLat ?: 55.751244
    val startLon = incidents.firstOrNull()?.centerLon ?: myLon ?: 37.618423

    val cameraState = remember(startLat, startLon) {
        CameraState(
            firstPosition = CameraPosition(
                target = Position(longitude = startLon, latitude = startLat),
                zoom = 15.0
            )
        )
    }

    val baseStyle = remember {
        BaseStyle.Uri("https://tiles.openfreemap.org/styles/liberty")
        // если нужно для теста сети:
        // BaseStyle.Demo
    }

    // ✅ GeoJSON безопасно (без format() для чисел)
    val geoJsonString = remember(incidents) { incidentsToGeoJsonSafe(incidents) }

    // ✅ авто-наведение на все точки
    LaunchedEffect(incidents) {
        if (incidents.isEmpty()) return@LaunchedEffect

        var minLat = Double.POSITIVE_INFINITY
        var maxLat = Double.NEGATIVE_INFINITY
        var minLon = Double.POSITIVE_INFINITY
        var maxLon = Double.NEGATIVE_INFINITY

        incidents.forEach {
            minLat = min(minLat, it.centerLat)
            maxLat = max(maxLat, it.centerLat)
            minLon = min(minLon, it.centerLon)
            maxLon = max(maxLon, it.centerLon)
        }

        val centerLat = (minLat + maxLat) / 2.0
        val centerLon = (minLon + maxLon) / 2.0
        val span = max(maxLat - minLat, maxLon - minLon)

        val zoom = when {
            span < 0.001 -> 17.0
            span < 0.003 -> 15.5
            span < 0.01  -> 14.0
            span < 0.03  -> 12.5
            else         -> 11.0
        }

        cameraState.position = CameraPosition(
            target = Position(longitude = centerLon, latitude = centerLat),
            zoom = zoom
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Карта (N=${incidents.size})") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Назад") } },
                actions = { TextButton(onClick = onRefresh) { Text("Обновить") } }
            )
        }
    ) { padding ->
        MaplibreMap(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            baseStyle = baseStyle,
            cameraState = cameraState
        ) {
            // ✅ source строго внутри MaplibreMap { }
            val source = rememberGeoJsonSource(GeoJsonData.JsonString(geoJsonString))

            // ✅ Делаем точку ОЧЕНЬ большой и контрастной
            CircleLayer(
                id = "incidents",
                source = source,
                radius = const(10.dp),                 // большой радиус
                color = const(Color(0xFFFFFF00)),      // ярко-жёлтый
                strokeColor = const(Color.Black),
                strokeWidth = const(6.dp),             // толстая обводка
                opacity = const(0.95f)                 // Float!
            )
        }
    }
}

private fun incidentsToGeoJsonSafe(incidents: List<IncidentDto>): String {
    val features = incidents.joinToString(separator = ",") { inc ->
        val lon = inc.centerLon.toString()
        val lat = inc.centerLat.toString()
        val maxP = inc.maxProbability.toString()

        """
        {
          "type":"Feature",
          "properties":{
            "incident_id":${inc.incidentId},
            "count":${inc.count},
            "max_p":$maxP
          },
          "geometry":{
            "type":"Point",
            "coordinates":[$lon,$lat]
          }
        }
        """.trimIndent()
    }

    return """{"type":"FeatureCollection","features":[ $features ]}"""
}