package ru.wear.activation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.net.SocketTimeoutException
import java.io.File
import android.text.TextWatcher
import android.text.Editable
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.roundToInt

class PairActivity : Activity() {
    private val watch get() = packageName == WATCH
    private val main = Handler(Looper.getMainLooper())
    private var discovery: Discovery? = null
    private lateinit var body: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var labels: Context
    private val mint = Color.rgb(119,230,206)
    private enum class Page { INTRO, SCAN, FIELDS, RUNNING, RESULT }
    private var page = Page.INTRO
    @Volatile private var running = false
    private var worker: Thread? = null
    private var lastIp = ""
    private var lastPair = ""
    private var lastConnect = ""
    private var addresses: LinearLayout? = null
    private var connect: EditText? = null
    private var pair: EditText? = null
    private var host: EditText? = null
    private var choices: LinearLayout? = null
    private var adverts = emptyList<Advert>()
    private var installed: Operation? = null
    private val actions = LinkedBlockingQueue<Operation>(1)
    private var stageLabel: TextView? = null
    private var bar: ProgressBar? = null
    private val stopDiscovery = Runnable { stopScan() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
    private fun label(id: Int) = labels.getString(id)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val language = intent.getStringExtra("language")
        labels = if (language == "en" || language == "ru") createConfigurationContext(
            Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }) else this
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        scroll = ScrollView(this).apply { setBackgroundColor(Color.BLACK); isFillViewport=true }
        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val h = dp(if (watch) 20 else 24)
            val v = dp(if (watch) 40 else 32)
            setPadding(h,v,h,v)
        }
        scroll.addView(body)
        setContentView(scroll)
        if (watch) {
            if (checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED)
                result(R.string.adb_done)
            else form()
        } else {
            lastIp = intent.getStringExtra("address").orEmpty()
            lastConnect = intent.getStringExtra("connect").orEmpty()
            lastPair = intent.getStringExtra("pair").orEmpty()
            if (localIp(lastIp)) form() else intro()
        }
    }

    private fun add(view: View) {
        body.addView(view,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(8) })
    }

    private fun text(id: Int, title: Boolean = false): TextView = TextView(this).apply {
        text = label(id)
        textSize = if (title) (if (watch) 18f else 25f) else (if (watch) 13f else 16f)
        if (title) setTypeface(typeface,Typeface.BOLD)
        gravity = Gravity.CENTER
        setTextColor(if (title) mint else Color.rgb(203,218,222))
        add(this)
    }

    private fun button(id: Int, primary: Boolean = false, click: () -> Unit) {
        button(label(id), primary, click = click)
    }

    private fun button(label: String, primary: Boolean = false, group: LinearLayout = body, click: () -> Unit) {
        val b = Button(this).apply {
            text = label
            isAllCaps = false
            textSize = if (watch) 14f else 16f
            minHeight = dp(48)
            setTextColor(if (primary) Color.BLACK else Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(if (primary) mint else Color.rgb(25,35,42))
            }
            setPadding(dp(9),dp(6),dp(9),dp(6))
            setOnClickListener { click() }
        }
        group.addView(b,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(8) })
    }

    private fun field(id: Int): EditText {
        val caption = text(id)
        return EditText(this).apply {
            this.id = View.generateViewId()
            caption.labelFor = this.id
            isSaveEnabled = false
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            setSingleLine()
            inputType = when(id) {
                R.string.adb_ip -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                R.string.adb_code -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
                else -> InputType.TYPE_CLASS_NUMBER
            }
            filters = arrayOf(InputFilter.LengthFilter(when(id) { R.string.adb_ip -> 15; R.string.adb_code -> 6; else -> 5 }))
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            minHeight = dp(48)
            if (watch) {
                isFocusable = false
                isCursorVisible = false
                showSoftInputOnFocus = false
                setOnClickListener { keypad(this,id == R.string.adb_code) }
            }
            add(this)
        }
    }

    private fun keypad(box: EditText, secret: Boolean) {
        val dialog = android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen)
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val max = if (secret) 6 else 5
        var digits = ""
        val pad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
        }
        val display = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 17f
            setTextColor(mint)
            text = "–".repeat(max)
        }
        pad.addView(display,LinearLayout.LayoutParams(-1,0,1.05f))
        val side = minOf(resources.configuration.screenWidthDp,resources.configuration.screenHeightDp)
        val keyWidth = dp((side * .21f).toInt())
        pad.setPadding(0,dp((side * .07f).toInt()),0,dp((side * .12f).toInt()))
        fun key(c: Char) {
            when {
                c == '✓' -> {
                    if (digits.isNotEmpty()) { box.tag = null; box.setText(digits) }
                    dialog.dismiss()
                }
                c == '⌫' -> digits = digits.dropLast(1)
                digits.length < max -> digits += c
            }
            display.text = (if (secret) "•".repeat(digits.length) else digits) + "–".repeat(max-digits.length)
        }
        for (row in listOf("123","456","789","⌫0✓")) {
            val strip = LinearLayout(this).apply { gravity = Gravity.CENTER }
            for (c in row) {
                val b = Button(this).apply {
                    text = c.toString()
                    setTextColor(if (c.isDigit()) Color.WHITE else mint)
                    textSize = 17f
                    setPadding(0,0,0,0)
                    minHeight = 0
                    minWidth = 0
                    background = GradientDrawable().apply {
                        cornerRadius = dp(20).toFloat()
                        setColor(Color.rgb(25,35,42))
                    }
                    setOnClickListener { key(c) }
                }
                strip.addView(b,LinearLayout.LayoutParams(keyWidth,-1).apply { setMargins(3,3,3,3) })
            }
            pad.addView(strip,LinearLayout.LayoutParams(-1,0,1f))
        }
        dialog.setContentView(pad)
        dialog.setOnKeyListener { _,code,event ->
            val c = when (code) {
                in 7..16 -> '0'+(code-7)
                android.view.KeyEvent.KEYCODE_DEL -> '⌫'
                android.view.KeyEvent.KEYCODE_ENTER -> '✓'
                else -> return@setOnKeyListener false
            }
            if (event.action == android.view.KeyEvent.ACTION_UP) key(c)
            true
        }
        dialog.show()
    }


    private fun screen(next: Page) {
        stopScan()
        page = next
        addresses = null
        choices = null
        host = null
        connect = null
        pair = null
        stageLabel = null
        bar = null
        body.removeAllViews()
        scroll.scrollTo(0,0)
    }

    private fun intro() {
        screen(Page.INTRO)
        text(R.string.adb_helper,true)
        body.addView(ImageView(this).apply {
            setImageResource(R.drawable.adb_pair_guide)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            scaleType = ImageView.ScaleType.FIT_CENTER
        },LinearLayout.LayoutParams(-1,dp(130)))
        text(R.string.adb_phone_intro)
        text(R.string.adb_explain)
        button(R.string.adb_find,true) { scanPage() }
        button(R.string.adb_transfer_profiles) { ProfileTransfer.open(this) }
    }

    private fun group() = LinearLayout(this).also {
        it.orientation = LinearLayout.VERTICAL
        add(it)
    }

    private fun scanPage() {
        screen(Page.SCAN)
        text(R.string.adb_find,true)
        text(R.string.adb_choose_watch)
        addresses = group()
        button(R.string.adb_manual) { form() }
        button(R.string.adb_refresh) { scanPage() }
        button(R.string.adb_back) { intro() }
        if (hasWindowFocus()) startScan()
    }

    private fun rememberFields() {
        lastIp = host?.text?.toString()?.trim().orEmpty()
        lastConnect = manual(connect)
        lastPair = manual(pair)
    }

    private fun manual(box: EditText?) = box?.takeIf { it.tag != it.text.toString() }?.text?.toString().orEmpty()

    private fun form() {
        screen(Page.FIELDS)
        text(if (watch) R.string.adb_title else R.string.adb_pair_step,true)
        text(if (watch) R.string.adb_intro else R.string.adb_pair_help)
        if (watch) button(R.string.adb_settings) {
            runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { Toast.makeText(this,label(R.string.adb_settings_fail),Toast.LENGTH_LONG).show() }
        }
        if (!watch) host = field(R.string.adb_ip).apply { setText(lastIp) }
        connect = field(R.string.adb_connect).apply { setText(lastConnect) }
        pair = field(R.string.adb_pair).apply { setText(lastPair) }
        choices = group()
        val code = field(R.string.adb_code)
        if (watch) text(R.string.adb_explain)
        val error = text(R.string.adb_invalid).apply { visibility = View.GONE }
        host?.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { renderServices() }
            override fun beforeTextChanged(s: CharSequence?,start: Int,count: Int,after: Int) = Unit
            override fun onTextChanged(s: CharSequence?,start: Int,before: Int,count: Int) = Unit
        })
        button(if (watch) R.string.adb_start else R.string.adb_inspect,true) {
            val ip = host?.text?.toString()?.trim().orEmpty()
            val p = pair?.text?.toString()?.toIntOrNull() ?: 0
            val c = connect?.text?.toString()?.toIntOrNull() ?: 0
            val pin = code.text.toString()
            if (!watch && !localIp(ip) || !validEntry(p,c,pin)) {
                error.text = label(if (!watch && !localIp(ip)) R.string.adb_invalid_ip else R.string.adb_invalid)
                error.visibility = View.VISIBLE
            } else {
                rememberFields()
                code.text.clear()
                start(ip,p,c,pin)
            }
        }
        button(R.string.adb_refresh) { startScan() }
        if (!watch) button(R.string.adb_back) { rememberFields(); scanPage() }
        button(R.string.adb_cancel) { finish() }
        if (hasWindowFocus()) startScan()
    }

    private fun startScan() {
        stopScan()
        if (page != Page.FIELDS && page != Page.SCAN) return
        adverts = emptyList()
        renderServices()
        discovery = runCatching { Discovery(this,watch) {
            adverts = it
            renderServices()
        } }.getOrNull()
        main.postDelayed(stopDiscovery,90000L)
    }

    private fun stopScan() {
        main.removeCallbacks(stopDiscovery)
        discovery?.close()
        discovery = null
    }

    private fun renderServices() {
        addresses?.let { group ->
            group.removeAllViews()
            adverts.map { it.address }.distinct().sorted().forEach { ip ->
                val ports = adverts.ports(ip,false)
                val details = if (ports.isEmpty()) ip else ip + "  ·  " + ports.joinToString()
                button(details,true,group) {
                    if (lastIp != ip) { lastPair = ""; lastConnect = "" }
                    lastIp = ip
                    form()
                }
            }
        }
        val group = choices ?: return
        group.removeAllViews()
        val ip = if (watch) "127.0.0.1" else host?.text?.toString()?.trim().orEmpty()
        fun port(box: EditText?, pairing: Boolean) {
            box ?: return
            val ports = adverts.ports(ip,pairing)
            val typed = box.text.toString()
            if (typed.isEmpty() || box.tag == typed) {
                val value = ports.singleOrNull()?.toString().orEmpty()
                box.tag = value
                if (value != typed) box.setText(value)
            } else box.tag = null
            if (ports.size > 1) ports.forEach { number ->
                button(labels.getString(if (pairing) R.string.adb_choose_pair else R.string.adb_choose_connect,number),
                    false,group) { box.tag = null; box.setText(number.toString()) }
            }
        }
        port(connect,false)
        port(pair,true)
    }

    private fun showProgress(progress: Progress) {
        if (!running) return
        if (stageLabel == null) {
            screen(Page.RUNNING)
            stageLabel = text(R.string.adb_pairing,true)
            bar = ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                add(this)
            }
            button(R.string.adb_cancel) { finish() }
        }
        val stage = progress.stage
        bar?.isIndeterminate = stage != Stage.TRANSFER
        if (stage == Stage.TRANSFER) {
            bar?.progress = (100 * progress.sent / progress.total).toInt()
            stageLabel?.text = labels.getString(R.string.adb_bytes,progress.sent,progress.total)
        } else stageLabel?.text = label(when (stage) {
            Stage.PAIR -> R.string.adb_pairing
            Stage.CONNECT -> R.string.adb_connecting
            Stage.VERIFY_WATCH -> R.string.adb_watch
            Stage.VERIFY_PACKAGE -> R.string.adb_verify_apk
            Stage.INSTALL -> R.string.adb_installing
            Stage.GRANT -> R.string.adb_grant
            Stage.CHECK -> R.string.adb_check
            else -> R.string.adb_done
        })
    }

    private fun chooseAction(state: WatchState) {
        if (!running) return
        screen(Page.RUNNING)
        text(R.string.adb_choose_action,true)
        installed?.let { text(R.string.adb_updated) }
        if (state.installed == null) text(R.string.adb_missing)
        else {
            text(R.string.adb_version).text = labels.getString(R.string.adb_version,state.installed,state.available)
            if (state.installed > state.available) text(R.string.adb_newer)
            text(if (state.granted) R.string.adb_done else R.string.adb_not_granted)
        }
        state.actions().forEachIndexed { index,op ->
            button(when(op) {
                Operation.INSTALL -> R.string.adb_install
                Operation.UPDATE -> R.string.adb_update
                Operation.GRANT -> R.string.adb_start
            },index == 0) {
                if (actions.offer(op)) showProgress(Progress(Stage.VERIFY_PACKAGE))
            }
        }
        button(if (installed == null) R.string.adb_cancel else R.string.adb_close) { finish() }
    }

    private fun start(ip: String, p: Int, c: Int, pin: String) {
        if (running) return
        running = true
        screen(Page.RUNNING)
        showProgress(Progress(Stage.PAIR))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        main.postDelayed({
            if (running) {
                result(R.string.adb_timed_out,true)
            }
        },if (watch) 45000L else 240000L)
        worker = thread(name="WearDNS activation") {
            var current = Stage.PAIR
            val bridge = object : SetupUi {
                override fun progress(value: Progress) {
                    if (!running) throw InterruptedException()
                    current = value.stage
                    main.post { showProgress(value) }
                }
                override fun installed(action: Operation) { main.post { installed = action } }
                override fun choose(state: WatchState): Operation {
                    if (!running) throw InterruptedException()
                    main.post { chooseAction(state) }
                    return actions.poll(120,TimeUnit.SECONDS) ?: throw SetupFailure(Problem.TIMEOUT)
                }
            }
            try {
                val outcome = activate(applicationContext,ip,p,c,pin,bridge)
                main.post { if (running) result(R.string.adb_done,newer=outcome.newer) }
            } catch (_: LinkageError) {
                main.post { if (running) result(R.string.adb_unsupported,true) }
            } catch (e: Exception) {
                val id = when {
                    e is SocketTimeoutException -> R.string.adb_timed_out
                    e is SetupFailure -> when(e.problem) {
                        Problem.SPACE -> R.string.adb_space
                        Problem.PACKAGE -> R.string.adb_package_error
                        Problem.SIGNATURE -> R.string.adb_signature_error
                        Problem.DENIED -> R.string.adb_grant_error
                        Problem.WATCH -> R.string.adb_watch_error
                        Problem.INSTALL -> R.string.adb_install_error
                        Problem.TIMEOUT -> R.string.adb_timed_out
                    }
                    else -> when(current) {
                        Stage.PAIR -> R.string.adb_pair_error
                        Stage.CONNECT -> R.string.adb_connect_error
                        Stage.VERIFY_WATCH -> R.string.adb_watch_error
                        Stage.VERIFY_PACKAGE -> R.string.adb_package_error
                        Stage.TRANSFER, Stage.INSTALL -> R.string.adb_install_error
                        else -> R.string.adb_grant_error
                    }
                }
                main.post { if (running) result(id,true) }
            }
        }
    }

    private fun result(id: Int, failure: Boolean = false, newer: Boolean = false) {
        if (isFinishing || isDestroyed) return
        running = false
        worker?.interrupt()
        worker = null
        main.removeCallbacksAndMessages(null)
        screen(Page.RESULT)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        installed?.let { text(if (it == Operation.INSTALL) R.string.adb_installed else R.string.adb_updated,true) }
        if (newer) text(R.string.adb_newer)
        text(id,true)
        if (failure) {
            if (watch) text(R.string.adb_fallback)
            else button(R.string.adb_retry,true) {
                setResult(RESULT_FIRST_USER,Intent().putExtra("address",lastIp)
                    .putExtra("connect",lastConnect).putExtra("pair",lastPair))
                finish()
            }
        } else text(R.string.adb_cleanup)
        button(R.string.adb_close,true) { finish() }
        main.postDelayed({ finish() },60000L)
    }

    @Deprecated("Supports API 30")
    override fun onBackPressed() {
        when {
            page == Page.FIELDS && !watch -> { rememberFields(); scanPage() }
            page == Page.SCAN -> intro()
            else -> finish()
        }
    }

    override fun onResume() {
        super.onResume()
        if (page == Page.SCAN || page == Page.FIELDS) startScan()
    }

    override fun onStop() {
        stopScan()
        super.onStop()
    }

    override fun onDestroy() {
        running = false
        worker?.interrupt()
        stopScan()
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
        if (android.app.Application.getProcessName() == "$packageName:activation") {
            File(cacheDir,"weardns-check.apk").delete()
            // Discard the library TLS identity before any retry and interrupt outstanding sockets.
            Process.killProcess(Process.myPid())
        }
    }
}
