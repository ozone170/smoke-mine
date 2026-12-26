package com.ozone170.smokemine.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class BluetoothController(
    context: Context,
    private val listener: Listener
) {
    interface Listener {
        fun onConnectionChanged(status: ConnectionStatus)
        fun onLineReceived(line: String)
        fun onLineSent(rawCommand: String)
        fun onError(message: String)
    }

    private val appContext = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val ioLock = Any()
    private val generationCounter = AtomicInteger(0)

    @Volatile
    private var activeSocket: BluetoothSocket? = null

    @Volatile
    private var outputStream: OutputStream? = null

    @Volatile
    private var userInitiatedDisconnect = false

    @Volatile
    var autoReconnectEnabled: Boolean = true

    private var connectJob: Job? = null
    private var readerJob: Job? = null

    fun isBluetoothSupported(): Boolean = bluetoothAdapter != null
    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<PairedDevice> {
        val adapter = bluetoothAdapter ?: return emptyList()
        if (!hasConnectPermission()) return emptyList()

        return try {
            adapter.bondedDevices.orEmpty().map { device ->
                val name = device.name?.takeIf { it.isNotBlank() } ?: "Unknown Device"
                val isHc = name.contains("HC-05", ignoreCase = true) ||
                    name.contains("HC-06", ignoreCase = true)
                PairedDevice(name = name, address = device.address, isHcModule = isHc)
            }.sortedWith(
                compareByDescending<PairedDevice> { it.isHcModule }
                    .thenBy { it.name.lowercase() }
            )
        } catch (se: SecurityException) {
            listener.onError("Bluetooth permission denied: ${se.message}")
            emptyList()
        }
    }

    fun connect(address: String, displayName: String) {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            listener.onError("This device does not support Bluetooth Classic.")
            return
        }
        if (!adapter.isEnabled) {
            listener.onError("Bluetooth is turned off. Enable Bluetooth first.")
            return
        }
        if (!hasConnectPermission()) {
            listener.onError("Bluetooth permission is required to connect.")
            return
        }

        userInitiatedDisconnect = false
        val gen = generationCounter.incrementAndGet()
        connectJob?.cancel()
        readerJob?.cancel()
        closeResources()
        listener.onConnectionChanged(ConnectionStatus.Connecting(displayName))

        connectJob = scope.launch {
            if (gen != generationCounter.get()) return@launch
            attemptConnect(adapter, address, displayName, gen, isReconnect = false)
        }
    }

    fun disconnect() {
        userInitiatedDisconnect = true
        generationCounter.incrementAndGet()
        connectJob?.cancel()
        readerJob?.cancel()
        closeResources()
        listener.onConnectionChanged(ConnectionStatus.Disconnected)
    }

    fun send(command: String) {
        if (activeSocket?.isConnected != true) return
        scope.launch(writeDispatcher) {
            val out = synchronized(ioLock) { outputStream } ?: return@launch
            try {
                val bytes = command.toByteArray(Charsets.US_ASCII)
                synchronized(ioLock) {
                    out.write(bytes)
                    out.flush()
                }
                listener.onLineSent(command)
            } catch (e: IOException) {
                if (!userInitiatedDisconnect) {
                    listener.onError("Bluetooth write error: ${e.message ?: "Link lost"}")
                    closeResources()
                }
            }
        }
    }

    fun release() {
        userInitiatedDisconnect = true
        generationCounter.incrementAndGet()
        connectJob?.cancel()
        readerJob?.cancel()
        closeResources()
        scope.cancel()
    }

    @SuppressLint("MissingPermission")
    private suspend fun attemptConnect(
        adapter: BluetoothAdapter,
        address: String,
        displayName: String,
        gen: Int,
        isReconnect: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            if (gen == generationCounter.get()) {
                listener.onError("Invalid Bluetooth MAC address: $address")
                listener.onConnectionChanged(ConnectionStatus.Disconnected)
            }
            return@withContext false
        }

        val resolvedName = try {
            if (hasConnectPermission()) device.name?.takeIf { it.isNotBlank() } ?: displayName else displayName
        } catch (_: SecurityException) {
            displayName
        }

        cancelDiscoverySafely(adapter)

        var socket: BluetoothSocket? = null
        var failure: IOException? = null

        try {
            socket = device.createRfcommSocketToServiceRecord(SerialCommands.SPP_UUID)
            socket.connect()
        } catch (secureEx: IOException) {
            failure = secureEx
            try {
                socket?.close()
            } catch (_: IOException) {
            }
            socket = null

            if (gen == generationCounter.get() && !userInitiatedDisconnect) {
                try {
                    socket = device.createInsecureRfcommSocketToServiceRecord(SerialCommands.SPP_UUID)
                    socket.connect()
                    failure = null
                } catch (insecureEx: IOException) {
                    failure = insecureEx
                    try {
                        socket?.close()
                    } catch (_: IOException) {
                    }
                    socket = null
                }
            }
        } catch (se: SecurityException) {
            if (gen == generationCounter.get()) {
                listener.onError("Missing Bluetooth connect permission.")
                listener.onConnectionChanged(ConnectionStatus.Disconnected)
            }
            return@withContext false
        }

        if (gen != generationCounter.get() || userInitiatedDisconnect) {
            try {
                socket?.close()
            } catch (_: IOException) {
            }
            return@withContext false
        }

        if (socket == null || !socket.isConnected) {
            if (!isReconnect) {
                listener.onError(
                    "Could not connect to $resolvedName: ${failure?.message ?: "Connection refused"}"
                )
                listener.onConnectionChanged(ConnectionStatus.Disconnected)
            }
            return@withContext false
        }

        try {
            val out = socket.outputStream
            val input = socket.inputStream
            synchronized(ioLock) {
                activeSocket = socket
                outputStream = out
            }
            listener.onConnectionChanged(ConnectionStatus.Connected(resolvedName, address))
            startReaderLoop(socket, input, address, resolvedName, gen)
            true
        } catch (e: IOException) {
            closeResources()
            if (!isReconnect) {
                listener.onError("Failed to open serial streams: ${e.message}")
                listener.onConnectionChanged(ConnectionStatus.Disconnected)
            }
            false
        }
    }

    private fun startReaderLoop(
        socket: BluetoothSocket,
        inputStream: java.io.InputStream,
        address: String,
        displayName: String,
        gen: Int
    ) {
        readerJob = scope.launch(Dispatchers.IO) {
            val reader = InputStreamReader(inputStream, Charsets.UTF_8)
            val charBuffer = CharArray(512)
            val lineBuilder = StringBuilder(256)

            try {
                while (isActive && gen == generationCounter.get() && !userInitiatedDisconnect && socket.isConnected) {
                    val readCount = reader.read(charBuffer)
                    if (readCount == -1) break
                    if (readCount > 0) {
                        lineBuilder.append(charBuffer, 0, readCount)
                        if (lineBuilder.length > MAX_LINE_BUFFER) {
                            lineBuilder.delete(0, lineBuilder.length - MAX_LINE_BUFFER)
                        }
                        var nlIndex = lineBuilder.indexOf("\n")
                        while (nlIndex >= 0) {
                            val raw = lineBuilder.substring(0, nlIndex)
                            lineBuilder.delete(0, nlIndex + 1)
                            val clean = raw.trimEnd('\r').trim()
                            if (clean.isNotEmpty()) {
                                listener.onLineReceived(clean)
                            }
                            nlIndex = lineBuilder.indexOf("\n")
                        }
                    }
                }
            } catch (_: IOException) {
                // Socket disconnected or closed
            } finally {
                closeResources()
                if (gen == generationCounter.get() && !userInitiatedDisconnect) {
                    scheduleReconnect(address, displayName, gen)
                }
            }
        }
    }

    private fun scheduleReconnect(address: String, displayName: String, gen: Int) {
        if (!autoReconnectEnabled) {
            listener.onError("Connection to $displayName lost.")
            listener.onConnectionChanged(ConnectionStatus.Disconnected)
            return
        }

        connectJob = scope.launch(Dispatchers.IO) {
            val adapter = bluetoothAdapter
            if (adapter == null || !adapter.isEnabled || !hasConnectPermission()) {
                if (gen == generationCounter.get()) {
                    listener.onError("Connection lost. Bluetooth unavailable.")
                    listener.onConnectionChanged(ConnectionStatus.Disconnected)
                }
                return@launch
            }

            val delaysMs = longArrayOf(1500L, 3000L, 5000L)
            for (i in delaysMs.indices) {
                if (gen != generationCounter.get() || userInitiatedDisconnect) return@launch
                val attempt = i + 1
                listener.onConnectionChanged(
                    ConnectionStatus.Reconnecting(displayName, attempt, MAX_RECONNECT_ATTEMPTS)
                )
                delay(delaysMs[i])
                if (gen != generationCounter.get() || userInitiatedDisconnect) return@launch

                if (attemptConnect(adapter, address, displayName, gen, isReconnect = true)) {
                    return@launch
                }
            }

            if (gen == generationCounter.get() && !userInitiatedDisconnect) {
                listener.onError("Lost link to $displayName after $MAX_RECONNECT_ATTEMPTS reconnect attempts.")
                listener.onConnectionChanged(ConnectionStatus.Disconnected)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun cancelDiscoverySafely(adapter: BluetoothAdapter) {
        if (!hasScanPermission()) return
        try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
        } catch (_: SecurityException) {
        }
    }

    private fun closeResources() {
        synchronized(ioLock) {
            try {
                outputStream?.close()
            } catch (_: IOException) {
            }
            outputStream = null
            try {
                activeSocket?.close()
            } catch (_: IOException) {
            }
            activeSocket = null
        }
    }

    companion object {
        private const val MAX_RECONNECT_ATTEMPTS = 3
        private const val MAX_LINE_BUFFER = 8192
    }
}
