package id.amazfit.navcompanion

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.res.ColorStateList
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.MapTileProviderArray
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity(), LocationListener, SensorEventListener, TextToSpeech.OnInitListener {

    companion object {
        private const val GTR1_CHANNEL_ID = "amazfit_gtr1_turn_channel"
        private const val GTR1_NOTIF_ID = 2002
    }

    private lateinit var mapView: MapView
    private lateinit var etSearch: EditText
    private lateinit var btnClearSearch: ImageView
    private lateinit var lvSuggestions: ListView
    private lateinit var searchCard: View
    private lateinit var quickPlacesBar: View
    private lateinit var btnQuickHome: TextView
    private lateinit var btnQuickWork: TextView
    private lateinit var btnQuickFavs: TextView
    private lateinit var btnImportGpx: TextView
    private lateinit var btnQuickPoi: TextView
    private lateinit var btnRecordTrip: TextView
    private lateinit var btnTripHistory: TextView
    private var autoRecordedThisNav: Boolean = false
    private var hasShownArrivalReport: Boolean = false
    private lateinit var navTopBanner: View
    private lateinit var tvNavArrow: TextView
    private lateinit var tvNavDistance: TextView
    private lateinit var tvNavInstruction: TextView
    private lateinit var tvPhoneSpeedLimit: TextView
    private lateinit var btnVoiceToggle: ImageView
    private lateinit var btnMapTheme: ImageView
    private lateinit var btnCompassLock: ImageView
    private lateinit var btnSettings: ImageView
    private lateinit var idleBottomBar: View
    private lateinit var tvIdleStatus: TextView
    private lateinit var routePreviewSheet: View
    private lateinit var tvPreviewTitle: TextView
    private lateinit var btnSavePlace: ImageView
    private lateinit var btnDownloadRouteOffline: Button
    private lateinit var tvPreviewSummary: TextView
    private lateinit var tvPreviewNote: TextView
    private lateinit var tvPreviewWeather: TextView
    private lateinit var btnAddStop: TextView
    private lateinit var btnExportGpx: TextView
    private lateinit var cbAvoidTolls: CheckBox
    private lateinit var altRoutesContainer: LinearLayout
    private lateinit var chipCar: TextView
    private lateinit var chipMotor: TextView
    private lateinit var chipBike: TextView
    private lateinit var chipWalk: TextView
    private lateinit var chipHike: TextView
    private lateinit var chipBus: TextView
    private lateinit var activeNavBottomBar: View
    private lateinit var tvActiveEta: TextView
    private lateinit var tvActiveMeta: TextView
    private lateinit var btnHeadingBack: Button
    private lateinit var turnProgressBar: ProgressBar
    private lateinit var tvSpeedValue: TextView
    private lateinit var tvStatTime: TextView
    private lateinit var tvStatDist: TextView
    private lateinit var tvStatArrival: TextView
    private lateinit var tvTileHomeSub: TextView
    private lateinit var tvTileWorkSub: TextView
    private lateinit var tvTileFavsSub: TextView

    private lateinit var locationManager: LocationManager
    private var sensorManager: SensorManager? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    @Volatile private var voiceEnabled = true
    private var lastSpokenKey = ""
    private var lastGtr1Key = ""
    @Volatile private var lastOverspeedSpeakMs: Long = 0L
    @Volatile private var lastGtr1OverspeedMs: Long = 0L

    @Volatile private var currentLocation: GeoPoint = GeoPoint(-6.200000, 106.816666)
    @Volatile private var hasLocationFix: Boolean = false
    @Volatile private var hasValidBearing: Boolean = false
    @Volatile private var currentHeading: Double = 0.0
    @Volatile private var hasCompassHeading: Boolean = false
    @Volatile private var compassHeadingDeg: Double = 0.0
    @Volatile private var northUpLocked: Boolean = false
    @Volatile private var lastCompassPushMs: Long = 0L
    private val rotMatrix = FloatArray(9)
    private val orientAngles = FloatArray(3)
    private var gravityVals: FloatArray? = null
    private var geomagVals: FloatArray? = null

    @Volatile private var currentSpeedKmh: Int = 0
    @Volatile private var currentSpeedMs: Float = 0f

    @Volatile private var selectedMode: VehicleMode = VehicleMode.MOTORCYCLE
    @Volatile private var avoidTolls: Boolean = true
    @Volatile private var darkMapMode: Boolean = true
    @Volatile private var watchZoom: Int = 16

    // Preview vs Active Navigation state
    @Volatile private var previewDest: GeoPoint? = null
    @Volatile private var previewLabel: String = ""
    @Volatile private var previewRoutes: List<RouteResult> = emptyList()
    @Volatile private var selectedRouteIdx: Int = 0

    @Volatile private var isNavigating: Boolean = false
    @Volatile private var activeRoute: RouteResult? = null
    @Volatile private var activeDestination: GeoPoint? = null
    @Volatile private var activeDestLabel: String = ""
    @Volatile private var currentStepIndex: Int = 0
    @Volatile private var lastRerouteMs: Long = 0L

    // v4.0 Hiking/Trail & Auto Heading Back state
    @Volatile private var maxRouteProgressMeters: Double = 0.0
    @Volatile private var reverseMotionStreak: Int = 0
    @Volatile private var lastClosestRouteIdx: Int = 0
    @Volatile private var isHeadingBackMode: Boolean = false
    @Volatile private var lastTurnStepIdx: Int = -1
    @Volatile private var currentStepInitialDist: Double = 200.0
    @Volatile private var lastWakeAlertMs: Long = 0L
    @Volatile private var lastOffRouteSpeakMs: Long = 0L
    private val viaPoints = mutableListOf<GeoPoint>()
    private val viaLabels = mutableListOf<String>()
    @Volatile private var pendingGpxExportXml: String? = null

    private val gpxPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            promptGpxImportMode(uri)
        }
    }

    private val gpxExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/gpx+xml")
    ) { uri: Uri? ->
        val xml = pendingGpxExportXml
        pendingGpxExportXml = null
        if (uri != null && !xml.isNullOrBlank()) {
            thread {
                val ok = try {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(xml.toByteArray(Charsets.UTF_8))
                    }
                    true
                } catch (_: Exception) {
                    false
                }
                runOnUiThread {
                    Toast.makeText(
                        this,
                        if (ok) "File .gpx berhasil disimpan!" else "Gagal menyimpan file .gpx",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    @Volatile private var lastMapRenderMs: Long = 0L
    @Volatile private var lastMapPos: GeoPoint? = null
    @Volatile private var lastMapHeading: Double = -999.0
    @Volatile private var lastMapZoom: Int = -1
    @Volatile private var lastMapDark: Boolean = true
    @Volatile private var lastMapNorthUp: Boolean = false
    @Volatile private var isRenderingMap: Boolean = false

    private val routeLines = mutableListOf<Polyline>()
    private val waypointMarkers = mutableListOf<Marker>()
    private var userMarker: Marker? = null
    private var destMarker: Marker? = null
    private var startMarker: Marker? = null

    private val suggestions = mutableListOf<PlaceSuggestion>()
    private lateinit var suggestionAdapter: SuggestionAdapter
    private var searchRequestSeq = 0
    private var pendingSearchRunnable: Runnable? = null

    private val uiHandler = Handler(Looper.getMainLooper())
    private val statusTicker = object : Runnable {
        override fun run() {
            refreshStatusLabels()
            uiHandler.postDelayed(this, 2000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val osmBase = File(filesDir, "osmdroid").apply { mkdirs() }
        val osmTiles = File(cacheDir, "osmdroid_tiles").apply { mkdirs() }
        Configuration.getInstance().apply {
            osmdroidBasePath = osmBase
            osmdroidTileCache = osmTiles
            userAgentValue = "$packageName/3.0.1"
        }
        NavMapRenderer.init(this)
        createGtr1NotificationChannel()

        northUpLocked = SavedPlacesManager.isNorthUpLocked(this)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager

        val handleWatchZoom: (Int) -> Unit = { newZoom ->
            if (newZoom != watchZoom) {
                watchZoom = newZoom
                pushPayload(active = isNavigating, forceMapRender = true)
            }
        }
        val handleWatchToggleCompass: (Boolean?) -> Unit = { forcedState ->
            runOnUiThread {
                val next = forcedState ?: !northUpLocked
                if (next != northUpLocked) {
                    setNorthUpLockedState(next, showToast = false)
                }
            }
        }
        NavLocalServer.onZoomRequested = handleWatchZoom
        NavLocalServer.onCompassLockRequested = handleWatchToggleCompass
        NavLocalServer.start()

        HuaweiWearBridge.onZoomRequested = handleWatchZoom
        HuaweiWearBridge.onToggleCompassRequested = { handleWatchToggleCompass(null) }
        if (SavedPlacesManager.isHuaweiEnabled(this)) {
            HuaweiWearBridge.connectAndAuthorize(this)
        }

        setContentView(R.layout.activity_main)

        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        val topOverlay = findViewById<View>(R.id.topOverlay)
        val bottomOverlay = findViewById<View>(R.id.bottomOverlay)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootLayout)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            topOverlay.setPadding(dp(12), bars.top + dp(8), dp(12), 0)
            bottomOverlay.setPadding(0, 0, 0, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

        bindViews()
        setupMap()
        setupSearch()
        setupQuickPlaces()
        setupVehicleControls()
        setupActionButtons()
        setupIdleSheet()
        updateCompassLockUI()
        playEntranceMotion()

        tts = TextToSpeech(this, this)

        requestPermissionsAndStart()
        uiHandler.post(statusTicker)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun bindViews() {
        mapView = findViewById(R.id.mapView)
        etSearch = findViewById(R.id.etSearch)
        btnClearSearch = findViewById(R.id.btnClearSearch)
        lvSuggestions = findViewById(R.id.lvSuggestions)
        searchCard = findViewById(R.id.searchCard)
        quickPlacesBar = findViewById(R.id.quickPlacesBar)
        btnQuickHome = findViewById(R.id.btnQuickHome)
        btnQuickWork = findViewById(R.id.btnQuickWork)
        btnQuickFavs = findViewById(R.id.btnQuickFavs)
        btnImportGpx = findViewById(R.id.btnImportGpx)
        btnQuickPoi = findViewById(R.id.btnQuickPoi)
        btnRecordTrip = findViewById(R.id.btnRecordTrip)
        btnTripHistory = findViewById(R.id.btnTripHistory)
        navTopBanner = findViewById(R.id.navTopBanner)
        tvNavArrow = findViewById(R.id.tvNavArrow)
        tvNavDistance = findViewById(R.id.tvNavDistance)
        tvNavInstruction = findViewById(R.id.tvNavInstruction)
        tvPhoneSpeedLimit = findViewById(R.id.tvPhoneSpeedLimit)
        btnVoiceToggle = findViewById(R.id.btnVoiceToggle)
        btnMapTheme = findViewById(R.id.btnMapTheme)
        btnCompassLock = findViewById(R.id.btnCompassLock)
        btnSettings = findViewById(R.id.btnSettings)
        idleBottomBar = findViewById(R.id.idleBottomBar)
        tvIdleStatus = findViewById(R.id.tvIdleStatus)
        routePreviewSheet = findViewById(R.id.routePreviewSheet)
        tvPreviewTitle = findViewById(R.id.tvPreviewTitle)
        btnSavePlace = findViewById(R.id.btnSavePlace)
        btnDownloadRouteOffline = findViewById(R.id.btnDownloadRouteOffline)
        tvPreviewSummary = findViewById(R.id.tvPreviewSummary)
        tvPreviewNote = findViewById(R.id.tvPreviewNote)
        tvPreviewWeather = findViewById(R.id.tvPreviewWeather)
        btnAddStop = findViewById(R.id.btnAddStop)
        btnExportGpx = findViewById(R.id.btnExportGpx)
        cbAvoidTolls = findViewById(R.id.cbAvoidTolls)
        altRoutesContainer = findViewById(R.id.altRoutesContainer)
        chipCar = findViewById(R.id.chipCar)
        chipMotor = findViewById(R.id.chipMotor)
        chipBike = findViewById(R.id.chipBike)
        chipWalk = findViewById(R.id.chipWalk)
        chipHike = findViewById(R.id.chipHike)
        chipBus = findViewById(R.id.chipBus)
        activeNavBottomBar = findViewById(R.id.activeNavBottomBar)
        tvActiveEta = findViewById(R.id.tvActiveEta)
        tvActiveMeta = findViewById(R.id.tvActiveMeta)
        btnHeadingBack = findViewById(R.id.btnHeadingBack)
        turnProgressBar = findViewById(R.id.turnProgressBar)
        tvSpeedValue = findViewById(R.id.tvSpeedValue)
        tvStatTime = findViewById(R.id.tvStatTime)
        tvStatDist = findViewById(R.id.tvStatDist)
        tvStatArrival = findViewById(R.id.tvStatArrival)
        tvTileHomeSub = findViewById(R.id.tvTileHomeSub)
        tvTileWorkSub = findViewById(R.id.tvTileWorkSub)
        tvTileFavsSub = findViewById(R.id.tvTileFavsSub)
    }


    // ---- Pass 2 motion + idle sheet (UI only) ----
    private fun animationsEnabled(): Boolean = try {
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    } catch (_: Exception) { true }

    /** Sheet enters from below with a spring-like overshoot; purpose: show where it came from. */
    private fun showSheet(view: View) {
        if (view.visibility == View.VISIBLE) return
        view.visibility = View.VISIBLE
        if (!animationsEnabled()) return
        view.post {
            val h = if (view.height > 0) view.height.toFloat() else dp(220).toFloat()
            view.translationY = h * 0.55f
            view.alpha = 0f
            view.animate().translationY(0f).alpha(1f).setDuration(340)
                .setInterpolator(OvershootInterpolator(0.9f)).start()
        }
    }

    private fun hideSheet(view: View) {
        if (view.visibility != View.VISIBLE) { view.visibility = View.GONE; return }
        if (!animationsEnabled()) { view.visibility = View.GONE; return }
        view.animate().translationY(dp(36).toFloat()).alpha(0f).setDuration(170)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { view.visibility = View.GONE; view.translationY = 0f; view.alpha = 1f }
            .start()
    }

    private fun showBanner(view: View) {
        if (view.visibility == View.VISIBLE) return
        view.visibility = View.VISIBLE
        if (!animationsEnabled()) return
        view.post {
            view.translationY = -dp(28).toFloat(); view.alpha = 0f
            view.animate().translationY(0f).alpha(1f).setDuration(300)
                .setInterpolator(OvershootInterpolator(0.7f)).start()
        }
    }

    private fun showSuggestions() {
        if (lvSuggestions.visibility == View.VISIBLE) return
        lvSuggestions.visibility = View.VISIBLE
        if (!animationsEnabled()) return
        lvSuggestions.translationY = -dp(10).toFloat(); lvSuggestions.alpha = 0f
        lvSuggestions.animate().translationY(0f).alpha(1f).setDuration(200)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    /** Press feedback: slight scale down on touch, spring back on release. */
    @SuppressLint("ClickableViewAccessibility")
    private fun pressFeedback(vararg views: View) {
        for (v in views) {
            v.setOnTouchListener { view, event ->
                if (animationsEnabled()) {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start()
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                            view.animate().scaleX(1f).scaleY(1f).setDuration(180)
                                .setInterpolator(OvershootInterpolator(2.2f)).start()
                    }
                }
                false
            }
        }
    }

    private fun playEntranceMotion() {
        if (!animationsEnabled()) return
        val right = findViewById<LinearLayout>(R.id.rightControls)
        right.post {
            for (i in 0 until right.childCount) {
                val child = right.getChildAt(i)
                child.alpha = 0f; child.translationX = dp(18).toFloat()
                child.animate().alpha(1f).translationX(0f).setStartDelay(70L * i)
                    .setDuration(260).setInterpolator(DecelerateInterpolator()).start()
            }
        }
        idleBottomBar.post {
            idleBottomBar.translationY = dp(60).toFloat(); idleBottomBar.alpha = 0f
            idleBottomBar.animate().translationY(0f).alpha(1f).setDuration(380)
                .setInterpolator(OvershootInterpolator(0.8f)).start()
        }
    }

    private fun setupIdleSheet() {
        val tileHome = findViewById<View>(R.id.tileHome)
        val tileWork = findViewById<View>(R.id.tileWork)
        val tileFavs = findViewById<View>(R.id.tileFavs)
        tileHome.setOnClickListener { btnQuickHome.performClick() }
        tileHome.setOnLongClickListener { btnQuickHome.performLongClick() }
        tileWork.setOnClickListener { btnQuickWork.performClick() }
        tileWork.setOnLongClickListener { btnQuickWork.performLongClick() }
        tileFavs.setOnClickListener { btnQuickFavs.performClick() }
        val poiPairs = listOf(
            R.id.poiFuel to PoiCategory.FUEL,
            R.id.poiMosque to PoiCategory.MOSQUE,
            R.id.poiCafe to PoiCategory.CAFE,
            R.id.poiWorkshop to PoiCategory.WORKSHOP,
            R.id.poiClinic to PoiCategory.CLINIC
        )
        val poiViews = poiPairs.map { (id, cat) ->
            findViewById<View>(id).also { v -> v.setOnClickListener { searchPoiCategory(cat, addAsViaStop = false) } }
        }
        pressFeedback(
            tileHome, tileWork, tileFavs, *poiViews.toTypedArray(),
            btnImportGpx, btnRecordTrip, btnTripHistory,
            chipCar, chipMotor, chipBike, chipWalk, chipHike, chipBus,
            btnAddStop, btnExportGpx,
            findViewById(R.id.btnStartNav), findViewById(R.id.btnDownloadRouteOffline),
            findViewById(R.id.btnShowSteps), btnHeadingBack,
            findViewById(R.id.btnStopNav), findViewById(R.id.btnSearchAction)
        )
    }

    private fun setupMap() {
        // Direct in-process tile provider backed by NavMapRenderer's shared disk cache
        // (filesDir/offline_tiles) + 4-mirror HTTPS fallback. No 127.0.0.1 HTTP loopback or SqlTileWriter!
        val sharedTileSource = XYTileSource(
            "AmazfitSharedOSM",
            0,
            19,
            256,
            ".png",
            arrayOf("https://tile.openstreetmap.org/")
        )
        val directProvider = MapTileProviderArray(
            sharedTileSource,
            SimpleRegisterReceiver(this),
            arrayOf(SharedTileModuleProvider())
        )
        mapView.setTileProvider(directProvider)
        mapView.setUseDataConnection(true)
        mapView.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        applyMapTheme()
        mapView.setMultiTouchControls(true)
        mapView.controller.setZoom(16.0)
        mapView.controller.setCenter(currentLocation)

        userMarker = Marker(mapView).apply {
            position = currentLocation
            title = "Posisi Anda"
            icon = createUserDotDrawable()
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        }
        mapView.overlays.add(userMarker)

        val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                lvSuggestions.visibility = View.GONE
                hideKeyboard()
                return false
            }

            override fun longPressHelper(p: GeoPoint?): Boolean {
                if (p != null && !isNavigating) {
                    lvSuggestions.visibility = View.GONE
                    hideKeyboard()
                    openRoutePreview(p, "Titik di Peta (%.4f, %.4f)".format(p.latitude, p.longitude))
                }
                return true
            }
        })
        mapView.overlays.add(eventsOverlay)
    }

    private fun createUserDotDrawable(): BitmapDrawable {
        val sz = dp(28)
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = sz / 2f
        c.drawCircle(r, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#330E5B43")
        })
        c.drawCircle(r, r, r * 0.56f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        })
        c.drawCircle(r, r, r * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E5B43")
        })
        return BitmapDrawable(resources, bmp)
    }

    private fun createPinDiscDrawable(colorHex: String): BitmapDrawable {
        val sz = dp(30)
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = sz / 2f
        c.drawCircle(r, r, r * 0.92f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        c.drawCircle(r, r, r * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(colorHex)
        })
        c.drawCircle(r, r, r * 0.26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        return BitmapDrawable(resources, bmp)
    }

    private fun applyMapTheme() {
        val overlay = mapView.overlayManager.tilesOverlay
        if (darkMapMode) {
            overlay.setColorFilter(NavMapRenderer.createDarkMapColorFilter())
            // Loading tiles also pass through the invert filter, so pre-invert tones render deep AMOLED dark
            overlay.loadingBackgroundColor = Color.parseColor("#EFECE8")
            overlay.loadingLineColor = Color.parseColor("#DCD7D0")
        } else {
            overlay.setColorFilter(null)
            overlay.loadingBackgroundColor = Color.parseColor("#FFF6E9")
            overlay.loadingLineColor = Color.parseColor("#E7DCC8")
        }
        btnMapTheme.setImageResource(if (darkMapMode) R.drawable.ic_sun else R.drawable.ic_moon)
        mapView.invalidate()
    }

    private fun setupSearch() {
        suggestionAdapter = SuggestionAdapter()
        lvSuggestions.adapter = suggestionAdapter

        lvSuggestions.setOnItemClickListener { _, _, position, _ ->
            val item = suggestions.getOrNull(position) ?: return@setOnItemClickListener
            lvSuggestions.visibility = View.GONE
            hideKeyboard()
            etSearch.setText(item.name)
            saveRecentPlace(item)
            openRoutePreview(item.location, item.name)
        }

        etSearch.setOnFocusChangeListener { _, hasFocus ->
            searchCard.setBackgroundResource(
                if (hasFocus) R.drawable.bg_search_bar_focused else R.drawable.bg_search_bar
            )
            searchCard.elevation = if (hasFocus) dp(10).toFloat() else dp(6).toFloat()
            if (hasFocus && etSearch.text.isNullOrBlank()) {
                showRecentSearches()
            }
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim().orEmpty()
                btnClearSearch.visibility = if (q.isNotEmpty()) View.VISIBLE else View.GONE
                pendingSearchRunnable?.let { uiHandler.removeCallbacks(it) }
                if (q.length < 2) {
                    if (etSearch.hasFocus() && q.isEmpty()) showRecentSearches()
                    else lvSuggestions.visibility = View.GONE
                    return
                }
                val r = Runnable { fetchAutocomplete(q) }
                pendingSearchRunnable = r
                uiHandler.postDelayed(r, 350L)
            }
        })

        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                executeDirectSearch()
                true
            } else false
        }

        btnClearSearch.setOnClickListener {
            etSearch.setText("")
            lvSuggestions.visibility = View.GONE
        }

        findViewById<View>(R.id.btnSearchAction).setOnClickListener {
            executeDirectSearch()
        }
    }

    private fun setupVehicleControls() {
        val chips = mapOf(
            VehicleMode.CAR to chipCar,
            VehicleMode.MOTORCYCLE to chipMotor,
            VehicleMode.BIKE to chipBike,
            VehicleMode.WALK to chipWalk,
            VehicleMode.HIKE to chipHike,
            VehicleMode.BUS to chipBus
        )
        for ((mode, view) in chips) {
            view.setOnClickListener {
                if (selectedMode != mode) {
                    selectedMode = mode
                    if (mode == VehicleMode.MOTORCYCLE) {
                        avoidTolls = true
                        cbAvoidTolls.isChecked = true
                    }
                    updateVehicleChipUI()
                    recalculatePreviewRoute()
                }
            }
        }
        cbAvoidTolls.isChecked = avoidTolls
        cbAvoidTolls.setOnCheckedChangeListener { _, isChecked ->
            avoidTolls = isChecked
            recalculatePreviewRoute()
        }
        updateVehicleChipUI()
    }

    private fun updateVehicleChipUI() {
        val pairs = listOf(
            VehicleMode.CAR to chipCar,
            VehicleMode.MOTORCYCLE to chipMotor,
            VehicleMode.BIKE to chipBike,
            VehicleMode.WALK to chipWalk,
            VehicleMode.HIKE to chipHike,
            VehicleMode.BUS to chipBus
        )
        for ((mode, chip) in pairs) {
            val active = mode == selectedMode
            chip.setBackgroundResource(if (active) R.drawable.bg_chip_active_ripple else R.drawable.bg_chip_idle_ripple)
            val chipColor = if (active) Color.parseColor("#FFFBF2") else Color.parseColor("#1B2420")
            chip.setTextColor(chipColor)
            chip.compoundDrawableTintList = ColorStateList.valueOf(chipColor)
        }
        cbAvoidTolls.visibility = when (selectedMode) {
            VehicleMode.CAR, VehicleMode.BUS -> View.VISIBLE
            else -> View.GONE
        }
    }

    private fun setupQuickPlaces() {
        refreshQuickPlacesUI()

        btnQuickHome.setOnClickListener {
            val home = SavedPlacesManager.getHome(this)
            if (home != null) {
                openRoutePreview(home.toGeoPoint(), home.name)
            } else {
                promptSetHomeOrWork(isHome = true)
            }
        }
        btnQuickHome.setOnLongClickListener {
            promptEditHomeOrWork(isHome = true)
            true
        }

        btnQuickWork.setOnClickListener {
            val work = SavedPlacesManager.getWork(this)
            if (work != null) {
                openRoutePreview(work.toGeoPoint(), work.name)
            } else {
                promptSetHomeOrWork(isHome = false)
            }
        }
        btnQuickWork.setOnLongClickListener {
            promptEditHomeOrWork(isHome = false)
            true
        }

        btnQuickFavs.setOnClickListener {
            showFavoritesDialog()
        }

        btnImportGpx.setOnClickListener {
            try {
                gpxPickerLauncher.launch(arrayOf("application/gpx+xml", "application/xml", "text/xml", "*/*"))
            } catch (_: Exception) {
                Toast.makeText(this, "Tidak dapat membuka pemilih file GPX", Toast.LENGTH_SHORT).show()
            }
        }

        btnQuickPoi.setOnClickListener {
            showPoiCategoryDialog(addAsViaStop = false)
        }

        btnRecordTrip.setOnClickListener {
            toggleTripRecording()
        }

        btnTripHistory.setOnClickListener {
            showTripHistoryDialog()
        }

        btnAddStop.setOnClickListener {
            showMultiStopDialog()
        }

        btnExportGpx.setOnClickListener {
            val route = previewRoutes.getOrNull(selectedRouteIdx)
            if (route == null || route.geometry.size < 2) {
                Toast.makeText(this, "Tunggu rute selesai dihitung", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val title = previewLabel.ifBlank { "Rute Touring" }
            pendingGpxExportXml = GpxAndElevationManager.exportRouteToGpx(route, title)
            val safeFile = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "route" } + ".gpx"
            try {
                gpxExportLauncher.launch(safeFile)
            } catch (_: Exception) {
                Toast.makeText(this, "Tidak dapat membuka dialog simpan GPX", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun promptGpxImportMode(uri: Uri) {
        val modes = arrayOf(
            "Hiking / Trail (3.5 km/j + Elevasi)",
            "Touring Motor (Bebas Tol + Speed Sign)",
            "Bersepeda / Gowes (20 km/j + ClimbPro)"
        )
        AlertDialog.Builder(this)
            .setTitle("Pilih Mode untuk File GPX")
            .setItems(modes) { _, which ->
                val targetMode = when (which) {
                    1 -> VehicleMode.MOTORCYCLE
                    2 -> VehicleMode.BIKE
                    else -> VehicleMode.HIKE
                }
                importGpxUri(uri, targetMode)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun importGpxUri(uri: Uri, targetMode: VehicleMode) {
        val displayName = resolveDisplayName(uri) ?: "Jalur GPX"
        Toast.makeText(this, "Membaca GPX (${targetMode.shortLabel}): $displayName...", Toast.LENGTH_SHORT).show()
        thread {
            val parsed = try {
                contentResolver.openInputStream(uri)?.use { input ->
                    GpxAndElevationManager.parseGpx(input, displayName, targetMode)
                }
            } catch (_: Exception) {
                null
            }
            val enriched = if (parsed != null) {
                GpxAndElevationManager.enrichRouteWithElevation(parsed)
            } else null

            runOnUiThread {
                if (enriched == null || enriched.geometry.size < 2) {
                    Toast.makeText(this, "File GPX tidak valid atau kosong", Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                viaPoints.clear()
                viaLabels.clear()
                updateAddStopButtonUI()
                selectedMode = targetMode
                updateVehicleChipUI()
                previewDest = enriched.geometry.last()
                previewLabel = enriched.summaryLabel.removePrefix("GPX: ").ifBlank { displayName }
                val prefix = when (targetMode) {
                    VehicleMode.MOTORCYCLE -> ""
                    VehicleMode.BIKE -> ""
                    else -> ""
                }
                tvPreviewTitle.text = "$prefix$previewLabel"
                updateSaveStarUI()
                previewRoutes = listOf(enriched)
                selectedRouteIdx = 0
                hideSheet(idleBottomBar)
                showSheet(routePreviewSheet)
                renderPreviewRoutesOnMap()
                updatePreviewSummaryUI()
                fetchAndShowDestinationWeather(enriched.geometry.last())
                val wpInfo = if (enriched.waypoints.isNotEmpty()) " • ${enriched.waypoints.size} waypoint" else ""
                Toast.makeText(this, "GPX dimuat$wpInfo! Tekan Mulai navigasi", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showPoiCategoryDialog(addAsViaStop: Boolean) {
        val categories = PoiCategory.values()
        val labels = categories.map { it.label }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(if (addAsViaStop) "Tambah Titik Singgah dari POI" else "Cari POI Terdekat (3.5 km)")
            .setItems(labels) { _, which ->
                searchPoiCategory(categories[which], addAsViaStop)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun searchPoiCategory(cat: PoiCategory, addAsViaStop: Boolean) {
                val searchCenter = if (addAsViaStop && previewDest != null) {
                    GeoPoint(
                        (currentLocation.latitude + previewDest!!.latitude) / 2.0,
                        (currentLocation.longitude + previewDest!!.longitude) / 2.0
                    )
                } else {
                    currentLocation
                }
                Toast.makeText(this, "Mencari ${cat.label} terdekat...", Toast.LENGTH_SHORT).show()
                thread {
                    val pois = TouringServicesManager.searchNearbyPois(searchCenter, cat)
                    runOnUiThread {
                        if (pois.isEmpty()) {
                            Toast.makeText(this, "${cat.label} tidak ditemukan di radius 3.5 km", Toast.LENGTH_SHORT).show()
                            return@runOnUiThread
                        }
                        val poiLabels = pois.map { "${it.name} (${formatDistance(it.distanceMeters)})" }.toTypedArray()
                        AlertDialog.Builder(this)
                            .setTitle("${cat.label} Terdekat")
                            .setItems(poiLabels) { _, idx ->
                                val picked = pois[idx]
                                if (addAsViaStop && previewDest != null) {
                                    viaPoints.add(picked.location)
                                    viaLabels.add(picked.name)
                                    updateAddStopButtonUI()
                                    recalculatePreviewRoute()
                                    Toast.makeText(this, "Ditambahkan singgah: ${picked.name}", Toast.LENGTH_SHORT).show()
                                } else {
                                    openRoutePreview(picked.location, picked.name)
                                }
                            }
                            .setNegativeButton("Tutup", null)
                            .show()
                    }
                }
    }

    private fun showMultiStopDialog() {
        val opts = mutableListOf(
            "Tambah dari POI (SPBU / Masjid / Rest Area)",
            "Tambah dari Favorit / Rumah / Kantor"
        )
        if (viaPoints.isNotEmpty()) {
            opts.add("Hapus Semua Titik Singgah (${viaPoints.size})")
        }
        val title = if (viaLabels.isEmpty()) "Multi-Stop Touring Planner" else "Singgah: ${viaLabels.joinToString(" → ")}"
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(opts.toTypedArray()) { _, which ->
                when (which) {
                    0 -> showPoiCategoryDialog(addAsViaStop = true)
                    1 -> {
                        val saved = mutableListOf<SavedPlace>()
                        SavedPlacesManager.getHome(this)?.let { saved.add(it) }
                        SavedPlacesManager.getWork(this)?.let { saved.add(it) }
                        saved.addAll(SavedPlacesManager.getFavorites(this))
                        if (saved.isEmpty()) {
                            Toast.makeText(this, "Belum ada lokasi tersimpan", Toast.LENGTH_SHORT).show()
                        } else {
                            val names = saved.map { it.name }.toTypedArray()
                            AlertDialog.Builder(this)
                                .setTitle("Pilih Lokasi Singgah")
                                .setItems(names) { _, idx ->
                                    val sp = saved[idx]
                                    viaPoints.add(sp.toGeoPoint())
                                    viaLabels.add(sp.name)
                                    updateAddStopButtonUI()
                                    recalculatePreviewRoute()
                                }
                                .setNegativeButton("Batal", null)
                                .show()
                        }
                    }
                    2 -> {
                        viaPoints.clear()
                        viaLabels.clear()
                        updateAddStopButtonUI()
                        recalculatePreviewRoute()
                    }
                }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun updateAddStopButtonUI() {
        if (::btnAddStop.isInitialized) {
            btnAddStop.text = "Singgah (${viaPoints.size})"
        }
    }

    private fun toggleTripRecording() {
        if (!TripRecorder.isRecording) {
            autoRecordedThisNav = false
            TripRecorder.start()
            btnRecordTrip.text = "Stop"
            btnRecordTrip.setTextColor(Color.parseColor("#C62828"))
            btnRecordTrip.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_stop, 0, 0, 0)
            btnRecordTrip.compoundDrawableTintList = ColorStateList.valueOf(Color.parseColor("#C62828"))
            Toast.makeText(this, "Merekam jejak perjalanan (Laporan 3D & GPX aktif)!", Toast.LENGTH_SHORT).show()
        } else {
            val defaultTitle = activeDestLabel.ifBlank {
                "Rekaman ${SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID")).format(Date())}"
            }
            val modeLbl = activeRoute?.mode?.shortLabel ?: selectedMode.shortLabel
            val record = TripRecorder.buildTripRecord(defaultTitle, modeLbl)
            val summary = TripRecorder.stop()
            autoRecordedThisNav = false
            btnRecordTrip.text = "Rekam"
            btnRecordTrip.setTextColor(Color.parseColor("#C62828"))
            btnRecordTrip.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_record, 0, 0, 0)
            btnRecordTrip.compoundDrawableTintList = ColorStateList.valueOf(Color.parseColor("#C62828"))
            if (record != null && summary.pointCount >= 2) {
                TripHistoryManager.saveTrip(this, record)
                openTripReport(record.id, isDemo = false)
            } else {
                Toast.makeText(
                    this,
                    "Rekaman terlalu singkat (${summary.pointCount} titik GPS). Bergerak minimal >15 m untuk Laporan 3D.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun showTripHistoryDialog() {
        val trips = TripHistoryManager.loadTrips(this)
        val items = mutableListOf<String>()
        val dateFmt = SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID"))
        for (t in trips) {
            items.add("${t.title}\n    ${t.modeLabel} • ${formatDistance(t.distanceMeters)} • +${t.climbMeters} m • ${dateFmt.format(Date(t.endTimeMs))}")
        }
        items.add("Preview Demo 3D (Touring Puncak Bromo 18.4 km)")

        AlertDialog.Builder(this)
            .setTitle("Riwayat & Laporan 3D (${trips.size})")
            .setItems(items.toTypedArray()) { _, which ->
                if (which < trips.size) {
                    openTripReport(trips[which].id, isDemo = false)
                } else {
                    openTripReport(null, isDemo = true)
                }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun openTripReport(tripId: String?, isDemo: Boolean) {
        val i = Intent(this, TripReportActivity::class.java).apply {
            if (!tripId.isNullOrBlank()) putExtra(TripReportActivity.EXTRA_TRIP_ID, tripId)
            putExtra(TripReportActivity.EXTRA_DEMO_MODE, isDemo)
        }
        startActivity(i)
    }

    private fun finalizeTripAndOpenReportIfEligible(minDistMeters: Double, minPoints: Int) {
        if (!TripRecorder.isRecording) return
        val summary = TripRecorder.getSummary()
        val destTitle = activeDestLabel.ifBlank { "Perjalanan Amazfit Nav" }
        val modeLbl = activeRoute?.mode?.shortLabel ?: selectedMode.shortLabel
        val record = if (summary.pointCount >= minPoints && summary.distanceMeters >= minDistMeters) {
            TripRecorder.buildTripRecord(destTitle, modeLbl)
        } else {
            null
        }
        TripRecorder.stop()
        autoRecordedThisNav = false
        runOnUiThread {
            btnRecordTrip.text = "Rekam"
            btnRecordTrip.setTextColor(Color.parseColor("#C62828"))
            btnRecordTrip.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_record, 0, 0, 0)
            btnRecordTrip.compoundDrawableTintList = ColorStateList.valueOf(Color.parseColor("#C62828"))
            if (record != null) {
                TripHistoryManager.saveTrip(this, record)
                openTripReport(record.id, isDemo = false)
            }
        }
    }

    private fun fetchAndShowDestinationWeather(dest: GeoPoint) {
        tvPreviewWeather.visibility = View.GONE
        thread {
            val summary = TouringServicesManager.fetchWeatherSummary(dest.latitude, dest.longitude)
            runOnUiThread {
                if (previewDest != dest || summary.isNullOrBlank()) return@runOnUiThread
                tvPreviewWeather.text = summary
                tvPreviewWeather.visibility = View.VISIBLE
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }

    private fun refreshQuickPlacesUI() {
        val home = SavedPlacesManager.getHome(this)
        val work = SavedPlacesManager.getWork(this)
        val favCount = SavedPlacesManager.getFavorites(this).size
        btnQuickHome.text = if (home != null) "Rumah ✓" else "Rumah"
        btnQuickWork.text = if (work != null) "Kantor ✓" else "Kantor"
        btnQuickFavs.text = if (favCount > 0) "Favorit ($favCount)" else "Favorit"
        if (::tvTileHomeSub.isInitialized) {
            tvTileHomeSub.text = home?.name ?: "Ketuk untuk atur"
            tvTileWorkSub.text = work?.name ?: "Ketuk untuk atur"
            tvTileFavsSub.text = if (favCount > 0) "$favCount tempat tersimpan" else "Belum ada simpanan"
        }
    }

    private fun promptSetHomeOrWork(isHome: Boolean) {
        val title = if (isHome) "Rumah" else "Kantor"
        AlertDialog.Builder(this)
            .setTitle("Lokasi $title Belum Disimpan")
            .setMessage("Anda dapat menyimpan posisi GPS saat ini sebagai $title, atau cari alamat di kolom pencarian lalu tekan ikon bintang.")
            .setPositiveButton("Simpan Posisi Saat Ini") { _, _ ->
                val place = SavedPlace(
                    name = title,
                    subtitle = "%.5f, %.5f".format(currentLocation.latitude, currentLocation.longitude),
                    lat = currentLocation.latitude,
                    lon = currentLocation.longitude
                )
                if (isHome) SavedPlacesManager.setHome(this, place) else SavedPlacesManager.setWork(this, place)
                refreshQuickPlacesUI()
                Toast.makeText(this, "Lokasi $title berhasil disimpan", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun promptEditHomeOrWork(isHome: Boolean) {
        val title = if (isHome) "Rumah" else "Kantor"
        val current = if (isHome) SavedPlacesManager.getHome(this) else SavedPlacesManager.getWork(this)
        val options = mutableListOf("Simpan Posisi GPS Saat Ini sebagai $title")
        if (current != null) options.add("Hapus Lokasi $title")
        AlertDialog.Builder(this)
            .setTitle("Kelola Lokasi $title")
            .setItems(options.toTypedArray()) { _, which ->
                if (which == 0) {
                    val place = SavedPlace(
                        name = title,
                        subtitle = "%.5f, %.5f".format(currentLocation.latitude, currentLocation.longitude),
                        lat = currentLocation.latitude,
                        lon = currentLocation.longitude
                    )
                    if (isHome) SavedPlacesManager.setHome(this, place) else SavedPlacesManager.setWork(this, place)
                    refreshQuickPlacesUI()
                    Toast.makeText(this, "Lokasi $title diperbarui", Toast.LENGTH_SHORT).show()
                } else {
                    if (isHome) SavedPlacesManager.setHome(this, null) else SavedPlacesManager.setWork(this, null)
                    refreshQuickPlacesUI()
                    Toast.makeText(this, "Lokasi $title dihapus", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun showFavoritesDialog() {
        val favs = SavedPlacesManager.getFavorites(this)
        if (favs.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("Tempat Favorit")
                .setMessage("Belum ada tempat favorit tersimpan.\n\nCari lokasi lalu tekan ikon bintang di panel rute, atau simpan posisi Anda saat ini.")
                .setPositiveButton("+ Simpan Posisi Ini") { _, _ -> showSaveCurrentAsFavoriteDialog() }
                .setNegativeButton("Tutup", null)
                .show()
            return
        }
        val names = favs.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Tempat Favorit (${favs.size})")
            .setItems(names) { _, idx ->
                val chosen = favs[idx]
                openRoutePreview(chosen.toGeoPoint(), chosen.name)
            }
            .setPositiveButton("+ Posisi Ini") { _, _ -> showSaveCurrentAsFavoriteDialog() }
            .setNeutralButton("Hapus...") { _, _ ->
                AlertDialog.Builder(this)
                    .setTitle("Pilih Favorit untuk Dihapus")
                    .setItems(names) { _, idx ->
                        SavedPlacesManager.removeFavorite(this, favs[idx].name)
                        refreshQuickPlacesUI()
                        updateSaveStarUI()
                        Toast.makeText(this, "${favs[idx].name} dihapus", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showSaveCurrentAsFavoriteDialog() {
        val input = EditText(this).apply {
            hint = "Nama tempat (mis. Bengkel, Mall...)"
            setSingleLine(true)
        }
        AlertDialog.Builder(this)
            .setTitle("Simpan Posisi Saat Ini")
            .setView(input)
            .setPositiveButton("Simpan") { _, _ ->
                val name = input.text.toString().trim().ifEmpty { "Favorit" }
                SavedPlacesManager.addFavorite(
                    this,
                    SavedPlace(
                        name = name,
                        subtitle = "%.5f, %.5f".format(currentLocation.latitude, currentLocation.longitude),
                        lat = currentLocation.latitude,
                        lon = currentLocation.longitude
                    )
                )
                refreshQuickPlacesUI()
                Toast.makeText(this, "$name disimpan ke Favorit", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showSavePreviewPlaceDialog() {
        val dest = previewDest ?: return
        val label = previewLabel.ifBlank { "Lokasi Pilihan" }
        val alreadyFav = SavedPlacesManager.isFavorite(this, label)
        val options = arrayOf(
            if (alreadyFav) "Hapus dari Favorit" else "Simpan ke Favorit",
            "Jadikan Alamat Rumah",
            "Jadikan Alamat Kantor"
        )
        AlertDialog.Builder(this)
            .setTitle("Simpan \"$label\"")
            .setItems(options) { _, which ->
                val place = SavedPlace(
                    name = label,
                    subtitle = "%.5f, %.5f".format(dest.latitude, dest.longitude),
                    lat = dest.latitude,
                    lon = dest.longitude
                )
                when (which) {
                    0 -> {
                        if (alreadyFav) {
                            SavedPlacesManager.removeFavorite(this, label)
                            Toast.makeText(this, "Dihapus dari Favorit", Toast.LENGTH_SHORT).show()
                        } else {
                            SavedPlacesManager.addFavorite(this, place)
                            Toast.makeText(this, "Disimpan ke Favorit", Toast.LENGTH_SHORT).show()
                        }
                    }
                    1 -> {
                        SavedPlacesManager.setHome(this, place)
                        Toast.makeText(this, "Alamat Rumah disimpan", Toast.LENGTH_SHORT).show()
                    }
                    2 -> {
                        SavedPlacesManager.setWork(this, place)
                        Toast.makeText(this, "Alamat Kantor disimpan", Toast.LENGTH_SHORT).show()
                    }
                }
                refreshQuickPlacesUI()
                updateSaveStarUI()
            }
            .show()
    }

    private fun updateSaveStarUI() {
        val label = previewLabel
        val isSaved = label.isNotBlank() && (
            SavedPlacesManager.isFavorite(this, label) ||
                SavedPlacesManager.getHome(this)?.name.equals(label, ignoreCase = true) ||
                SavedPlacesManager.getWork(this)?.name.equals(label, ignoreCase = true)
            )
        btnSavePlace.setImageResource(if (isSaved) R.drawable.ic_star else R.drawable.ic_star_outline)
        btnSavePlace.setColorFilter(Color.parseColor(if (isSaved) "#D94F14" else "#5C6B62"))
    }

    private fun setupActionButtons() {
        btnMapTheme.setOnClickListener {
            darkMapMode = !darkMapMode
            applyMapTheme()
            Toast.makeText(
                this,
                if (darkMapMode) "Mode Peta Gelap AMOLED (HP & Jam)" else "Mode Peta Terang (HP & Jam)",
                Toast.LENGTH_SHORT
            ).show()
            pushPayload(active = isNavigating, forceMapRender = true)
        }

        btnCompassLock.setOnClickListener {
            setNorthUpLockedState(!northUpLocked, showToast = true)
        }

        findViewById<View>(R.id.btnMyLocation).setOnClickListener {
            requestPermissionsAndStart()
            mapView.controller.animateTo(currentLocation)
            mapView.controller.setZoom(17.0)
            if (!hasLocationFix) {
                Toast.makeText(this, "Menunggu sinyal GPS/Jaringan...", Toast.LENGTH_SHORT).show()
            }
        }

        btnSettings.setOnClickListener {
            showSettingsDialog()
        }

        findViewById<View>(R.id.btnGuide).setOnClickListener {
            showGuideDialog()
        }

        btnVoiceToggle.setOnClickListener {
            voiceEnabled = !voiceEnabled
            btnVoiceToggle.setImageResource(if (voiceEnabled) R.drawable.ic_volume else R.drawable.ic_volume_off)
            Toast.makeText(this, if (voiceEnabled) "Suara navigasi aktif" else "Suara dibisukan", Toast.LENGTH_SHORT).show()
        }

        btnSavePlace.setOnClickListener {
            showSavePreviewPlaceDialog()
        }

        btnDownloadRouteOffline.setOnClickListener {
            val route = previewRoutes.getOrNull(selectedRouteIdx)
            if (route == null || route.geometry.isEmpty()) {
                Toast.makeText(this, "Tunggu rute selesai dihitung", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            startOfflineDownloadDialog("Unduh Peta Sepanjang Rute") { onProgress ->
                NavMapRenderer.downloadOfflineRoute(route.geometry, onProgress = onProgress)
            }
        }

        findViewById<View>(R.id.btnClosePreview).setOnClickListener {
            closePreview()
        }

        findViewById<Button>(R.id.btnStartNav).setOnClickListener {
            startActiveNavigation()
        }

        findViewById<Button>(R.id.btnShowSteps).setOnClickListener {
            val route = previewRoutes.getOrNull(selectedRouteIdx) ?: return@setOnClickListener
            val items = route.steps.mapIndexed { idx, s ->
                "${idx + 1}. ${s.instruction} (${formatDistance(s.distanceMeters)})"
            }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Daftar Belokan (${route.mode.label})")
                .setItems(items, null)
                .setPositiveButton("Tutup", null)
                .show()
        }

        findViewById<Button>(R.id.btnStopNav).setOnClickListener {
            stopActiveNavigation()
        }

        btnHeadingBack.setOnClickListener {
            triggerHeadingBack(auto = false)
        }
    }

    private fun speedLimitLabel(setting: Int): String = when {
        setting < 0 -> "Otomatis (Data Jalan)"
        setting == 0 -> "Nonaktif"
        else -> "$setting km/j"
    }

    private fun showSettingsDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }

        // 0. Smart Battery Saver: Auto Screen Off & Wake-on-Turn
        val tvBatteryTitle = TextView(this).apply {
            text = "Auto Screen Off (Hemat Baterai Jam)"
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        val swAutoScreenOff = Switch(this).apply {
            text = "Matikan layar otomatis & nyala saat mau belok"
            isChecked = SavedPlacesManager.isAutoScreenOffEnabled(this@MainActivity)
            setPadding(0, dp(4), 0, dp(2))
            setOnCheckedChangeListener { _, checked ->
                SavedPlacesManager.setAutoScreenOffEnabled(this@MainActivity, checked)
                pushPayload(active = isNavigating, forceMapRender = false)
                Toast.makeText(
                    this@MainActivity,
                    if (checked) "Auto Screen Off aktif: layar bangun saat mau belok" else "Layar jam selalu menyala (Always-On)",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        val tvBatteryHint = TextView(this).apply {
            text = "Saat jalan lurus, layar jam otomatis redup/mati untuk hemat baterai. Saat mendekati belokan (≤120 m), waypoint, atau balik arah, layar otomatis menyala + bergetar."
            textSize = 12f
            alpha = 0.78f
            setPadding(0, 0, 0, dp(12))
        }
        container.addView(tvBatteryTitle)
        container.addView(swAutoScreenOff)
        container.addView(tvBatteryHint)

        // 1. Speed limit row
        val tvSpeedTitle = TextView(this).apply {
            text = "Peringatan Batas Kecepatan"
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        val btnSpeedMode = Button(this).apply {
            text = "Batas: ${speedLimitLabel(SavedPlacesManager.getSpeedLimitSetting(this@MainActivity))}"
        }
        btnSpeedMode.setOnClickListener {
            val values = intArrayOf(-1, 40, 50, 60, 80, 100, 0)
            val labels = values.map { speedLimitLabel(it) }.toTypedArray()
            val currentIdx = values.indexOf(SavedPlacesManager.getSpeedLimitSetting(this)).coerceAtLeast(0)
            AlertDialog.Builder(this)
                .setTitle("Pilih Batas Kecepatan")
                .setSingleChoiceItems(labels, currentIdx) { dlg, which ->
                    SavedPlacesManager.setSpeedLimitSetting(this, values[which])
                    btnSpeedMode.text = "Batas: ${speedLimitLabel(values[which])}"
                    pushPayload(active = isNavigating, forceMapRender = false)
                    dlg.dismiss()
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        // 2. Huawei Watch (Fit 5 / Fit 3-4 / GT 3-6 / Watch 3-6) Wear Engine section
        val tvHuaweiTitle = TextView(this).apply {
            text = "Huawei Watch (Fit 5 / GT / Watch — Wear Engine)"
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, dp(14), 0, dp(2))
        }
        val tvHuaweiStatus = TextView(this).apply {
            text = "Status: ${HuaweiWearBridge.getLastStatus()}"
            textSize = 12f
            alpha = 0.85f
            setPadding(0, 0, 0, dp(4))
        }
        val swHuawei = Switch(this).apply {
            text = "Aktifkan Peta Full-Screen Huawei Watch"
            isChecked = SavedPlacesManager.isHuaweiEnabled(this@MainActivity)
            setPadding(0, dp(4), 0, dp(4))
            setOnCheckedChangeListener { _, checked ->
                SavedPlacesManager.setHuaweiEnabled(this@MainActivity, checked)
                if (checked) {
                    tvHuaweiStatus.text = "Status: Menghubungkan ke Huawei Health..."
                    HuaweiWearBridge.connectAndAuthorize(this@MainActivity) { _, msg ->
                        runOnUiThread {
                            tvHuaweiStatus.text = "Status: $msg"
                            refreshStatusLabels()
                        }
                    }
                } else {
                    HuaweiWearBridge.release()
                    tvHuaweiStatus.text = "Status: Nonaktif"
                    refreshStatusLabels()
                }
            }
        }
        val btnHuaweiConfig = Button(this).apply {
            text = "Atur Package / Fingerprint & Hubungkan Huawei"
        }

        // 3. Universal / Legacy Watch turn notifications toggle
        val swGtr1 = Switch(this).apply {
            text = "Notifikasi Universal (Redmi Watch / Mi Band / GTR 1)"
            isChecked = SavedPlacesManager.isGtr1NotifEnabled(this@MainActivity)
            setPadding(0, dp(14), 0, dp(4))
            setOnCheckedChangeListener { _, checked ->
                SavedPlacesManager.setGtr1NotifEnabled(this@MainActivity, checked)
                if (checked) {
                    Toast.makeText(
                        this@MainActivity,
                        "Aktif! Izinkan 'Amazfit Nav' di Mi Fitness / Zepp / Huawei Health → Notifikasi Aplikasi",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
        val tvGtr1Hint = TextView(this).apply {
            text = "Mengirim kartu notifikasi belokan + ETA + sisa jarak + elevasi & waypoint ke Redmi Watch 3 Active, Mi Band, Amazfit GTR 1/2, Garmin, dll."
            textSize = 12f
            alpha = 0.78f
            setPadding(0, 0, 0, dp(14))
        }

        // 4. Offline Maps cache section
        val (tileCount, sizeMb) = NavMapRenderer.getOfflineCacheStats()
        val tvOfflineTitle = TextView(this).apply {
            text = "Peta Offline (HP, Amazfit & Huawei)"
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        val tvOfflineStats = TextView(this).apply {
            text = String.format(Locale.US, "Tersimpan: %d tile (%.1f MB) — berbagi cache HP & Jam", tileCount, sizeMb)
            textSize = 12f
            setPadding(0, dp(4), 0, dp(8))
        }
        val btnDownloadArea = Button(this).apply {
            text = "Unduh Area Sekitar (Radius 3.5 km)"
        }
        val btnClearCache = Button(this).apply {
            text = "Hapus Cache Peta Offline"
        }

        container.addView(tvSpeedTitle)
        container.addView(btnSpeedMode)
        container.addView(tvHuaweiTitle)
        container.addView(tvHuaweiStatus)
        container.addView(swHuawei)
        container.addView(btnHuaweiConfig)
        container.addView(swGtr1)
        container.addView(tvGtr1Hint)
        container.addView(tvOfflineTitle)
        container.addView(tvOfflineStats)
        container.addView(btnDownloadArea)
        container.addView(btnClearCache)

        val scroll = ScrollView(this).apply { addView(container) }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Pengaturan & Peta Offline")
            .setView(scroll)
            .setPositiveButton("Tutup", null)
            .create()

        btnHuaweiConfig.setOnClickListener {
            showHuaweiConfigDialog {
                tvHuaweiStatus.text = "Status: ${HuaweiWearBridge.getLastStatus()}"
                swHuawei.isChecked = SavedPlacesManager.isHuaweiEnabled(this)
                refreshStatusLabels()
            }
        }

        btnDownloadArea.setOnClickListener {
            dialog.dismiss()
            val center = GeoPoint(mapView.mapCenter.latitude, mapView.mapCenter.longitude)
            startOfflineDownloadDialog("Mengunduh Area Sekitar (3.5 km)") { onProgress ->
                NavMapRenderer.downloadOfflineArea(center, radiusKm = 3.5, onProgress = onProgress)
            }
        }

        btnClearCache.setOnClickListener {
            NavMapRenderer.clearOfflineCache()
            mapView.tileProvider.clearTileCache()
            tvOfflineStats.text = "Tersimpan: 0 tile (0.0 MB) — cache dibersihkan"
            Toast.makeText(this, "Cache peta offline dihapus", Toast.LENGTH_SHORT).show()
        }

        dialog.show()
    }

    private fun showHuaweiConfigDialog(onUpdated: () -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }
        val tvPkg = TextView(this).apply { text = "Bundle / Package Name App Jam Huawei:" }
        val etPkg = EditText(this).apply {
            setText(SavedPlacesManager.getHuaweiWatchPkg(this@MainActivity))
            hint = "id.amazfit.navcompanion"
            setSingleLine(true)
        }
        val tvFp = TextView(this).apply {
            text = "Fingerprint (Lite Wearable) atau App ID (HarmonyOS 5+):"
            setPadding(0, dp(10), 0, 0)
        }
        val etFp = EditText(this).apply {
            setText(SavedPlacesManager.getHuaweiWatchFingerprint(this@MainActivity))
            hint = "Tempel fingerprint / App ID dari AppGallery Connect"
        }
        val tvNote = TextView(this).apply {
            text = "Pastikan Huawei Health terhubung ke jam (Fit 5 / GT / Watch) dan aplikasi jam sudah terpasang dari DevEco Studio."
            textSize = 12f
            alpha = 0.78f
            setPadding(0, dp(8), 0, 0)
        }
        box.addView(tvPkg)
        box.addView(etPkg)
        box.addView(tvFp)
        box.addView(etFp)
        box.addView(tvNote)

        AlertDialog.Builder(this)
            .setTitle("Konfigurasi Huawei Watch")
            .setView(box)
            .setPositiveButton("Simpan & Hubungkan") { _, _ ->
                SavedPlacesManager.setHuaweiWatchPkg(this, etPkg.text.toString())
                SavedPlacesManager.setHuaweiWatchFingerprint(this, etFp.text.toString())
                SavedPlacesManager.setHuaweiEnabled(this, true)
                HuaweiWearBridge.connectAndAuthorize(this) { _, msg ->
                    runOnUiThread {
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                        onUpdated()
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun startOfflineDownloadDialog(
        title: String,
        task: ((Int, Int) -> Unit) -> Pair<Int, Int>
    ) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(8))
        }
        val tvProg = TextView(this).apply {
            text = "Menyiapkan daftar peta offline..."
            textSize = 14f
        }
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = false
            max = 100
            progress = 0
            setPadding(0, dp(10), 0, dp(6))
        }
        box.addView(tvProg)
        box.addView(bar)

        val dlg = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setCancelable(false)
            .setNegativeButton("Batal") { _, _ ->
                NavMapRenderer.cancelOfflineDownload()
            }
            .create()
        dlg.show()

        thread(isDaemon = true, name = "OfflineTileDownloader") {
            val (ok, total) = task { done, tot ->
                runOnUiThread {
                    if (!isFinishing && dlg.isShowing) {
                        val pct = if (tot > 0) (done * 100 / tot) else 0
                        bar.progress = pct
                        tvProg.text = "Mengunduh $done / $tot tile ($pct%)..."
                    }
                }
            }
            runOnUiThread {
                if (dlg.isShowing) dlg.dismiss()
                mapView.invalidate()
                Toast.makeText(
                    this,
                    "Peta offline siap: $ok / $total tile tersimpan (HP & Jam)",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun fetchAutocomplete(query: String) {
        val seq = ++searchRequestSeq
        thread {
            val bias = if (hasLocationFix) currentLocation else null
            val list = OsmRouter.searchSuggestions(query, bias, limit = 6)
            runOnUiThread {
                if (seq != searchRequestSeq || isNavigating) return@runOnUiThread
                suggestions.clear()
                suggestions.addAll(list)
                suggestionAdapter.notifyDataSetChanged()
                if (suggestions.isNotEmpty()) showSuggestions() else lvSuggestions.visibility = View.GONE
            }
        }
    }

    private fun executeDirectSearch() {
        hideKeyboard()
        val q = etSearch.text.toString().trim()
        if (q.isEmpty()) {
            Toast.makeText(this, "Ketik tujuan terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }
        if (suggestions.isNotEmpty()) {
            val first = suggestions[0]
            lvSuggestions.visibility = View.GONE
            saveRecentPlace(first)
            openRoutePreview(first.location, first.name)
            return
        }
        Toast.makeText(this, "Mencari \"$q\"...", Toast.LENGTH_SHORT).show()
        thread {
            val bias = if (hasLocationFix) currentLocation else null
            val list = OsmRouter.searchSuggestions(q, bias, limit = 5)
            runOnUiThread {
                if (list.isEmpty()) {
                    Toast.makeText(this, "Lokasi \"$q\" tidak ditemukan", Toast.LENGTH_SHORT).show()
                } else {
                    lvSuggestions.visibility = View.GONE
                    val first = list[0]
                    saveRecentPlace(first)
                    openRoutePreview(first.location, first.name)
                }
            }
        }
    }

    private fun openRoutePreview(dest: GeoPoint, label: String) {
        viaPoints.clear()
        viaLabels.clear()
        updateAddStopButtonUI()
        previewDest = dest
        previewLabel = label
        tvPreviewTitle.text = label
        updateSaveStarUI()
        tvPreviewSummary.text = "Menghitung rute (${selectedMode.label})..."
        tvPreviewNote.text = if (selectedMode == VehicleMode.MOTORCYCLE) "Menghindari jalan tol otomatis" else "Mencari rute terbaik..."
        altRoutesContainer.removeAllViews()
        hideSheet(idleBottomBar)
        showSheet(routePreviewSheet)
        recalculatePreviewRoute()
        fetchAndShowDestinationWeather(dest)
    }

    private fun recalculatePreviewRoute() {
        val dest = previewDest ?: return
        val mode = selectedMode
        val noTolls = avoidTolls || mode == VehicleMode.MOTORCYCLE
        val stopsCopy = viaPoints.toList()
        val stopNamesCopy = viaLabels.toList()
        tvPreviewSummary.text = "Menghitung rute ${mode.label}..."
        thread {
            val rawRoutes = OsmRouter.fetchRoutes(currentLocation, dest, mode, noTolls, stopsCopy)
            // Enrich primary route with real terrain elevation profile + multi-stop waypoints
            val routes = if (rawRoutes.isNotEmpty()) {
                val baseEnriched = GpxAndElevationManager.enrichRouteWithElevation(rawRoutes.first())
                val enrichedFirst = if (stopsCopy.isNotEmpty()) {
                    val stopWps = stopsCopy.mapIndexed { idx, pt ->
                        val (si, _) = OsmRouter.findClosestPoint(pt, baseEnriched.geometry)
                        RouteWaypoint(
                            name = stopNamesCopy.getOrElse(idx) { "Singgah ${idx + 1}" },
                            location = pt,
                            elevationM = baseEnriched.elevations.getOrElse(si) { Double.NaN },
                            shapeIndex = si
                        )
                    }.sortedBy { it.shapeIndex }
                    baseEnriched.copy(waypoints = (stopWps + baseEnriched.waypoints).sortedBy { it.shapeIndex })
                } else {
                    baseEnriched
                }
                listOf(enrichedFirst) + rawRoutes.drop(1)
            } else {
                emptyList()
            }
            runOnUiThread {
                if (previewDest != dest) return@runOnUiThread
                if (routes.isEmpty()) {
                    tvPreviewSummary.text = "Rute tidak ditemukan"
                    tvPreviewNote.text = "Coba ubah titik tujuan atau jenis kendaraan"
                    clearRouteOverlays()
                    return@runOnUiThread
                }
                previewRoutes = routes
                selectedRouteIdx = 0
                renderPreviewRoutesOnMap()
                updatePreviewSummaryUI()
            }
        }
    }

    private fun renderPreviewRoutesOnMap() {
        clearRouteOverlays()
        val dest = previewDest ?: return

        // Draw alternate routes first in muted sage, then selected route with ivory casing + signal orange
        previewRoutes.forEachIndexed { index, r ->
            if (index != selectedRouteIdx) {
                val line = Polyline().apply {
                    setPoints(r.geometry)
                    outlinePaint.color = Color.parseColor("#8A9A8F")
                    outlinePaint.strokeWidth = 8f
                }
                routeLines.add(line)
                mapView.overlays.add(line)
            }
        }
        previewRoutes.getOrNull(selectedRouteIdx)?.let { selected ->
            val casing = Polyline().apply {
                setPoints(selected.geometry)
                outlinePaint.color = Color.parseColor("#FFFBF2")
                outlinePaint.strokeWidth = 19f
            }
            routeLines.add(casing)
            mapView.overlays.add(casing)
            val line = Polyline().apply {
                setPoints(selected.geometry)
                outlinePaint.color = Color.parseColor("#E85D1F")
                outlinePaint.strokeWidth = 12f
            }
            routeLines.add(line)
            mapView.overlays.add(line)

            // Draw waypoint markers (e.g. Summit, Pos 1, Start)
            for (wp in selected.waypoints) {
                val m = Marker(mapView).apply {
                    position = wp.location
                    title = if (!wp.elevationM.isNaN()) "${wp.name} (${wp.elevationM.roundToInt()} m)" else wp.name
                    icon = createPinDiscDrawable("#66794A")
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                }
                waypointMarkers.add(m)
                mapView.overlays.add(m)
            }

            if (selected.geometry.size >= 2) {
                val box = BoundingBox.fromGeoPoints(selected.geometry)
                mapView.zoomToBoundingBox(box, true, 160)
            }
        }

        destMarker?.let { mapView.overlays.remove(it) }
        destMarker = Marker(mapView).apply {
            position = dest
            title = previewLabel
            icon = createPinDiscDrawable("#D94F14")
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        }
        mapView.overlays.add(destMarker)
        startMarker?.let { mapView.overlays.remove(it) }
        previewRoutes.getOrNull(selectedRouteIdx)?.geometry?.firstOrNull()?.let { start ->
            startMarker = Marker(mapView).apply {
                position = start
                title = "Titik awal"
                icon = createPinDiscDrawable("#0E5B43")
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            }
            mapView.overlays.add(startMarker)
        }
        mapView.invalidate()
    }

    private fun updatePreviewSummaryUI() {
        val route = previewRoutes.getOrNull(selectedRouteIdx) ?: return
        val etaStr = formatDuration(route.totalDurationSeconds)
        val distStr = formatDistance(route.totalDistanceMeters)
        val arrivalStr = formatArrivalClock(route.totalDurationSeconds)
        val elevInfo = GpxAndElevationManager.computeElevationAhead(route, 0)
        val climbSuffix = if (elevInfo.hasElevation && elevInfo.climbAheadM > 5) "  •  ↑${elevInfo.climbAheadM}m" else ""
        tvPreviewSummary.text = "$etaStr  •  $distStr$climbSuffix"
        tvStatTime.text = etaStr
        tvStatDist.text = distStr
        tvStatArrival.text = arrivalStr

        val modeHint = when (route.mode) {
            VehicleMode.MOTORCYCLE -> "Rute Motor (Bebas Tol)"
            VehicleMode.CAR -> if (avoidTolls) "Rute Mobil (Hindari Tol)" else "Rute Mobil (Via Jalan Utama/Tol)"
            VehicleMode.BIKE -> "Mode Bersepeda / Gowes (Jalur Tenang + ClimbPro)"
            VehicleMode.WALK -> "Rute Jalan Kaki (Trotoar & Jalur Pejalan)"
            VehicleMode.HIKE -> "Mode Hiking & Trail (Elevasi + Waypoint + Heading Back)"
            VehicleMode.BUS -> "Koridor Bus / Jalan Arteri Utama"
        }
        val wpNote = if (route.waypoints.isNotEmpty()) " • ${route.waypoints.size} waypoint" else ""
        tvPreviewNote.text = "$modeHint • ${route.engineUsed}$wpNote"

        altRoutesContainer.removeAllViews()
        if (previewRoutes.size > 1) {
            previewRoutes.forEachIndexed { idx, r ->
                val chip = TextView(this).apply {
                    text = "Rute ${idx + 1} • ${formatDuration(r.totalDurationSeconds)}"
                    textSize = 12.5f
                    gravity = android.view.Gravity.CENTER
                    minHeight = dp(44)
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    val isSel = idx == selectedRouteIdx
                    setBackgroundResource(if (isSel) R.drawable.bg_chip_active_ripple else R.drawable.bg_chip_idle_ripple)
                    setTextColor(if (isSel) Color.parseColor("#FFFBF2") else Color.parseColor("#1B2420"))
                    val lp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    if (idx > 0) lp.marginStart = dp(8)
                    layoutParams = lp
                    setOnClickListener {
                        selectedRouteIdx = idx
                        renderPreviewRoutesOnMap()
                        updatePreviewSummaryUI()
                    }
                }
                altRoutesContainer.addView(chip)
            }
        }
    }

    private fun closePreview() {
        viaPoints.clear()
        viaLabels.clear()
        updateAddStopButtonUI()
        tvPreviewWeather.visibility = View.GONE
        previewDest = null
        previewRoutes = emptyList()
        clearRouteOverlays()
        destMarker?.let { mapView.overlays.remove(it) }
        destMarker = null
        mapView.invalidate()
        hideSheet(routePreviewSheet)
        showSheet(idleBottomBar)
    }

    private fun startActiveNavigation() {
        val route = previewRoutes.getOrNull(selectedRouteIdx) ?: return
        val dest = previewDest ?: return

        activeRoute = route
        activeDestination = dest
        activeDestLabel = previewLabel
        currentStepIndex = 0
        isNavigating = true
        lastSpokenKey = ""
        lastGtr1Key = ""
        maxRouteProgressMeters = 0.0
        reverseMotionStreak = 0
        lastClosestRouteIdx = 0
        isHeadingBackMode = route.isHeadingBack
        lastTurnStepIdx = -1
        currentStepInitialDist = 200.0
        hasShownArrivalReport = false
        if (!TripRecorder.isRecording) {
            TripRecorder.start()
            autoRecordedThisNav = true
            btnRecordTrip.text = "Stop"
            btnRecordTrip.setTextColor(Color.parseColor("#C62828"))
            btnRecordTrip.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_stop, 0, 0, 0)
            btnRecordTrip.compoundDrawableTintList = ColorStateList.valueOf(Color.parseColor("#C62828"))
        }
        btnHeadingBack.text = if (isHeadingBackMode) "Balik ✓" else "Balik"

        searchCard.visibility = View.GONE
        quickPlacesBar.visibility = View.GONE
        lvSuggestions.visibility = View.GONE
        hideSheet(routePreviewSheet)
        hideSheet(idleBottomBar)
        showBanner(navTopBanner)
        showSheet(activeNavBottomBar)

        renderPreviewRoutesOnMap()
        mapView.controller.setZoom(17.5)
        mapView.controller.animateTo(currentLocation)

        startNavServiceSafely("Navigasi (${route.mode.shortLabel}) ke $activeDestLabel")
        speak("Memulai navigasi ${route.mode.label} menuju $activeDestLabel")
        pushPayload(active = true, forceMapRender = true)
    }

    private fun triggerHeadingBack(auto: Boolean) {
        val route = activeRoute ?: return
        if (isHeadingBackMode) {
            if (!auto) {
                Toast.makeText(this, "Sudah dalam mode Heading Back menuju Start", Toast.LENGTH_SHORT).show()
            }
            return
        }
        val (closestIdx, _) = OsmRouter.findClosestPoint(currentLocation, route.geometry)
        if (closestIdx < 2) {
            if (!auto) {
                runOnUiThread {
                    Toast.makeText(this, "Anda masih berada di dekat titik Start", Toast.LENGTH_SHORT).show()
                }
            }
            return
        }
        val reversed = GpxAndElevationManager.buildHeadingBackRoute(route, closestIdx)
        activeRoute = reversed
        activeDestination = reversed.geometry.last()
        activeDestLabel = "Start"
        previewRoutes = listOf(reversed)
        selectedRouteIdx = 0
        currentStepIndex = 0
        isHeadingBackMode = true
        maxRouteProgressMeters = 0.0
        reverseMotionStreak = 0
        lastClosestRouteIdx = 0
        lastTurnStepIdx = -1
        lastWakeAlertMs = System.currentTimeMillis()

        runOnUiThread {
            btnHeadingBack.text = "Balik ✓"
            renderPreviewRoutesOnMap()
            Toast.makeText(
                this,
                if (auto) "Terdeteksi balik arah — memandu kembali ke Start" else "Mode Heading Back aktif — memandu ke Start",
                Toast.LENGTH_LONG
            ).show()
        }
        speak("Balik arah, memandu kembali ke titik awal")
        sendGtr1Notification("[U] HEADING BACK", "Memandu kembali ke titik Start")
        pushPayload(active = true, forceMapRender = true)
    }

    private fun stopActiveNavigation() {
        if (autoRecordedThisNav && TripRecorder.isRecording && !hasShownArrivalReport) {
            hasShownArrivalReport = true
            finalizeTripAndOpenReportIfEligible(minDistMeters = 150.0, minPoints = 5)
        }
        isNavigating = false
        activeRoute = null
        activeDestination = null
        activeDestLabel = ""
        isHeadingBackMode = false
        maxRouteProgressMeters = 0.0
        reverseMotionStreak = 0
        viaPoints.clear()
        viaLabels.clear()
        updateAddStopButtonUI()
        tvPreviewWeather.visibility = View.GONE
        previewDest = null
        previewRoutes = emptyList()
        clearRouteOverlays()
        destMarker?.let { mapView.overlays.remove(it) }
        destMarker = null
        mapView.mapOrientation = 0f
        mapView.invalidate()

        navTopBanner.visibility = View.GONE
        tvPhoneSpeedLimit.visibility = View.GONE
        hideSheet(activeNavBottomBar)
        routePreviewSheet.visibility = View.GONE
        searchCard.visibility = View.VISIBLE
        quickPlacesBar.visibility = View.VISIBLE
        showSheet(idleBottomBar)

        pushPayload(active = false, forceMapRender = true)
        NavForegroundService.stop(this)
        NavLocalServer.start()
        refreshStatusLabels()
    }

    private fun clearRouteOverlays() {
        startMarker?.let { mapView.overlays.remove(it) }
        startMarker = null
        for (line in routeLines) {
            mapView.overlays.remove(line)
        }
        routeLines.clear()
        for (m in waypointMarkers) {
            mapView.overlays.remove(m)
        }
        waypointMarkers.clear()
    }

    override fun onLocationChanged(location: Location) {
        TripRecorder.onLocation(location)
        val firstFix = !hasLocationFix
        hasLocationFix = true
        currentLocation = GeoPoint(location.latitude, location.longitude)
        val speedMs = if (location.hasSpeed()) location.speed else 0f
        currentSpeedMs = speedMs
        currentSpeedKmh = (speedMs * 3.6).toInt()
        if (location.hasBearing() && speedMs >= 1.2f) {
            currentHeading = location.bearing.toDouble()
            hasValidBearing = true
        }

        userMarker?.position = currentLocation
        if (firstFix || isNavigating) {
            mapView.controller.animateTo(currentLocation)
        }
        if (firstFix && !isNavigating && previewDest == null) {
            mapView.controller.setZoom(16.5)
        }
        mapView.invalidate()

        pushPayload(active = isNavigating, forceMapRender = firstFix)
        refreshStatusLabels()
    }

    private fun computeSpeedLimitKmh(route: RouteResult, currentStep: NavStep): Int {
        val setting = SavedPlacesManager.getSpeedLimitSetting(this)
        if (setting == 0) return 0
        if (setting > 0) return setting
        if (route.mode == VehicleMode.WALK || route.mode == VehicleMode.HIKE || route.mode == VehicleMode.BIKE) return 0

        if (currentStep.durationSeconds >= 3.0 && currentStep.distanceMeters >= 30.0) {
            val estKmh = (currentStep.distanceMeters / currentStep.durationSeconds) * 3.6
            val rounded = ((estKmh / 10.0).roundToInt() * 10).coerceIn(40, 100)
            return if (route.mode == VehicleMode.MOTORCYCLE) rounded.coerceAtMost(80) else rounded
        }
        return when (route.mode) {
            VehicleMode.MOTORCYCLE, VehicleMode.BUS -> 60
            VehicleMode.CAR -> 80
            VehicleMode.WALK, VehicleMode.HIKE, VehicleMode.BIKE -> 0
        }
    }

    private fun formatPaceMinPerKm(speedMs: Float): String {
        if (speedMs < 0.35f) return "--:--"
        val secPerKm = (1000.0 / speedMs).roundToInt().coerceIn(120, 3599)
        val m = secPerKm / 60
        val s = secPerKm % 60
        return String.format(Locale.US, "%d:%02d", m, s)
    }

    private fun pushPayload(active: Boolean, forceMapRender: Boolean = false, skipMapRender: Boolean = false) {
        val route = activeRoute
        val autoScreenOff = SavedPlacesManager.isAutoScreenOffEnabled(this)
        if (!active || route == null || route.steps.isEmpty()) {
            val idleLimit = SavedPlacesManager.getSpeedLimitSetting(this).coerceAtLeast(0)
            val idleOverspeed = idleLimit > 0 && currentSpeedKmh > idleLimit + 2
            val json = JSONObject().apply {
                put("active", false)
                put("maneuver", "straight")
                put("distanceToTurn", 0)
                put("turnProgress", 0)
                put("totalDistance", 0)
                put("etaSeconds", 0)
                put("speedKmh", currentSpeedKmh)
                put("paceText", formatPaceMinPerKm(currentSpeedMs))
                put("speedLimit", idleLimit)
                put("overspeed", idleOverspeed)
                put("streetName", "")
                put("nextStreet", "")
                put("vehicle", selectedMode.shortLabel)
                put("arrivalTime", "")
                put("zoom", watchZoom)
                put("heading", if (hasCompassHeading && currentSpeedMs < 1.5f) compassHeadingDeg else currentHeading)
                put("northUp", northUpLocked)
                put("trailMode", selectedMode == VehicleMode.HIKE || selectedMode == VehicleMode.BIKE)
                put("headingBack", false)
                put("offRoute", false)
                put("offRouteDist", 0)
                put("autoScreenOff", autoScreenOff)
                put("wakeAlert", false)
                put("nextWpName", "")
                put("nextWpDist", 0)
                put("nextWpClimb", 0)
                put("climbAhead", 0)
                put("descentAhead", 0)
                put("hasElevation", false)
                put("elevBins", JSONArray())
                put("mapSeq", NavLocalServer.getMapSeq())
                put("routePoints", JSONArray())
            }
            NavLocalServer.updatePayload(json.toString())
            HuaweiWearBridge.sendNavTelemetry(this, json)
            val idleHdg = if (hasCompassHeading && currentSpeedMs < 1.5f) compassHeadingDeg else currentHeading
            if (!skipMapRender && (forceMapRender || NavLocalServer.getMapSeq() == 0)) {
                maybeRenderMapImage(currentLocation, idleHdg, null, null, false, force = true)
            }
            return
        }

        val (closestIdx, distToRoute) = OsmRouter.findClosestPoint(currentLocation, route.geometry)
        val dest = activeDestination
        val now = System.currentTimeMillis()
        val isGpxTrail = route.engineUsed == "GPX Trail"
        if (!isGpxTrail && distToRoute > 65.0 && dest != null && (now - lastRerouteMs) > 10000L) {
            lastRerouteMs = now
            rerouteActive(dest)
            return
        }

        val traveled = route.cumulativeMeters.getOrElse(closestIdx) { 0.0 }
        if (traveled > maxRouteProgressMeters) {
            maxRouteProgressMeters = traveled
        }

        // Auto "Heading Back" detection for Hiking / Walk trails when user turns around and walks back > 45m
        if (!isHeadingBackMode && (route.mode == VehicleMode.HIKE || route.mode == VehicleMode.WALK) &&
            maxRouteProgressMeters >= 85.0 && route.geometry.size >= 4
        ) {
            val nextV = (closestIdx + 1).coerceAtMost(route.geometry.lastIndex)
            val forwardBearing = if (nextV > closestIdx) {
                OsmRouter.bearingDegrees(route.geometry[closestIdx], route.geometry[nextV])
            } else currentHeading
            val rawAng = abs(currentHeading - forwardBearing) % 360.0
            val angDiff = if (rawAng > 180.0) 360.0 - rawAng else rawAng
            val backedUpDist = maxRouteProgressMeters - traveled

            if (backedUpDist >= 45.0 && (!hasValidBearing || angDiff >= 120.0) && closestIdx < lastClosestRouteIdx) {
                reverseMotionStreak++
                if (reverseMotionStreak >= 2) {
                    triggerHeadingBack(auto = true)
                    return
                }
            } else if (closestIdx > lastClosestRouteIdx) {
                reverseMotionStreak = 0
            }
        }
        lastClosestRouteIdx = closestIdx

        // Advance step robustly using both polyline progress & physical proximity
        for (idx in (route.steps.size - 1) downTo (currentStepIndex + 1)) {
            val step = route.steps[idx]
            if (closestIdx >= step.shapeIndex || currentLocation.distanceToAsDouble(step.location) < 30.0) {
                currentStepIndex = idx
                break
            }
        }

        val currentStep = route.steps[currentStepIndex]
        val nextStep = route.steps.getOrNull(currentStepIndex + 1) ?: currentStep

        // Accurate single-ruler polyline distance to next turn
        val nextStepCum = route.cumulativeMeters.getOrElse(nextStep.shapeIndex) { traveled }
        val polyDistToTurn = (nextStepCum - traveled).coerceAtLeast(0.0)
        val directDist = currentLocation.distanceToAsDouble(nextStep.location)
        val distToTurn = if (polyDistToTurn > 1.0) polyDistToTurn else directDist

        // Track yellow turn progress bar (0..100%)
        if (currentStepIndex != lastTurnStepIdx) {
            lastTurnStepIdx = currentStepIndex
            currentStepInitialDist = distToTurn.coerceAtLeast(60.0)
        }
        val turnProgress = (100.0 * (1.0 - (distToTurn / currentStepInitialDist.coerceAtLeast(1.0))))
            .roundToInt().coerceIn(5, 100)

        val totalGeomDist = route.cumulativeMeters.lastOrNull() ?: route.totalDistanceMeters
        val remainingDist = (totalGeomDist - traveled).coerceAtLeast(directDist)
        val progressRatio = if (totalGeomDist > 1.0) (remainingDist / totalGeomDist).coerceIn(0.0, 1.0) else 0.0
        val remainingTime = route.totalDurationSeconds * progressRatio

        var effectiveHeading = when {
            hasCompassHeading && (currentSpeedMs < 1.5f || route.mode == VehicleMode.HIKE || route.mode == VehicleMode.WALK) -> compassHeadingDeg
            hasValidBearing -> currentHeading
            hasCompassHeading -> compassHeadingDeg
            else -> currentHeading
        }
        if (!hasValidBearing && !hasCompassHeading && route.geometry.size >= 2) {
            val nextVertexIdx = (closestIdx + 1).coerceAtMost(route.geometry.lastIndex)
            if (nextVertexIdx > closestIdx) {
                effectiveHeading = OsmRouter.bearingDegrees(
                    route.geometry[closestIdx],
                    route.geometry[nextVertexIdx]
                )
            }
        }

        val speedLimitKmh = computeSpeedLimitKmh(route, currentStep)
        val overspeed = speedLimitKmh > 0 && currentSpeedKmh > speedLimitKmh + 2

        if (overspeed) {
            if (now - lastOverspeedSpeakMs > 20000L) {
                lastOverspeedSpeakMs = now
                speak("Perhatian, kecepatan melebihi batas $speedLimitKmh kilometer per jam")
            }
            if (now - lastGtr1OverspeedMs > 30000L) {
                lastGtr1OverspeedMs = now
                sendGtr1Notification(
                    "[!] Batas $speedLimitKmh km/j",
                    "Kecepatan $currentSpeedKmh km/j - kurangi kecepatan!"
                )
            }
        }

        val elevInfo = GpxAndElevationManager.computeElevationAhead(route, closestIdx)
        val nextWp = GpxAndElevationManager.computeNextWaypoint(route, closestIdx)
        val isTrailMode = route.mode == VehicleMode.HIKE || route.mode == VehicleMode.WALK ||
            route.mode == VehicleMode.BIKE || isHeadingBackMode

        // Off-Route Alert for offline GPX trails (when > 55m away from polyline)
        val isOffRoute = isGpxTrail && distToRoute > 55.0
        val offRouteDistM = if (isOffRoute) distToRoute.roundToInt() else 0
        if (isOffRoute && (now - lastOffRouteSpeakMs) > 25000L) {
            lastOffRouteSpeakMs = now
            speak("Perhatian, Anda keluar jalur sejauh $offRouteDistM meter")
            sendGtr1Notification("[!] KELUAR JALUR", "Anda menyimpang $offRouteDistM m dari jalur GPX")
        }

        // Smart Wake-on-Turn alert for Auto Screen-Off battery saver mode:
        val isTurnManeuver = nextStep.maneuver != "straight" && nextStep.maneuver != "idle"
        val wakeForTurn = (distToTurn <= 120.0 && isTurnManeuver) || distToTurn <= 40.0
        val wakeForWaypoint = nextWp != null && nextWp.distanceM <= 80
        val wakeForHeadingBack = isHeadingBackMode && (now - lastWakeAlertMs < 12000L)
        val wakeAlert = wakeForTurn || wakeForWaypoint || overspeed || wakeForHeadingBack || isOffRoute

        val maneuver = when {
            isOffRoute -> "uturn"
            isHeadingBackMode && (now - lastWakeAlertMs < 12000L) -> "uturn"
            else -> nextStep.maneuver
        }
        val displayStreet = when {
            isOffRoute -> "Keluar Jalur (${offRouteDistM}m)"
            isHeadingBackMode && (now - lastWakeAlertMs < 12000L) -> "Heading back"
            else -> nextStep.streetName.ifBlank { nextStep.instruction }
        }
        val arrivalStr = formatArrivalClock(remainingTime)
        val miniMapPoints = OsmRouter.projectNearbyRoutePoints(
            userPos = currentLocation,
            headingDeg = effectiveHeading,
            route = route.geometry
        )

        val json = JSONObject().apply {
            put("active", true)
            put("maneuver", maneuver)
            put("distanceToTurn", distToTurn.toInt())
            put("turnProgress", turnProgress)
            put("totalDistance", remainingDist.toInt())
            put("etaSeconds", remainingTime.toInt())
            put("speedKmh", currentSpeedKmh)
            put("paceText", formatPaceMinPerKm(currentSpeedMs))
            put("speedLimit", speedLimitKmh)
            put("overspeed", overspeed)
            put("streetName", currentStep.streetName)
            put("nextStreet", displayStreet)
            put("vehicle", route.mode.shortLabel)
            put("arrivalTime", arrivalStr)
            put("zoom", watchZoom)
            put("heading", effectiveHeading)
            put("northUp", northUpLocked)
            put("trailMode", isTrailMode)
            put("headingBack", isHeadingBackMode)
            put("offRoute", isOffRoute)
            put("offRouteDist", offRouteDistM)
            put("autoScreenOff", autoScreenOff)
            put("wakeAlert", wakeAlert)
            put("nextWpName", nextWp?.name ?: "")
            put("nextWpDist", nextWp?.distanceM ?: 0)
            put("nextWpClimb", nextWp?.climbM ?: 0)
            put("climbAhead", elevInfo.climbAheadM)
            put("descentAhead", elevInfo.descentAheadM)
            put("currentEle", elevInfo.currentEleM)
            put("hasElevation", elevInfo.hasElevation)
            put("elevBins", GpxAndElevationManager.binsToJsonArray(elevInfo.bins))
            put("mapSeq", NavLocalServer.getMapSeq())
            put("routePoints", miniMapPoints)
        }
        NavLocalServer.updatePayload(json.toString())
        HuaweiWearBridge.sendNavTelemetry(this, json)

        if (!skipMapRender) {
            maybeRenderMapImage(currentLocation, effectiveHeading, route.geometry, route.waypoints, isTrailMode, forceMapRender)
        }
        handleTurnAlerts(nextStep, distToTurn, remainingDist, arrivalStr, elevInfo, nextWp)

        runOnUiThread {
            tvNavArrow.text = maneuverGlyph(maneuver)
            tvNavDistance.text = when {
                isOffRoute -> "Keluar Jalur"
                isHeadingBackMode && (now - lastWakeAlertMs < 12000L) -> "Heading back"
                else -> formatDistance(distToTurn)
            }
            tvNavInstruction.text = when {
                isOffRoute -> "Kembali ${offRouteDistM} m ke jalur GPX"
                nextWp != null && isTrailMode -> "${nextStep.instruction} • ${nextWp.name} (${formatDistance(nextWp.distanceM.toDouble())}, ↑${nextWp.climbM}m)"
                else -> nextStep.instruction
            }

            if (speedLimitKmh > 0) {
                tvPhoneSpeedLimit.visibility = View.VISIBLE
                tvPhoneSpeedLimit.text = speedLimitKmh.toString()
                tvPhoneSpeedLimit.setTextColor(
                    if (overspeed) Color.parseColor("#C62828") else Color.parseColor("#1B2420")
                )
            } else {
                tvPhoneSpeedLimit.visibility = View.GONE
            }

            val climbTag = if (elevInfo.hasElevation) {
                if (isHeadingBackMode && elevInfo.descentAheadM > elevInfo.climbAheadM) " • ↓${elevInfo.descentAheadM}m"
                else " • ↑${elevInfo.climbAheadM}m"
            } else ""
            turnProgressBar.setProgress(turnProgress.toInt().coerceIn(0, 100), true)
            tvSpeedValue.text = currentSpeedKmh.toString()
            tvSpeedValue.setTextColor(
                if (overspeed) Color.parseColor("#C62828") else Color.parseColor("#1B2420")
            )
            tvActiveEta.text = "${formatDuration(remainingTime)} (${formatDistance(remainingDist)})$climbTag"
            val watchLabel = when {
                NavLocalServer.isWatchConnected() && HuaweiWearBridge.isConnected() -> "Zepp+Huawei ✓"
                HuaweiWearBridge.isConnected() -> "${HuaweiWearBridge.getDeviceName().take(12)} ✓"
                NavLocalServer.isWatchConnected() -> "Amazfit ✓"
                else -> "Jam menunggu"
            }
            val speedWarn = if (overspeed) "Terlalu cepat • " else ""
            val batTag = if (autoScreenOff) " • Hemat baterai" else ""
            tvActiveMeta.text = "${speedWarn}Tiba $arrivalStr • ${route.mode.shortLabel}$batTag • $watchLabel"
            tvActiveMeta.setTextColor(
                if (overspeed) Color.parseColor("#C62828") else Color.parseColor("#5C6B62")
            )
        }
    }

    private fun rerouteActive(dest: GeoPoint) {
        val mode = activeRoute?.mode ?: selectedMode
        val noTolls = avoidTolls || mode == VehicleMode.MOTORCYCLE
        speak("Menghitung ulang rute")
        thread {
            val routes = OsmRouter.fetchRoutes(currentLocation, dest, mode, noTolls)
            val bestRaw = routes.firstOrNull() ?: return@thread
            val best = GpxAndElevationManager.enrichRouteWithElevation(bestRaw)
            activeRoute = best
            currentStepIndex = 0
            previewRoutes = listOf(best) + routes.drop(1)
            selectedRouteIdx = 0
            runOnUiThread { renderPreviewRoutesOnMap() }
            pushPayload(active = true, forceMapRender = true)
        }
    }

    private fun handleTurnAlerts(
        nextStep: NavStep,
        distToTurn: Double,
        remainingDist: Double,
        arrivalStr: String,
        elevInfo: ElevationAheadInfo,
        nextWp: NextWaypointInfo?
    ) {
        val baseKey = "${nextStep.shapeIndex}_${nextStep.maneuver}"

        // 1. Indonesian Voice Guidance (TTS)
        if (voiceEnabled && ttsReady) {
            when {
                nextStep.maneuver == "arrive" && distToTurn <= 35.0 && lastSpokenKey != "${baseKey}_arr" -> {
                    lastSpokenKey = "${baseKey}_arr"
                    speak("Anda telah tiba di tujuan")
                }
                distToTurn <= 45.0 && lastSpokenKey != "${baseKey}_45" -> {
                    lastSpokenKey = "${baseKey}_45"
                    speak(nextStep.instruction)
                }
                distToTurn in 120.0..180.0 && lastSpokenKey != "${baseKey}_150" && lastSpokenKey != "${baseKey}_45" -> {
                    lastSpokenKey = "${baseKey}_150"
                    speak("Dalam 150 meter, ${nextStep.instruction}")
                }
            }
        }

        // 2. Universal Watch Turn & Trail Notifications (100% Pure ASCII — zero '?' on GTR 1, Redmi Watch 3 Active, Mi Band)
        if (SavedPlacesManager.isGtr1NotifEnabled(this)) {
            val (dirIcon, dirWord) = when (nextStep.maneuver) {
                "turn-left" -> "<<<" to "BELOK KIRI"
                "turn-right" -> ">>>" to "BELOK KANAN"
                "sharp-left" -> "v<<" to "KIRI TAJAM"
                "sharp-right" -> ">>v" to "KANAN TAJAM"
                "slight-left" -> "<\\\\" to "SERONG KIRI"
                "slight-right" -> "//>" to "SERONG KANAN"
                "uturn" -> "[U]" to "PUTAR BALIK"
                "roundabout" -> "(O)" to "BUNDARAN"
                "arrive" -> "[FIN]" to "TIBA"
                else -> "^^^" to "LURUS"
            }
            val metaLine = buildString {
                append(formatDistance(remainingDist))
                if (arrivalStr.isNotBlank()) append(" | Tiba ").append(arrivalStr)
                if (elevInfo.hasElevation) {
                    if (isHeadingBackMode && elevInfo.descentAheadM > elevInfo.climbAheadM) {
                        append("\nTurun -").append(elevInfo.descentAheadM).append(" m")
                    } else if (elevInfo.climbAheadM > 0) {
                        append("\nNanjak +").append(elevInfo.climbAheadM).append(" m")
                    }
                }
                if (nextWp != null) {
                    append(" | ").append(nextWp.name.take(14))
                        .append(" (").append(formatDistance(nextWp.distanceM.toDouble())).append(")")
                }
            }
            val bodyWithMeta = "${nextStep.instruction}\n$metaLine"

            when {
                nextStep.maneuver == "arrive" && distToTurn <= 35.0 && lastGtr1Key != "${baseKey}_arr" -> {
                    lastGtr1Key = "${baseKey}_arr"
                    sendGtr1Notification("[FIN] TIBA DI TUJUAN", "${activeDestLabel.ifBlank { "Anda telah tiba" }}\nNavigasi selesai")
                }
                distToTurn <= 50.0 && lastGtr1Key != "${baseKey}_50" -> {
                    lastGtr1Key = "${baseKey}_50"
                    sendGtr1Notification("$dirIcon ${formatDistance(distToTurn)} | $dirWord", bodyWithMeta)
                }
                distToTurn > 50.0 && distToTurn <= 200.0 && lastGtr1Key != "${baseKey}_180" && lastGtr1Key != "${baseKey}_50" -> {
                    lastGtr1Key = "${baseKey}_180"
                    sendGtr1Notification("$dirIcon ${formatDistance(distToTurn)} | SIAP $dirWord", bodyWithMeta)
                }
                distToTurn > 200.0 && !lastGtr1Key.startsWith(baseKey) -> {
                    lastGtr1Key = "${baseKey}_init"
                    sendGtr1Notification("$dirIcon ${formatDistance(distToTurn)} | $dirWord", bodyWithMeta)
                }
            }

            // Dedicated Waypoint Approaching alert (Pos 1, Summit, SPBU, Rest Area)
            if (nextWp != null && nextWp.distanceM <= 80) {
                val wpKey = "wp_${nextWp.name}"
                if (lastGtr1Key != wpKey) {
                    lastGtr1Key = wpKey
                    val climbTxt = if (nextWp.climbM > 0) " | +${nextWp.climbM} m" else ""
                    sendGtr1Notification(
                        "[WP] ${nextWp.name} (${nextWp.distanceM} m)",
                        "Mendekati ${nextWp.name}$climbTxt\n${formatDistance(remainingDist)} | Tiba $arrivalStr"
                    )
                }
            }
        }

        // 3. Auto-Finish 3D Trip Report upon arriving at destination (independent of GTR 1 toggle)
        if (nextStep.maneuver == "arrive" && distToTurn <= 35.0 && !hasShownArrivalReport && TripRecorder.isRecording) {
            val summary = TripRecorder.getSummary()
            if (summary.pointCount >= 3 && summary.distanceMeters >= 100.0) {
                hasShownArrivalReport = true
                finalizeTripAndOpenReportIfEligible(minDistMeters = 100.0, minPoints = 3)
            }
        }
    }

    private fun sanitizeAsciiForWatch(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch == '\n' || (ch.code in 32..126)) {
                sb.append(ch)
            }
        }
        return sb.toString().replace(Regex(" {2,}"), " ").trim()
    }

    private fun createGtr1NotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                GTR1_CHANNEL_ID,
                "Notifikasi Navigasi Universal (Redmi / Mi Band / GTR 1)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi belokan, ETA, elevasi & waypoint untuk Redmi Watch, Mi Band, Amazfit GTR 1, dll"
                enableVibration(true)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun sendGtr1Notification(title: String, body: String) {
        if (!SavedPlacesManager.isGtr1NotifEnabled(this)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            val cleanTitle = sanitizeAsciiForWatch(title)
            val cleanBody = sanitizeAsciiForWatch(body)
            val mgr = getSystemService(NotificationManager::class.java)
            val notif = NotificationCompat.Builder(this, GTR1_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_directions)
                .setContentTitle(cleanTitle)
                .setContentText(cleanBody.substringBefore("\n"))
                .setStyle(NotificationCompat.BigTextStyle().bigText(cleanBody))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
                .setOnlyAlertOnce(false)
                .setAutoCancel(true)
                .build()
            mgr.notify(GTR1_NOTIF_ID, notif)
        } catch (_: Exception) {
        }
    }

    private fun speak(text: String) {
        if (!voiceEnabled || !ttsReady) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nav_${System.currentTimeMillis()}")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val candidates = listOf(Locale("id", "ID"), Locale("in", "ID"), Locale.getDefault())
            for (loc in candidates) {
                val res = tts?.setLanguage(loc)
                if (res != null && res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                    ttsReady = true
                    return
                }
            }
            ttsReady = false
        }
    }

    private fun maybeRenderMapImage(
        userPos: GeoPoint,
        headingDeg: Double,
        routeGeom: List<GeoPoint>?,
        waypoints: List<RouteWaypoint>?,
        trailMode: Boolean,
        force: Boolean
    ) {
        if (isRenderingMap) return
        val now = System.currentTimeMillis()
        val prevPos = lastMapPos
        val moved = prevPos == null || userPos.distanceToAsDouble(prevPos) >= 15.0
        val rawDiff = abs(headingDeg - lastMapHeading) % 360.0
        val headingDiff = if (rawDiff > 180.0) 360.0 - rawDiff else rawDiff
        val rotated = lastMapHeading < -100.0 || headingDiff >= 18.0
        val zoomChanged = watchZoom != lastMapZoom
        val themeChanged = darkMapMode != lastMapDark
        val northUpChanged = northUpLocked != lastMapNorthUp
        val elapsed = now - lastMapRenderMs

        if (!force && !zoomChanged && !themeChanged && !northUpChanged && ((!moved && !rotated) || elapsed < 3000L)) {
            return
        }

        isRenderingMap = true
        lastMapRenderMs = now
        lastMapPos = GeoPoint(userPos.latitude, userPos.longitude)
        lastMapHeading = headingDeg
        lastMapZoom = watchZoom
        lastMapDark = darkMapMode
        lastMapNorthUp = northUpLocked

        val z = watchZoom
        val dark = darkMapMode
        val lockedNorth = northUpLocked
        thread(isDaemon = true, name = "NavMapRender") {
            try {
                val png = NavMapRenderer.renderMapPng(
                    userPos = userPos,
                    headingDeg = headingDeg,
                    route = routeGeom,
                    zoom = z,
                    darkMode = dark,
                    waypoints = waypoints,
                    trailMode = trailMode,
                    northUpLocked = lockedNorth
                )
                if (png != null && png.isNotEmpty()) {
                    NavLocalServer.updateMapPng(png)
                    HuaweiWearBridge.sendMapPng(this, png)
                    uiHandler.post {
                        pushPayload(active = isNavigating, forceMapRender = false, skipMapRender = true)
                    }
                }
            } finally {
                isRenderingMap = false
            }
        }
    }

    private fun refreshStatusLabels() {
        val watchBadge = when {
            NavLocalServer.isWatchConnected() && HuaweiWearBridge.isConnected() -> "Amazfit + Huawei ✓"
            HuaweiWearBridge.isConnected() -> "${HuaweiWearBridge.getDeviceName()} ✓"
            NavLocalServer.isWatchConnected() -> "Amazfit Terhubung ✓"
            else -> "Menunggu Jam"
        }
        val gpsBadge = if (hasLocationFix) "GPS Aktif" else "Mencari GPS..."
        val tileErr = NavMapRenderer.getLastFetchError()
        val tileHint = if (NavMapRenderer.getLoadedTileCount() == 0 && tileErr.isNotEmpty()) {
            " • Peta: $tileErr"
        } else {
            " • Tekan lama peta / cari"
        }
        tvIdleStatus.text = "$watchBadge • $gpsBadge$tileHint"
    }

    private fun showRecentSearches() {
        val prefs = getSharedPreferences("nav_recent", Context.MODE_PRIVATE)
        val raw = prefs.getString("items", "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        suggestions.clear()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val pt = GeoPoint(o.getDouble("lat"), o.getDouble("lon"))
            suggestions.add(
                PlaceSuggestion(
                    name = o.getString("name"),
                    subtitle = "Riwayat • " + o.optString("sub", ""),
                    location = pt,
                    distanceMeters = if (hasLocationFix) currentLocation.distanceToAsDouble(pt) else null
                )
            )
        }
        suggestionAdapter.notifyDataSetChanged()
        if (suggestions.isNotEmpty()) showSuggestions() else lvSuggestions.visibility = View.GONE
    }

    private fun saveRecentPlace(item: PlaceSuggestion) {
        val prefs = getSharedPreferences("nav_recent", Context.MODE_PRIVATE)
        val raw = prefs.getString("items", "[]") ?: "[]"
        val old = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        val updated = JSONArray()
        updated.put(JSONObject().apply {
            put("name", item.name)
            put("sub", item.subtitle.removePrefix("Riwayat • "))
            put("lat", item.location.latitude)
            put("lon", item.location.longitude)
        })
        for (i in 0 until old.length()) {
            val o = old.getJSONObject(i)
            if (o.optString("name") != item.name && updated.length() < 6) {
                updated.put(o)
            }
        }
        prefs.edit().putString("items", updated.toString()).apply()
    }

    private fun requestPermissionsAndStart() {
        val needed = mutableListOf<String>()
        val fine = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
            needed.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1001)
        }
        if (fine || coarse) {
            startLocationUpdates()
            startNavServiceSafely("Siap terhubung ke Amazfit Balance 2")
        }
    }

    private fun startNavServiceSafely(text: String) {
        try {
            NavForegroundService.start(this, text)
        } catch (_: Exception) {
            NavLocalServer.start()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        try { locationManager.removeUpdates(this) } catch (_: Exception) {}

        val providers = mutableListOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            providers.add(0, LocationManager.FUSED_PROVIDER)
        }

        var bestLast: Location? = null
        for (provider in providers) {
            try {
                if (locationManager.isProviderEnabled(provider)) {
                    locationManager.requestLocationUpdates(provider, 1000L, 2f, this)
                }
                val last = locationManager.getLastKnownLocation(provider)
                if (last != null && (bestLast == null || last.time > bestLast.time)) {
                    bestLast = last
                }
            } catch (_: Exception) {}
        }
        bestLast?.let { onLocationChanged(it) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001) {
            val granted = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                startLocationUpdates()
                startNavServiceSafely("Siap terhubung ke Amazfit Balance 2")
            }
        }
    }

    private fun showGuideDialog() {
        AlertDialog.Builder(this)
            .setTitle("Panduan Amazfit & Huawei Nav v3.1")
            .setMessage(
                """
                1. Cari tujuan di kolom atas (saran otomatis), tekan lama titik di peta, atau pakai pintasan 1-tap Rumah / Kantor / Favorit (tekan ☆ saat pratinjau rute untuk menyimpan).
                2. Pilih kendaraan: Mobil, Motor (otomatis hindari tol), Jalan Kaki, atau Bus, lalu bandingkan rute alternatif. Panduan suara Bahasa Indonesia (/) aktif otomatis.
                3. Peta Offline Bersama: tekan "Offline" di pratinjau rute, atau buka Pengaturan untuk mengunduh area sekitar (3.5 km). Cache dipakai bersama oleh HP, Amazfit & Huawei Watch!
                4. Batas Kecepatan: atur di Pengaturan (Otomatis atau 40–100 km/j). Rambu batas muncul di HP & Jam, otomatis memberi peringatan suara & getar saat ngebut.
                5. Amazfit (28 Model Zepp OS 3.0+): buka app Amazfit Nav di jam — peta & zoom + / - langsung sinkron otomatis.
                6. Huawei Watch (Fit 5/4/3, GT 3–6, Watch 3–6): aktifkan di Pengaturan → Huawei Watch (Wear Engine) untuk peta full-screen, atau nyalakan Mode Notifikasi Belokan + izinkan di Huawei Health untuk langsung pakai.
                7. Mode Universal (Amazfit GTR 1 / GTR 2 / GTS 2e / jam lain): aktifkan Notifikasi Belokan di Pengaturan & izinkan "Amazfit Nav" di Zepp / Huawei Health.
                """.trimIndent()
            )
            .setPositiveButton("Mengerti", null)
            .show()
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
    }

    private fun formatDistance(meters: Double): String {
        return if (meters >= 1000.0) String.format(Locale.US, "%.1f km", meters / 1000.0)
        else "${meters.toInt()} m"
    }

    private fun formatDuration(seconds: Double): String {
        val mins = (seconds / 60.0).toInt().coerceAtLeast(1)
        return if (mins >= 60) "${mins / 60} j ${mins % 60} mnt" else "$mins mnt"
    }

    private fun formatArrivalClock(secondsFromNow: Double): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        return fmt.format(Date(System.currentTimeMillis() + (secondsFromNow * 1000).toLong()))
    }

    private fun maneuverGlyph(m: String): String = when (m) {
        "turn-left" -> "↰"
        "turn-right" -> "↱"
        "sharp-left" -> "↙"
        "sharp-right" -> "↘"
        "slight-left" -> "↖"
        "slight-right" -> "↗"
        "uturn" -> "↶"
        "roundabout" -> "⟲"
        "arrive" -> "⚑"
        else -> "↑"
    }

    inner class SuggestionAdapter : BaseAdapter() {
        override fun getCount(): Int = suggestions.size
        override fun getItem(position: Int): PlaceSuggestion = suggestions[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val v = convertView ?: LayoutInflater.from(this@MainActivity)
                .inflate(R.layout.item_suggestion, parent, false)
            val item = suggestions[position]
            v.findViewById<TextView>(R.id.tvPlaceName).text = item.name
            v.findViewById<TextView>(R.id.tvPlaceSub).text = item.subtitle
            val distTv = v.findViewById<TextView>(R.id.tvPlaceDist)
            distTv.text = item.distanceMeters?.let { formatDistance(it) } ?: ""
            return v
        }
    }

    private fun setNorthUpLockedState(locked: Boolean, showToast: Boolean) {
        northUpLocked = locked
        SavedPlacesManager.setNorthUpLocked(this, locked)
        updateCompassLockUI()
        mapView.mapOrientation = if (locked) 0f else if (isNavigating) -(if (hasCompassHeading && currentSpeedMs < 1.5f) compassHeadingDeg else currentHeading).toFloat() else 0f
        mapView.invalidate()
        if (showToast) {
            Toast.makeText(
                this,
                if (locked) "Kunci Utara (North-Up): Peta stabil, panah berputar" else "Kompas Aktif (Heading-Up): Peta ikut arah hadap",
                Toast.LENGTH_SHORT
            ).show()
        }
        pushPayload(active = isNavigating, forceMapRender = true)
    }

    private fun updateCompassLockUI() {
        if (!::btnCompassLock.isInitialized) return
        if (northUpLocked) {
            btnCompassLock.setImageResource(R.drawable.ic_lock)
            btnCompassLock.setColorFilter(Color.parseColor("#D94F14"))
        } else {
            btnCompassLock.setImageResource(R.drawable.ic_compass)
            btnCompassLock.setColorFilter(Color.parseColor("#1B2420"))
        }
    }

    private fun registerCompassSensors() {
        val mgr = sensorManager ?: return
        val rot = mgr.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rot != null) {
            mgr.registerListener(this, rot, SensorManager.SENSOR_DELAY_UI)
        } else {
            val acc = mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val mag = mgr.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            if (acc != null && mag != null) {
                mgr.registerListener(this, acc, SensorManager.SENSOR_DELAY_UI)
                mgr.registerListener(this, mag, SensorManager.SENSOR_DELAY_UI)
            }
        }
    }

    private fun unregisterCompassSensors() {
        try {
            sensorManager?.unregisterListener(this)
        } catch (_: Exception) {
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        var rawAzimuthDeg: Double? = null
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                SensorManager.getOrientation(rotMatrix, orientAngles)
                rawAzimuthDeg = (Math.toDegrees(orientAngles[0].toDouble()) + 360.0) % 360.0
            }
            Sensor.TYPE_ACCELEROMETER -> {
                gravityVals = event.values.clone()
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                geomagVals = event.values.clone()
                val g = gravityVals
                val m = geomagVals
                if (g != null && m != null && SensorManager.getRotationMatrix(rotMatrix, null, g, m)) {
                    SensorManager.getOrientation(rotMatrix, orientAngles)
                    rawAzimuthDeg = (Math.toDegrees(orientAngles[0].toDouble()) + 360.0) % 360.0
                }
            }
        }

        val az = rawAzimuthDeg ?: return
        if (!hasCompassHeading) {
            compassHeadingDeg = az
            hasCompassHeading = true
        } else {
            // Smooth circular low-pass filter so compass never jitters
            var delta = (az - compassHeadingDeg + 540.0) % 360.0 - 180.0
            compassHeadingDeg = (compassHeadingDeg + delta * 0.18 + 360.0) % 360.0
        }

        if (isNavigating && !northUpLocked && currentSpeedMs < 1.5f) {
            mapView.mapOrientation = -compassHeadingDeg.toFloat()
        } else if (northUpLocked && mapView.mapOrientation != 0f) {
            mapView.mapOrientation = 0f
        }

        val now = System.currentTimeMillis()
        if (isNavigating && currentSpeedMs < 1.5f && (now - lastCompassPushMs) >= 1200L) {
            lastCompassPushMs = now
            pushPayload(active = true, forceMapRender = false)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onResume() {
        super.onResume()
        mapView.onResume()
        registerCompassSensors()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
        if (!isNavigating) {
            unregisterCompassSensors()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterCompassSensors()
        uiHandler.removeCallbacks(statusTicker)
        tts?.stop()
        tts?.shutdown()
        if (::locationManager.isInitialized) {
            locationManager.removeUpdates(this)
        }
        if (!isNavigating) {
            NavForegroundService.stop(this)
            NavLocalServer.stop()
            HuaweiWearBridge.release()
        }
    }
}
