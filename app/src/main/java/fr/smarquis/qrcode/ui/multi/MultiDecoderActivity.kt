package fr.smarquis.qrcode.ui.multi

import android.Manifest.permission.CAMERA
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.Color.BLACK
import android.net.Uri
import android.os.Bundle
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.util.Log
import android.view.GestureDetector
import android.view.GestureDetector.SimpleOnGestureListener
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ScaleGestureDetector.SimpleOnScaleGestureListener
import android.view.SoundEffectConstants
import android.view.View
import android.widget.Toast
import android.widget.Toast.LENGTH_LONG
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraSelector.DEFAULT_BACK_CAMERA
import androidx.camera.core.CameraSelector.DEFAULT_FRONT_CAMERA
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat.checkSelfPermission
import androidx.core.content.ContextCompat.getMainExecutor
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle.State.CREATED
import androidx.lifecycle.Lifecycle.State.RESUMED
import androidx.lifecycle.Lifecycle.State.STARTED
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import fr.smarquis.qrcode.R
import fr.smarquis.qrcode.model.Barcode
import fr.smarquis.qrcode.model.Mode.AUTO
import fr.smarquis.qrcode.model.Mode.MANUAL
import fr.smarquis.qrcode.ui.DecoderActivity
import fr.smarquis.qrcode.ui.multi.MultiResult.Empty
import fr.smarquis.qrcode.ui.multi.MultiResult.Found
import fr.smarquis.qrcode.ui.theme.QrCodeTheme
import fr.smarquis.qrcode.utils.TAG
import fr.smarquis.qrcode.utils.copyToClipboard
import fr.smarquis.qrcode.utils.safeStartIntent
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@AndroidEntryPoint
class MultiDecoderActivity : DecoderActivity() {

    companion object {
        private val CUSTOM_TABS_INTENT = CustomTabsIntent.Builder().setDefaultColorSchemeParams(CustomTabColorSchemeParams.Builder().setToolbarColor(BLACK).build()).build()
    }

    private var barcode by mutableStateOf<Barcode?>(null)
    private var menuState by mutableStateOf<MenuState?>(null)

    private var previewView: PreviewView? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null

    private val cameraExecutor = Executors.newSingleThreadExecutor()

    private var toast: Toast? = null

    private val viewModel by viewModels<MultiDecoderViewModel>()

    private val requestPermission: ActivityResultLauncher<String> = registerForActivityResult(RequestPermission()) { isGranted: Boolean ->
        when {
            isGranted -> viewModel.reset()
            else -> {
                Toast.makeText(this, R.string.toast_camera_permission_required, LENGTH_LONG).show()
                startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        initViewModel()
        initCameraProvider()
        setContent {
            QrCodeTheme {
                MultiDecoderScreen(
                    barcode = barcode,
                    menu = menuState,
                    onMore = viewModel::requestShowMore,
                    onDismissMenu = viewModel::dismissMenu,
                    onSelectDecoder = viewModel::decoder,
                    onSelectMode = viewModel::mode,
                    onSelectTheme = viewModel::theme,
                    onGenerator = { CUSTOM_TABS_INTENT.launchUrl(this, getString(R.string.webapp).toUri()) },
                    onCopy = { toast = copyToClipboard(this, it.value, toast) },
                    onOpen = { if (!safeStartIntent(this, it.intent)) toast = copyToClipboard(this, it.value, toast) },
                    onCollapsed = viewModel::reset,
                    onBack = viewModel::onBackPressed,
                    onPreviewView = ::onPreviewViewReady,
                )
            }
        }
    }

    private fun initViewModel() {
        viewModel.results.observe(this, ::onResults)
        lifecycleScope.launch {
            repeatOnLifecycle(STARTED) {
                launch { viewModel.menu.collect { menuState = it } }
                launch { viewModel.finish.collect { if (it) { viewModel.onFinishHandled(); finish() } } }
                launch { viewModel.recreate.collect { if (it) { viewModel.onRecreateHandled(); recreate() } } }
            }
        }
    }

    //region Results
    private fun onResults(result: MultiResult) = when (result) {
        is Found -> onFound(result)
        Empty -> onEmpty()
    }

    private fun onFound(found: Found) {
        Log.d(TAG, "onFound($found:)")
        val (barcode, mode, handled) = found
        if (!handled) window.decorView.playSoundEffect(SoundEffectConstants.CLICK)
        when (mode) {
            MANUAL -> this.barcode = barcode
            AUTO -> {
                if (!handled && lifecycle.currentState.isAtLeast(RESUMED) && !safeStartIntent(this, barcode.intent)) {
                    toast = copyToClipboard(this, barcode.value, toast)
                }
            }
        }
        found.handled = true
    }

    private fun onEmpty() {
        barcode = null
    }
    //endregion

    private fun onPreviewViewReady(view: PreviewView) {
        previewView = view
        initTouchGestures(view)
        bindCamera()
    }

    private fun initTouchGestures(view: PreviewView) {
        val scaleDetector = ScaleGestureDetector(
            this,
            object : SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean = camera?.apply {
                    cameraControl.setZoomRatio((cameraInfo.zoomState.value?.zoomRatio ?: 0F) * detector.scaleFactor)
                }.let { true }
            },
        )
        val meteringPointFactory = view.meteringPointFactory
        val gestureDetector = GestureDetector(
            this,
            object : SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = camera?.cameraControl?.startFocusAndMetering(
                    FocusMeteringAction.Builder(meteringPointFactory.createPoint(e.x, e.y)).build(),
                ).let { super.onDown(e) }
            },
        )
        view.setOnTouchListener { view: View, motionEvent: MotionEvent ->
            scaleDetector.onTouchEvent(motionEvent)
            gestureDetector.onTouchEvent(motionEvent)
            if (motionEvent.action == MotionEvent.ACTION_DOWN) view.performClick()
            return@setOnTouchListener true
        }
    }

    //region Camera
    private fun ProcessCameraProvider.bind(): Camera {
        val preview = Preview.Builder().build()
        preview.setSurfaceProvider((previewView ?: return error("No preview view")).surfaceProvider)
        val imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(STRATEGY_KEEP_ONLY_LATEST)
            .build()
        imageAnalysis.setAnalyzer(cameraExecutor, { it.use(viewModel::processImage) })
        unbindAll()
        return bindToLifecycle(this@MultiDecoderActivity, cameraSelector(), preview, imageAnalysis)
    }

    private fun ProcessCameraProvider.cameraSelector() = listOf(DEFAULT_BACK_CAMERA, DEFAULT_FRONT_CAMERA).firstOrNull(::hasCamera) ?: CameraSelector.Builder().build()

    private fun initCameraProvider() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener(Runnable {
            kotlin.runCatching {
                future.get().takeIf { lifecycle.currentState.isAtLeast(CREATED) }
            }.onSuccess {
                cameraProvider = it
                bindCamera()
            }.onFailure {
                Toast.makeText(this, it.message, LENGTH_LONG).apply { setGravity(Gravity.CENTER, 0, 0) }.show()
                finish()
            }
        }, getMainExecutor(this))
    }

    private fun bindCamera() {
        val provider = cameraProvider ?: return
        previewView ?: return
        kotlin.runCatching { provider.bind() }.onSuccess {
            camera = it
        }.onFailure {
            Toast.makeText(this, it.message, LENGTH_LONG).apply { setGravity(Gravity.CENTER, 0, 0) }.show()
            finish()
        }
    }

    private fun hasCameraPermission(): Boolean = checkSelfPermission(this, CAMERA) == PERMISSION_GRANTED

    private fun requestCameraPermission() = requestPermission.launch(CAMERA)
    //endregion

    override fun onStart() {
        super.onStart()
        if (!hasCameraPermission()) requestCameraPermission()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        camera = null
        previewView = null
        cameraProvider = null
    }

}
