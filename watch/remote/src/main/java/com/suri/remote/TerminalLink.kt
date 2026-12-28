package com.suri.remote

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.UUID

/** One connection to the S3 only. Commands expire on disconnect. */
@SuppressLint("MissingPermission")
class TerminalLink(private val context: Context, private val changed: (String, Terminal?) -> Unit) {
    private val adapter = context.getSystemService(BluetoothManager::class.java).adapter
    private val main = Handler(Looper.getMainLooper())
    private var running = false
    private var scanner: BluetoothLeScanner? = null
    private var link: BluetoothGatt? = null
    private var control: BluetoothGattCharacteristic? = null
    private var ready = false
    private var busy = false
    private val queue = ArrayDeque<String>()
    private fun uuid(s: String) = UUID.fromString("9e5d100$s-7b3a-4c0f-91c2-245000000001")
    private val serviceId = uuid("1")
    private val eventId = uuid("2")
    private val commandId = uuid("3")
    private val cccd = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    private val timeout = Runnable { retry("SIN RESPUESTA") }
    private val scanAgain = Runnable { scan() }
    private fun arm(ms: Long) {
        main.removeCallbacks(timeout)
        main.postDelayed(timeout, ms)
    }

    fun start() {
        if (running) return
        running = true
        scan()
    }

    fun stop() {
        running = false
        clear()
    }

    private fun stopScan() {
        val old = scanner
        scanner = null
        runCatching { old?.stopScan(results) }
    }

    private fun clear() {
        main.removeCallbacksAndMessages(null)
        stopScan()
        val old = link
        link = null
        control = null
        busy = false
        ready = false
        queue.clear()
        runCatching { old?.disconnect() }
        runCatching { old?.close() }
    }

    private fun retry(message: String) {
        clear()
        if (!running) return
        changed(message, null)
        main.postDelayed(scanAgain, 2400)
    }

    private fun scan() {
        if (!running || scanner != null || link != null) return
        try {
            val current = adapter?.bluetoothLeScanner ?: return retry("ACTIVA BT")
            scanner = current
            changed("BUSCANDO S3", null)
            val filter = ScanFilter.Builder().setDeviceName("PFT-SuriOS S3").build()
            current.startScan(listOf(filter),
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), results)
            arm(12000)
        } catch (_: SecurityException) { retry("SIN PERMISO") }
          catch (_: IllegalStateException) { retry("ACTIVA BT") }
    }

    private val results = object : ScanCallback() {
        override fun onScanResult(type: Int, result: ScanResult) {
            if (!running || scanner == null || link != null) return
            stopScan()
            changed("CONECTANDO", null)
            arm(9000)
            link = runCatching { result.device.connectGatt(context, false, callbacks, BluetoothDevice.TRANSPORT_LE) }.getOrNull()
            if (link == null) retry("SIN ENLACE")
        }
        override fun onScanFailed(code: Int) {
            if (scanner != null) retry("BUSCANDO S3")
        }
    }

    fun send(command: String): Boolean {
        if (!ready || queue.size >= 4) return false
        queue.addLast(command)
        pump()
        return link != null
    }

    private fun pump() {
        val connection = link ?: return
        val out = control ?: return
        if (busy || queue.isEmpty()) return
        busy = true
        val data = (queue.removeFirst() + "\n").encodeToByteArray()
        if (connection.writeCharacteristic(out, data, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
            != BluetoothStatusCodes.SUCCESS) return retry("REINTENTANDO")
        arm(3500)
    }

    private val callbacks = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, state: Int) {
            main.post {
                if (link !== g) return@post
                if (status != 0 || state != BluetoothProfile.STATE_CONNECTED || !g.discoverServices())
                    retry("SIN ENLACE")
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            main.post {
                if (link !== g) return@post
                val service = g.getService(serviceId)
                val events = service?.getCharacteristic(eventId)
                control = service?.getCharacteristic(commandId)
                val d = events?.getDescriptor(cccd)
                if (status != 0 || d == null || control == null || !g.setCharacteristicNotification(events, true)
                    || g.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) != BluetoothStatusCodes.SUCCESS)
                    retry("ERROR BLE")
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            main.post {
                if (link !== g || d.uuid != cccd) return@post
                if (status != 0) return@post retry("ERROR BLE")
                queue.addLast("GET,UI")
                pump()
            }
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            main.post {
                if (link !== g || c.uuid != commandId) return@post
                if (status != 0) return@post retry("ERROR BLE")
                busy = false
                pump()
            }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            if (c.uuid != eventId) return
            val state = Terminal.parse(value) ?: return
            main.post {
                if (link !== g) return@post
                main.removeCallbacks(timeout)
                ready = true
                Log.i("SuriRemote", state.toString())
                changed("S3", state)
            }
        }
    }
}
