package ru.wear.dns.helper

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import ru.wear.activation.PairActivity

// The wizard lives in :activation. Start retries in a fresh process, with no retained pairing code.
@Suppress("DEPRECATION")
class MainActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) wizard(null)
    }

    private fun wizard(previous: Intent?) {
        val intent = Intent(this, PairActivity::class.java)
        for (field in listOf("address","connect","pair")) {
            previous?.getStringExtra(field)?.let { intent.putExtra(field,it) }
        }
        startActivityForResult(intent,1)
    }

    @Deprecated("Supports API 30")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == 1 && resultCode == RESULT_FIRST_USER) {
            main.postDelayed({ if (!isFinishing && !isDestroyed) wizard(data) },400L)
        } else finish()
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
