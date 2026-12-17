package com.codershubinc.aaxion_music.utils

import android.Manifest
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.ConcurrentHashMap

enum class AudioOutputKind {
    SPEAKER,
    WIRED_HEADSET,
    USB_AUDIO,
    BLUETOOTH,
    HDMI
}

enum class AudioOutputFormFactor {
    EARBUDS,
    HEADPHONES,
    BLUETOOTH_SPEAKER,
    BLUETOOTH_GENERIC,
    WIRED_HEADPHONES,
    USB_AUDIO,
    HDMI,
    TABLET_SPEAKER,
    PHONE_SPEAKER
}

data class AudioOutputCandidate(
    val type: Int,
    val productName: String = "",
    val address: String = ""
)

data class AudioOutputDeviceUi(
    val name: String,
    val kind: AudioOutputKind,
    val formFactor: AudioOutputFormFactor,
    val isExternal: Boolean,
    val batteryPercent: Int? = null,
    val needsBtPermission: Boolean = false
)

private val EARBUDS_KEYWORDS = listOf(
    "buds", "airpods", "pods", "ear", "tws", "freebuds", "wf-",
    "pixel buds", "beats studio", "nothing", "enco", "nord", "liberty",
    "jabra elite", "soundpeats", "tozo", "earfun", "moondrop"
)
private val SPEAKER_KEYWORDS = listOf(
    "speaker", "jbl", "flip", "charge", "boom", "soundlink", "marshall",
    "echo", "homepod", "nest", "roam", "sonos", "soundcore motion", "tribit", "ue "
)
private val HEADPHONE_KEYWORDS = listOf(
    "headphone", "headset", "wh-", "quietcomfort", "qc35", "qc45",
    "momentum", "crusher", "px7", "px8", "bathys", "solo", "studio3"
)

internal fun inferBluetoothFormFactor(
    productName: String,
    btDeviceClass: Int? = null
): AudioOutputFormFactor {
    val lower = productName.lowercase()
    if (EARBUDS_KEYWORDS.any { lower.contains(it) }) return AudioOutputFormFactor.EARBUDS
    if (SPEAKER_KEYWORDS.any { lower.contains(it) }) return AudioOutputFormFactor.BLUETOOTH_SPEAKER
    if (HEADPHONE_KEYWORDS.any { lower.contains(it) }) return AudioOutputFormFactor.HEADPHONES

    return when (btDeviceClass) {
        BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
        BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO,
        BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO -> AudioOutputFormFactor.BLUETOOTH_SPEAKER
        BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES -> AudioOutputFormFactor.HEADPHONES
        BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET -> AudioOutputFormFactor.EARBUDS
        else -> AudioOutputFormFactor.BLUETOOTH_GENERIC
    }
}

internal fun resolveActiveAudioOutputFromCandidates(
    candidates: List<AudioOutputCandidate>,
    fallbackSpeakerLabel: String = "Device Speaker",
    isTablet: Boolean = false,
    deviceModelName: String = "",
    batteryLookup: (address: String, productName: String) -> Int? = { _, _ -> null },
    btClassLookup: (address: String, productName: String) -> Int? = { _, _ -> null },
    needsBtPermission: Boolean = false
): AudioOutputDeviceUi {
    fun cleanName(raw: String, fallback: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return fallback
        if (deviceModelName.isNotBlank() && trimmed.equals(deviceModelName, ignoreCase = true)) {
            return fallback
        }
        return trimmed
    }

    candidates.firstOrNull {
        it.type == 26 || it.type == 27 || it.type == 30
    }?.let { dev ->
        val name = cleanName(dev.productName, "Bluetooth Audio")
        val btClass = btClassLookup(dev.address, name)
        val form = if (dev.type == 27) AudioOutputFormFactor.BLUETOOTH_SPEAKER else inferBluetoothFormFactor(name, btClass)
        return AudioOutputDeviceUi(
            name = name,
            kind = AudioOutputKind.BLUETOOTH,
            formFactor = form,
            isExternal = true,
            batteryPercent = batteryLookup(dev.address, name),
            needsBtPermission = needsBtPermission
        )
    }

    candidates.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }?.let { dev ->
        val name = cleanName(dev.productName, "Bluetooth")
        val btClass = btClassLookup(dev.address, name)
        return AudioOutputDeviceUi(
            name = name,
            kind = AudioOutputKind.BLUETOOTH,
            formFactor = inferBluetoothFormFactor(name, btClass),
            isExternal = true,
            batteryPercent = batteryLookup(dev.address, name),
            needsBtPermission = needsBtPermission
        )
    }

    candidates.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
    }?.let { dev ->
        return AudioOutputDeviceUi(
            name = cleanName(dev.productName, "USB Audio"),
            kind = AudioOutputKind.USB_AUDIO,
            formFactor = AudioOutputFormFactor.USB_AUDIO,
            isExternal = true
        )
    }

    candidates.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            it.type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
            it.type == AudioDeviceInfo.TYPE_LINE_DIGITAL
    }?.let { dev ->
        return AudioOutputDeviceUi(
            name = cleanName(dev.productName, "Wired Headphones"),
            kind = AudioOutputKind.WIRED_HEADSET,
            formFactor = AudioOutputFormFactor.WIRED_HEADPHONES,
            isExternal = true
        )
    }

    candidates.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_HDMI ||
            it.type == AudioDeviceInfo.TYPE_HDMI_ARC ||
            it.type == 29
    }?.let { dev ->
        return AudioOutputDeviceUi(
            name = cleanName(dev.productName, "HDMI Audio"),
            kind = AudioOutputKind.HDMI,
            formFactor = AudioOutputFormFactor.HDMI,
            isExternal = true
        )
    }

    return AudioOutputDeviceUi(
        name = fallbackSpeakerLabel,
        kind = AudioOutputKind.SPEAKER,
        formFactor = if (isTablet) AudioOutputFormFactor.TABLET_SPEAKER else AudioOutputFormFactor.PHONE_SPEAKER,
        isExternal = false
    )
}

private object BluetoothBatteryBridge {
    private val cachedBatteryByAddress = ConcurrentHashMap<String, Int>()
    private val cachedBatteryByName = ConcurrentHashMap<String, Int>()
    private val getBatteryMethod by lazy {
        runCatching { BluetoothDevice::class.java.getMethod("getBatteryLevel") }.getOrNull()
    }

    fun hasConnectPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun recordBatteryBroadcast(context: Context, intent: Intent) {
        val level = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
        if (level !in 0..100) return
        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        } ?: return

        runCatching {
            val addr = device.address
            if (!addr.isNullOrBlank()) cachedBatteryByAddress[addr.uppercase()] = level
            if (hasConnectPermission(context)) {
                val devName = device.name
                if (!devName.isNullOrBlank()) cachedBatteryByName[devName.trim().lowercase()] = level
            }
        }
    }

    fun lookupDeviceInfo(
        context: Context,
        address: String,
        productName: String
    ): Pair<Int?, Int?> {
        val normAddr = address.trim().uppercase()
        val normName = productName.trim().lowercase()
        var battery: Int? = cachedBatteryByAddress[normAddr] ?: cachedBatteryByName[normName]
        var btClass: Int? = null

        if (hasConnectPermission(context)) {
            runCatching {
                val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
                val bonded = adapter?.bondedDevices.orEmpty()
                val match = bonded.firstOrNull { d ->
                    (normAddr.isNotBlank() && d.address.equals(normAddr, ignoreCase = true)) ||
                        (normName.isNotBlank() && d.name.equals(productName.trim(), ignoreCase = true))
                }
                if (match != null) {
                    btClass = runCatching { match.bluetoothClass?.deviceClass }.getOrNull()
                    val reflectedLevel = runCatching {
                        (getBatteryMethod?.invoke(match) as? Int)?.takeIf { it in 0..100 }
                    }.getOrNull()
                    if (reflectedLevel != null) {
                        battery = reflectedLevel
                        if (!match.address.isNullOrBlank()) cachedBatteryByAddress[match.address.uppercase()] = reflectedLevel
                        if (!match.name.isNullOrBlank()) cachedBatteryByName[match.name.trim().lowercase()] = reflectedLevel
                    }
                }
            }
        }
        return battery to btClass
    }
}

internal fun queryActiveAudioOutputDevice(
    context: Context,
    isTablet: Boolean = false,
    fallbackSpeakerLabel: String = if (isTablet) "Tablet Speaker" else "Phone Speaker"
): AudioOutputDeviceUi {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ?: return AudioOutputDeviceUi(
            name = fallbackSpeakerLabel,
            kind = AudioOutputKind.SPEAKER,
            formFactor = if (isTablet) AudioOutputFormFactor.TABLET_SPEAKER else AudioOutputFormFactor.PHONE_SPEAKER,
            isExternal = false
        )

    val devices = runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() }
        .getOrDefault(emptyList())
    val candidates = devices.map { device ->
        AudioOutputCandidate(
            type = device.type,
            productName = runCatching { device.productName?.toString().orEmpty() }.getOrDefault(""),
            address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { device.address.orEmpty() }.getOrDefault("")
            } else ""
        )
    }

    val hasBtPerm = BluetoothBatteryBridge.hasConnectPermission(context)
    return resolveActiveAudioOutputFromCandidates(
        candidates = candidates,
        fallbackSpeakerLabel = fallbackSpeakerLabel,
        isTablet = isTablet,
        deviceModelName = Build.MODEL.orEmpty(),
        batteryLookup = { addr, name -> BluetoothBatteryBridge.lookupDeviceInfo(context, addr, name).first },
        btClassLookup = { addr, name -> BluetoothBatteryBridge.lookupDeviceInfo(context, addr, name).second },
        needsBtPermission = !hasBtPerm
    )
}

internal fun openSystemAudioOutputSwitcher(context: Context) {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    runCatching {
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
    }
}

fun audioOutputIcon(device: AudioOutputDeviceUi): ImageVector = when (device.formFactor) {
    AudioOutputFormFactor.EARBUDS -> Icons.Rounded.Earbuds
    AudioOutputFormFactor.HEADPHONES,
    AudioOutputFormFactor.WIRED_HEADPHONES -> Icons.Rounded.Headphones
    AudioOutputFormFactor.BLUETOOTH_SPEAKER -> Icons.Rounded.Speaker
    AudioOutputFormFactor.BLUETOOTH_GENERIC -> Icons.Rounded.BluetoothAudio
    AudioOutputFormFactor.USB_AUDIO -> Icons.Rounded.Usb
    AudioOutputFormFactor.HDMI -> Icons.Rounded.Tv
    AudioOutputFormFactor.TABLET_SPEAKER -> Icons.Rounded.TabletAndroid
    AudioOutputFormFactor.PHONE_SPEAKER -> Icons.Rounded.PhoneAndroid
}

@Composable
fun rememberActiveAudioOutputDevice(
    autoRequestBtPermission: Boolean = false
): AudioOutputDeviceUi {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val speakerLabel = if (isTablet) "Tablet Speaker" else "Phone Speaker"

    var refreshNonce by remember { mutableIntStateOf(0) }
    var hasPromptedBtPermission by rememberSaveable { mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refreshNonce++ }

    var currentOutput by remember(context, isTablet, speakerLabel) {
        mutableStateOf(queryActiveAudioOutputDevice(context, isTablet, speakerLabel))
    }

    LaunchedEffect(refreshNonce) {
        currentOutput = queryActiveAudioOutputDevice(context, isTablet, speakerLabel)
    }

    LaunchedEffect(autoRequestBtPermission, currentOutput.kind, currentOutput.needsBtPermission) {
        if (autoRequestBtPermission &&
            currentOutput.kind == AudioOutputKind.BLUETOOTH &&
            currentOutput.needsBtPermission &&
            !hasPromptedBtPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            hasPromptedBtPermission = true
            btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    DisposableEffect(context, lifecycleOwner, isTablet, speakerLabel) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val mainHandler = Handler(Looper.getMainLooper())
        val refreshOutput: () -> Unit = {
            currentOutput = queryActiveAudioOutputDevice(context, isTablet, speakerLabel)
        }

        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refreshOutput()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refreshOutput()
        }
        runCatching { audioManager?.registerAudioDeviceCallback(deviceCallback, mainHandler) }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED") {
                    BluetoothBatteryBridge.recordBatteryBroadcast(context, intent)
                }
                refreshOutput()
            }
        }
        val filter = IntentFilter().apply {
            addAction(AudioManager.ACTION_HEADSET_PLUG)
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
        }
        runCatching {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshOutput()
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        refreshOutput()

        onDispose {
            runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
            runCatching { context.unregisterReceiver(receiver) }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    return currentOutput
}
