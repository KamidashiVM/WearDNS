package ru.wear.activation

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.roundToInt

object ProfileTransfer {
    const val DATA = "profile_data"
    const val MAX_BYTES = 256 * 1024
    internal fun open(activity: Activity) {
        activity.startActivity(Intent(activity, TransferActivity::class.java))
    }
    fun read(input: InputStream): ByteArray = input.use {
        val out = java.io.ByteArrayOutputStream()
        val block = ByteArray(8192)
        while (true) {
            val n = it.read(block)
            if (n < 0) break
            require(out.size() + n <= MAX_BYTES)
            out.write(block,0,n)
        }
        require(out.size() > 0)
        out.toByteArray()
    }
}

// Neither device listens until the owner selects a bonded peer and a transfer direction.
@SuppressLint("MissingPermission")
class TransferActivity : Activity() {
    private val watch get() = packageName == WATCH
    private val adapter by lazy { getSystemService(BluetoothManager::class.java).adapter }
    private val handler = Handler(Looper.getMainLooper())
    private var bytes: ByteArray? = null
    private lateinit var body: LinearLayout
    private lateinit var labels: Context
    private var session: Session? = null
    private var permissionAsked = false
    private val timeout = Runnable { session?.let { it.close(); session = null; failure() } }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
    private fun label(id: Int) = labels.getString(id)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val code = intent.getStringExtra("language")
        labels = if (code == "ru" || code == "en") createConfigurationContext(
            Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(code)) }) else this
        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(if (watch) 32 else 40), dp(18), dp(32))
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            isFillViewport = true
            addView(body)
        })
        bytes = intent.getByteArrayExtra(ProfileTransfer.DATA)
        if (watch) devices() else home()
    }

    private fun show(title: Int, detail: Int? = null) {
        body.removeAllViews()
        (body.parent as ScrollView).scrollTo(0,0)
        fun text(id: Int, large: Boolean) {
            body.addView(TextView(this).apply {
                text = label(id)
                gravity = Gravity.CENTER
                textSize = if (large) (if (watch) 17f else 23f) else (if (watch) 13f else 16f)
                setTextColor(if (large) 0xff77e6ce.toInt() else Color.WHITE)
                setPadding(0,dp(6),0,dp(8))
            })
        }
        text(title,true)
        detail?.let { text(it,false) }
    }
    private fun button(title: String, click: () -> Unit) {
        body.addView(Button(this).apply {
            text = title
            isAllCaps = false
            textSize = if (watch) 14f else 16f
            minHeight = dp(48)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(0xff19232a.toInt())
                cornerRadius = dp(24).toFloat()
            }
            setPadding(dp(10),dp(6),dp(10),dp(6))
            setOnClickListener { click() }
        },LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(6) })
    }

    private fun home() {
        bytes = null
        show(R.string.bt_title,R.string.bt_steps)
        button(label(R.string.bt_receive)) { devices() }
        button(label(R.string.bt_send)) { chooseFile(false) }
        button(label(R.string.bt_close)) { finish() }
    }

    @Suppress("DEPRECATION")
    private fun chooseFile(save: Boolean) {
        val action = if (save) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT
        val picker = Intent(action).addCategory(Intent.CATEGORY_OPENABLE)
        picker.type = if (save) "application/json" else "*/*"
        if (save) picker.putExtra(Intent.EXTRA_TITLE,"WearDNS.json")
        runCatching { startActivityForResult(picker,if (save) 2 else 1) }.onFailure { failure() }
    }

    @Deprecated("Activity result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        val uri = data?.data
        if (uri == null || resultCode != RESULT_OK) {
            if (requestCode == 2) savePrompt() else home()
            return
        }
        show(R.string.bt_busy)
        thread(name = "WearDNS file") {
            val result = runCatching {
                if (requestCode == 1) bytes = ProfileTransfer.read(requireNotNull(contentResolver.openInputStream(uri)))
                else requireNotNull(contentResolver.openOutputStream(uri,"wt")).use { it.write(requireNotNull(bytes)) }
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    if (result.isFailure) failure()
                    else if (requestCode == 1) devices() else done()
                }
            }
        }
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if (code == 71) devices()
    }
    private fun devices() {
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            if (!permissionAsked) {
                permissionAsked = true
                requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT),71)
            } else failure()
            return
        }
        val paired = runCatching { adapter?.takeIf { it.isEnabled }?.bondedDevices }.getOrNull()
        if (paired.isNullOrEmpty()) { failure(); return }
        show(if (watch) R.string.bt_pick_phone else R.string.bt_pick_watch,
            if (watch) R.string.bt_watch_help else R.string.bt_steps)
        for (device in paired) {
            val title = runCatching { device.name }.getOrNull() ?: label(R.string.bt_device)
            button("$title · ${device.address.takeLast(5)}") { startSession(device) }
        }
        button(label(R.string.bt_close)) { finish() }
    }

    private fun startSession(peer: BluetoothDevice) {
        if (session != null) return
        val current = Session(peer,bytes)
        session = current
        show(if (watch) R.string.bt_wait else R.string.bt_busy, if (watch) R.string.bt_wait_hint else null)
        button(label(R.string.bt_cancel)) { current.close(); finish() }
        handler.postDelayed(timeout,90000L)
        thread(name="WearDNS Bluetooth transfer") {
            val received = runCatching { current.exchange() }
            current.close()
            runOnUiThread {
                if (session !== current || isFinishing || isDestroyed) return@runOnUiThread
                handler.removeCallbacks(timeout)
                session = null
                if (received.isFailure) { failure(); return@runOnUiThread }
                val result = received.getOrNull()
                if (watch) {
                    setResult(RESULT_OK,Intent().apply { if (result != null) putExtra(ProfileTransfer.DATA,result) })
                    finish()
                } else if (result != null) {
                    bytes = result
                    savePrompt()
                } else done()
            }
        }
    }

    private fun savePrompt() {
        show(R.string.bt_received)
        button(label(R.string.bt_save)) { chooseFile(true) }
        button(label(R.string.bt_close)) { finish() }
    }
    private fun done() {
        show(R.string.bt_done)
        button(label(R.string.bt_close)) { finish() }
    }
    private fun failure() {
        show(R.string.bt_fail,R.string.bt_hint)
        button(label(R.string.bt_again)) { if (watch) devices() else home() }
        button(label(R.string.bt_close)) { finish() }
    }
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        session?.close()
        session = null
        super.onDestroy()
    }

    private inner class Session(private val peer: BluetoothDevice, private val outgoing: ByteArray?) {
        @Volatile private var server: BluetoothServerSocket? = null
        @Volatile private var socket: BluetoothSocket? = null
        private val closed = AtomicBoolean()

        fun exchange(): ByteArray? {
            val uuid = UUID.fromString("6c12921e-4ab1-4467-9416-7df032ee814c")
            check(peer.bondState == BluetoothDevice.BOND_BONDED)
            val conn = if (watch) {
                val listener = requireNotNull(adapter).listenUsingRfcommWithServiceRecord("WearDNS profiles",uuid)
                server = listener
                check(!closed.get())
                listener.accept(85000).also { socket = it }
            } else peer.createRfcommSocketToServiceRecord(uuid).also {
                socket = it
                check(!closed.get())
                it.connect()
            }
            check(!closed.get() && conn.remoteDevice == peer)
            val output = DataOutputStream(conn.outputStream)
            val input = DataInputStream(conn.inputStream)
            output.writeUTF("WearDNS/1")
            output.writeBoolean(outgoing != null)
            output.flush()
            check(input.readUTF() == "WearDNS/1" && input.readBoolean() == (outgoing == null))
            if (outgoing != null) {
                require(outgoing.size in 1..ProfileTransfer.MAX_BYTES)
                output.writeInt(outgoing.size)
                output.write(outgoing)
                output.flush()
                check(input.readBoolean())
                return null
            }
            val count = input.readInt()
            require(count in 1..ProfileTransfer.MAX_BYTES)
            val data = ByteArray(count)
            input.readFully(data)
            output.writeBoolean(true)
            output.flush()
            return data
        }
        fun close() {
            closed.set(true)
            runCatching { server?.close() }
            runCatching { socket?.close() }
        }
    }
}
