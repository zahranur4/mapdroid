package com.zahranur.mapdroid

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.zahranur.mapdroid.databinding.ActivityMainBinding
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.any
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.match
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.TileSet
import org.maplibre.android.style.sources.VectorSource
import java.text.NumberFormat
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var mapLibreMap: MapLibreMap? = null
    private var activeMarker: Marker? = null

    // Default style and available styles
    private val mapStyles = arrayOf(
        "OpenFreeMap Liberty" to "https://tiles.openfreemap.org/styles/liberty",
        "OpenFreeMap Positron (Light)" to "https://tiles.openfreemap.org/styles/positron",
        "OpenFreeMap Bright" to "https://tiles.openfreemap.org/styles/bright",
        "MapLibre Demotiles" to "https://demotiles.maplibre.org/style.json"
    )
    private var selectedStyleIndex = 0

    // Default coordinates: Bandung (center of zahranur4/mvt_peta)
    private val defaultCenter = LatLng(-6.8925, 107.5825)
    private var hasInitializedCamera = false

    companion object {
        private const val MVT_SOURCE_ID = "mvt-lokasi-source"
        private const val MVT_SOURCE_LAYER = "lokasi"
        private const val MVT_TILES_URL =
            "https://zahranur4.github.io/mvt_peta/tiles/{z}/{x}/{y}.pbf"
    }

    // Permission request launcher for location
    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            enableLocationComponent()
        } else {
            Toast.makeText(
                this,
                "Izin lokasi tidak diberikan. Menampilkan titik pusat default.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Initialize MapLibre before layout inflation
        MapLibre.getInstance(this)
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialize MapView
        binding.mapView.onCreate(savedInstanceState)

        setupMap()
        setupControls()
    }

    private fun setupMap() {
        binding.mapView.getMapAsync { map ->
            mapLibreMap = map

            // Load initial map style
            loadMapStyle(mapStyles[selectedStyleIndex].second)

            // Setup camera listener to display live coordinates & zoom
            map.addOnCameraMoveListener {
                val position = map.cameraPosition
                position.target?.let { target ->
                    val lat = String.format("%.4f", target.latitude)
                    val lng = String.format("%.4f", target.longitude)
                    val zoom = String.format("%.1f", position.zoom)
                    binding.tvCoordinates.text = "Lat: $lat | Lng: $lng | Zoom: $zoom"
                }
            }

            // Tap on MVT feature (titik, rute, area) to show info
            map.addOnMapClickListener { point ->
                val screenPoint = map.projection.toScreenLocation(point)
                val features = map.queryRenderedFeatures(
                    screenPoint,
                    "mvt-point-circle",
                    "mvt-route-line",
                    "mvt-area-fill"
                )
                if (features.isNotEmpty()) {
                    val feature = features[0]
                    val name = if (feature.hasProperty("name")) feature.getStringProperty("name") else "Fitur Peta"
                    val kind = if (feature.hasProperty("kind")) feature.getStringProperty("kind") else ""
                    val kindLabel = when (kind) {
                        "start" -> "Titik Jemput"
                        "finish" -> "Tujuan"
                        "route" -> "Rute"
                        "area" -> "Area"
                        else -> kind
                    }
                    val details = mutableListOf<String>()
                    if (kindLabel.isNotEmpty()) details.add(kindLabel)
                    if (feature.hasProperty("fare_idr")) {
                        val fare = feature.getNumberProperty("fare_idr").toLong()
                        val formattedFare = NumberFormat.getInstance(Locale("id", "ID")).format(fare)
                        details.add("Rp$formattedFare")
                    }
                    if (feature.hasProperty("distance_m")) {
                        val km = feature.getNumberProperty("distance_m").toDouble() / 1000.0
                        details.add(String.format(Locale.US, "%.2f km", km))
                    }
                    val message = if (details.isNotEmpty()) {
                        "$name (${details.joinToString(" · ")})"
                    } else {
                        name
                    }
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                    true
                } else {
                    false
                }
            }

            // Long-click to drop a custom pin marker
            map.addOnMapLongClickListener { point ->
                activeMarker?.let { map.removeMarker(it) }
                activeMarker = map.addMarker(
                    MarkerOptions()
                        .position(point)
                        .title("Pin Terpilih")
                        .snippet(
                            String.format("Lat: %.5f, Lng: %.5f", point.latitude, point.longitude)
                        )
                )
                Toast.makeText(this, "Marker ditambahkan di titik pilihan!", Toast.LENGTH_SHORT).show()
                true
            }
        }
    }

    private fun loadMapStyle(styleUrl: String) {
        mapLibreMap?.setStyle(styleUrl) { style ->
            // Attach MVT vector tiles from zahranur4/mvt_peta
            addMvtOverlay(style)

            if (!hasInitializedCamera) {
                hasInitializedCamera = true
                mapLibreMap?.moveCamera(
                    CameraUpdateFactory.newLatLngZoom(defaultCenter, 13.0)
                )
                checkAndEnableLocation(style)
            }
        }
    }

    private fun addMvtOverlay(style: Style) {
        val tileSet = TileSet("2.2.0", MVT_TILES_URL).apply {
            minZoom = 0f
            maxZoom = 16f
        }
        style.addSource(VectorSource(MVT_SOURCE_ID, tileSet))

        val areaColorExpr = match(
            get("name"),
            literal("#2563eb"),
            stop("Area Cicendo (kotak kasar)", literal("#2563eb")),
            stop("Area Sukajadi (kotak kasar)", literal("#d97706"))
        )

        val areaFillLayer = FillLayer("mvt-area-fill", MVT_SOURCE_ID)
            .withSourceLayer(MVT_SOURCE_LAYER)
            .withFilter(eq(get("kind"), literal("area")))
            .withProperties(
                fillColor(areaColorExpr),
                fillOpacity(0.18f)
            )

        val areaLineLayer = LineLayer("mvt-area-line", MVT_SOURCE_ID)
            .withSourceLayer(MVT_SOURCE_LAYER)
            .withFilter(eq(get("kind"), literal("area")))
            .withProperties(
                lineColor(areaColorExpr),
                lineWidth(2f),
                lineDasharray(arrayOf(2f, 1.5f))
            )

        val routeCasingLayer = LineLayer("mvt-route-casing", MVT_SOURCE_ID)
            .withSourceLayer(MVT_SOURCE_LAYER)
            .withFilter(eq(get("kind"), literal("route")))
            .withProperties(
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
                lineColor(Color.WHITE),
                lineWidth(9f)
            )

        val routeLineLayer = LineLayer("mvt-route-line", MVT_SOURCE_ID)
            .withSourceLayer(MVT_SOURCE_LAYER)
            .withFilter(eq(get("kind"), literal("route")))
            .withProperties(
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
                lineColor(Color.parseColor("#00a82d")),
                lineWidth(5f)
            )

        val pointColorExpr = match(
            get("kind"),
            literal("#dc2626"),
            stop("start", literal("#00a82d")),
            stop("finish", literal("#dc2626"))
        )

        val pointLayer = CircleLayer("mvt-point-circle", MVT_SOURCE_ID)
            .withSourceLayer(MVT_SOURCE_LAYER)
            .withFilter(
                any(
                    eq(get("kind"), literal("start")),
                    eq(get("kind"), literal("finish"))
                )
            )
            .withProperties(
                circleRadius(9f),
                circleColor(pointColorExpr),
                circleStrokeColor(Color.WHITE),
                circleStrokeWidth(3f)
            )

        style.addLayer(areaFillLayer)
        style.addLayer(areaLineLayer)
        style.addLayer(routeCasingLayer)
        style.addLayer(routeLineLayer)
        style.addLayer(pointLayer)
    }

    private fun setupControls() {
        // Zoom in button
        binding.btnZoomIn.setOnClickListener {
            mapLibreMap?.animateCamera(CameraUpdateFactory.zoomIn())
        }

        // Zoom out button
        binding.btnZoomOut.setOnClickListener {
            mapLibreMap?.animateCamera(CameraUpdateFactory.zoomOut())
        }

        // Compass / Reset Bearing to North
        binding.btnCompass.setOnClickListener {
            mapLibreMap?.animateCamera(CameraUpdateFactory.bearingTo(0.0))
            Toast.makeText(this, "Arah peta diatur ke Utara", Toast.LENGTH_SHORT).show()
        }

        // My Location button
        binding.btnLocation.setOnClickListener {
            checkAndEnableLocation(mapLibreMap?.style)
        }

        // Layer / Style Switcher Dialog
        binding.btnLayers.setOnClickListener {
            showStyleSelectorDialog()
        }
    }

    private fun showStyleSelectorDialog() {
        val styleNames = mapStyles.map { it.first }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("Pilih Gaya Peta (Map Style)")
            .setSingleChoiceItems(styleNames, selectedStyleIndex) { dialog, which ->
                selectedStyleIndex = which
                val chosenStyleUrl = mapStyles[which].second
                loadMapStyle(chosenStyleUrl)
                Toast.makeText(this, "Memuat gaya: ${mapStyles[which].first}", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun checkAndEnableLocation(style: Style?) {
        val fineLocationPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        val coarseLocationPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (fineLocationPermission == PackageManager.PERMISSION_GRANTED ||
            coarseLocationPermission == PackageManager.PERMISSION_GRANTED
        ) {
            enableLocationComponent(style)
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableLocationComponent(style: Style? = mapLibreMap?.style) {
        val map = mapLibreMap ?: return
        val currentStyle = style ?: map.style ?: return

        try {
            val locationComponent = map.locationComponent
            val activationOptions = LocationComponentActivationOptions.builder(this, currentStyle)
                .useDefaultLocationEngine(true)
                .build()

            locationComponent.activateLocationComponent(activationOptions)
            locationComponent.isLocationComponentEnabled = true
            locationComponent.cameraMode = CameraMode.TRACKING
            locationComponent.renderMode = RenderMode.COMPASS

            val lastLocation = locationComponent.lastKnownLocation
            if (lastLocation != null) {
                map.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(lastLocation.latitude, lastLocation.longitude),
                        14.0
                    )
                )
            } else {
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(defaultCenter, 13.0))
            }
        } catch (e: Exception) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(defaultCenter, 13.0))
        }
    }

    // --- Lifecycle Callbacks forwarded to MapView ---

    override fun onStart() {
        super.onStart()
        binding.mapView.onStart()
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
    }

    override fun onStop() {
        super.onStop()
        binding.mapView.onStop()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        binding.mapView.onLowMemory()
    }

    override fun onDestroy() {
        super.onDestroy()
        binding.mapView.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        binding.mapView.onSaveInstanceState(outState)
    }
}
