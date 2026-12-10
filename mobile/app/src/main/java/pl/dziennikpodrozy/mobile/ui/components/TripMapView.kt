package pl.dziennikpodrozy.mobile.ui.components

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import pl.dziennikpodrozy.mobile.data.remote.dto.LegGeometryDto

data class MapPlaceItem(
    val id: Int,
    val name: String,
    val latitude: Double?,
    val longitude: Double?,
    val subtitle: String? = null
)

data class MapLegItem(
    val id: Int,
    val transport: String,
    val geometry: LegGeometryDto?
)

@Composable
fun TripMapView(
    places: List<MapPlaceItem>,
    legs: List<MapLegItem>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }

    LaunchedEffect(Unit) {
        try {
            Configuration.getInstance().load(
                context,
                context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
            )
            Configuration.getInstance().userAgentValue = context.packageName
        } catch (_: Exception) {}
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(6.0)
                        mapViewInstance = this
                    }
                },
                update = { mapView ->
                    mapViewInstance = mapView
                    mapView.overlays.clear()

                    val geoPoints = mutableListOf<GeoPoint>()

                    for (leg in legs) {
                        val coords = leg.geometry?.coordinates
                        if (!coords.isNullOrEmpty()) {
                            val linePoints = coords.mapNotNull { pt ->
                                if (pt.size >= 2) GeoPoint(pt[1], pt[0]) else null
                            }
                            if (linePoints.size >= 2) {
                                val polyline = Polyline().apply {
                                    setPoints(linePoints)
                                    color = when (leg.transport.lowercase()) {
                                        "car" -> AndroidColor.parseColor("#256348")   // green
                                        "plane" -> AndroidColor.parseColor("#2563eb") // blue
                                        "train" -> AndroidColor.parseColor("#d97706") // orange
                                        else -> AndroidColor.parseColor("#4b5563")    // gray/other
                                    }
                                    width = 6f
                                }
                                mapView.overlays.add(polyline)
                            }
                        }
                    }

                    for (place in places) {
                        val lat = place.latitude
                        val lon = place.longitude
                        if (lat != null && lon != null) {
                            val point = GeoPoint(lat, lon)
                            geoPoints.add(point)

                            val marker = Marker(mapView).apply {
                                position = point
                                title = place.name
                                snippet = place.subtitle
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            }
                            mapView.overlays.add(marker)
                        }
                    }

                    mapView.invalidate()

                    if (geoPoints.isNotEmpty()) {
                        try {
                            val bounds = BoundingBox.fromGeoPoints(geoPoints)
                            mapView.post {
                                mapView.zoomToBoundingBox(bounds, true, 120)
                            }
                        } catch (_: Exception) {
                            mapView.controller.setCenter(geoPoints[0])
                            mapView.controller.setZoom(10.0)
                        }
                    } else {
                        mapView.controller.setCenter(GeoPoint(52.23, 21.01))
                        mapView.controller.setZoom(6.0)
                    }
                }
            )

            // Floating controls overlay (Pan & Zoom)
            Card(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { mapViewInstance?.controller?.zoomIn() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Przybliż", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = { mapViewInstance?.controller?.zoomOut() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Oddal", tint = MaterialTheme.colorScheme.primary)
                    }
                    HorizontalDivider(modifier = Modifier.width(24.dp))
                    IconButton(
                        onClick = { mapViewInstance?.controller?.scrollBy(0, -150) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Góra", tint = MaterialTheme.colorScheme.primary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { mapViewInstance?.controller?.scrollBy(-150, 0) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Lewo", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = { mapViewInstance?.controller?.scrollBy(150, 0) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Prawo", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(
                        onClick = { mapViewInstance?.controller?.scrollBy(0, 150) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Dół", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Transport Legend Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Legenda transportu",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendItem("Samochód", Color(0xFF256348))
                    LegendItem("Samolot", Color(0xFF2563EB))
                    LegendItem("Pociąg", Color(0xFFD97706))
                    LegendItem("Pieszo / Inny", Color(0xFF4B5563))
                }
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
