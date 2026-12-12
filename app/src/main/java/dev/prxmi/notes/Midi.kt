package dev.prxmi.notes

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid

/**
 * Connects to every MIDI device that sends notes: USB (Android exposes it on its own)
 * and Bluetooth LE MIDI (we scan for it ourselves while the app is in front and nothing is connected).
 * Note-ons go to [onNote] on the main thread.
 */
@SuppressLint("MissingPermission")
class Midi(private val ctx: Context, private val onStatus: (String?) -> Unit) {
    var onNote: (Int) -> Unit = {}

    private val main = Handler(Looper.getMainLooper())
    private val mm = ctx.getSystemService(MidiManager::class.java)
    private val bt = ctx.getSystemService(BluetoothManager::class.java)?.adapter
    private val open = mutableMapOf<Int, Pair<MidiDevice, MidiOutputPort>>()
    private val pendingBle = mutableSetOf<String>()
    private var active = false
    private var scanning = false

    private val receiver = object : MidiReceiver() {
        private var status = 0
        private var data1 = -1
        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            for (i in offset until offset + count) {
                val b = msg[i].toInt() and 0xFF
                when {
                    b >= 0xF8 -> {} // realtime, ignore
                    b >= 0x80 -> { status = b; data1 = -1 }
                    data1 < 0 -> data1 = b
                    else -> {
                        if (status and 0xF0 == 0x90 && b > 0) {
                            val n = data1
                            main.post { onNote(n) }
                        }
                        data1 = -1 // running status
                    }
                }
            }
        }
    }

    private val callback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(info: MidiDeviceInfo) = connect(info)
        override fun onDeviceRemoved(info: MidiDeviceInfo) {
            open.remove(info.id)?.let { (d, p) -> p.close(); d.close() }
            report()
            updateScan()
        }
    }

    private val scanCb = object : ScanCallback() {
        override fun onScanResult(type: Int, r: ScanResult) { main.post { openBle(r.device) } }
        override fun onScanFailed(errorCode: Int) { scanning = false }
    }

    init {
        mm?.registerDeviceCallback(callback, main)
        @Suppress("DEPRECATION")
        mm?.devices?.forEach { connect(it) }
    }

    /** Call from onResume / onPause: Bluetooth scanning only happens while the app is visible. */
    fun setActive(on: Boolean) {
        active = on
        updateScan()
        report()
    }

    fun close() {
        active = false; updateScan()
        mm?.unregisterDeviceCallback(callback)
        open.values.forEach { (d, p) -> p.close(); d.close() }
        open.clear()
    }

    private fun connect(info: MidiDeviceInfo) {
        if (info.outputPortCount == 0 || open.containsKey(info.id)) return
        if (info.type == MidiDeviceInfo.TYPE_BLUETOOTH) return // opened via openBle
        mm!!.openDevice(info, { dev -> dev?.let { attach(it) } }, main)
    }

    private fun openBle(dev: BluetoothDevice) {
        if (open.isNotEmpty() || !pendingBle.add(dev.address)) return
        stopScan()
        mm?.openBluetoothDevice(dev, { d ->
            pendingBle.remove(dev.address)
            if (d == null) updateScan() else attach(d)
        }, main)
    }

    private fun attach(dev: MidiDevice) {
        if (open.containsKey(dev.info.id)) return dev.close()
        val port = dev.openOutputPort(0) ?: return dev.close()
        port.connect(receiver)
        open[dev.info.id] = dev to port
        report()
        updateScan()
    }

    private fun canScan() = bt?.isEnabled == true && ctx.checkSelfPermission(
        if (android.os.Build.VERSION.SDK_INT >= 31) android.Manifest.permission.BLUETOOTH_SCAN
        else android.Manifest.permission.ACCESS_FINE_LOCATION
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    fun updateScan() {
        val want = active && open.isEmpty() && pendingBle.isEmpty()
        if (want && !scanning && canScan()) {
            val filter = ScanFilter.Builder().setServiceUuid(MIDI_UUID).build()
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            runCatching { bt!!.bluetoothLeScanner?.startScan(listOf(filter), settings, scanCb); scanning = true }
        } else if (!want) stopScan()
    }

    private fun stopScan() {
        if (!scanning) return
        scanning = false
        runCatching { bt?.bluetoothLeScanner?.stopScan(scanCb) }
    }

    private fun report() {
        val name = open.values.firstOrNull()?.first?.info?.properties?.getString(MidiDeviceInfo.PROPERTY_NAME)
        onStatus(name ?: if (open.isNotEmpty()) "MIDI" else null)
    }

    companion object {
        val MIDI_UUID: ParcelUuid = ParcelUuid.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700")
    }
}
