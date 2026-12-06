package fr.smarquis.qrcode.ui.multi

import android.os.SystemClock
import androidx.annotation.WorkerThread
import androidx.camera.core.ImageProxy
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.smarquis.qrcode.model.Barcode
import fr.smarquis.qrcode.model.Decoder
import fr.smarquis.qrcode.model.Mode
import fr.smarquis.qrcode.model.Mode.AUTO
import fr.smarquis.qrcode.model.Mode.MANUAL
import fr.smarquis.qrcode.model.Theme
import fr.smarquis.qrcode.settings.SettingsRepository
import fr.smarquis.qrcode.ui.multi.MultiResult.Empty
import fr.smarquis.qrcode.utils.DecoderDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

/**
 * One-off ViewModel events are reduced to UI state (menu visibility, finish, recreate) per the
 * official guidance: the activity observes [menu] and consumes [finish] / [recreate] through
 * [onFinishHandled] / [onRecreateHandled].
 */
@HiltViewModel
class MultiDecoderViewModel @Inject constructor(
    private val decoder: DecoderDispatcher,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _results = MutableLiveData<MultiResult>()
    val results: LiveData<MultiResult> get() = _results

    private val _menu = MutableStateFlow<MenuState?>(null)
    val menu: StateFlow<MenuState?> = _menu.asStateFlow()

    private val _finish = MutableStateFlow(false)
    val finish: StateFlow<Boolean> = _finish.asStateFlow()

    private val _recreate = MutableStateFlow(false)
    val recreate: StateFlow<Boolean> = _recreate.asStateFlow()

    //region Settings
    fun decoder(decoder: Decoder) = viewModelScope.launch {
        if (settings.decoder.first() == decoder) return@launch
        settings.decoder(decoder)
        reset()
    }

    fun mode(mode: Mode) = viewModelScope.launch {
        if (settings.mode.first() == mode) return@launch
        settings.mode(mode)
        reset()
    }

    fun theme(theme: Theme) = viewModelScope.launch {
        if (settings.theme.first() == theme) return@launch
        settings.theme(theme)
        _recreate.value = true
    }
    //endregion

    @WorkerThread
    fun processImage(image: ImageProxy) = runBlocking {
        decoder.decode(image)?.takeIf {
            when (settings.mode.first()) {
                // Only post when the decoded code differs from the one currently shown.
                MANUAL -> barcode()?.value != it.value
                AUTO -> enoughTimeElapsed(barcode(), 5000)
            }
        }?.let {
            MultiResult.Found(it, settings.mode.first())
        }?.let {
            _results.postValue(it)
        }
    }

    fun requestShowMore() = viewModelScope.launch {
        _menu.value = MenuState(
            decoder = settings.decoder.first(),
            mode = settings.mode.first(),
            theme = settings.theme.first(),
        )
    }

    fun dismissMenu() {
        _menu.value = null
    }

    fun reset() {
        _results.value = Empty
    }

    fun onBackPressed() = viewModelScope.launch {
        when (settings.mode.first()) {
            MANUAL -> when (barcode()) {
                is Barcode -> reset()
                null -> _finish.value = true
            }

            AUTO -> _finish.value = true
        }
    }

    fun onFinishHandled() {
        _finish.value = false
    }

    fun onRecreateHandled() {
        _recreate.value = false
    }

    private fun barcode(): Barcode? = when (val it = results.value) {
        is MultiResult.Found -> it.barcode
        Empty, null -> null
    }

    private fun enoughTimeElapsed(old: Barcode?, timeout: Long) = if (old == null) true else SystemClock.elapsedRealtime() - old.timestamp > timeout

}