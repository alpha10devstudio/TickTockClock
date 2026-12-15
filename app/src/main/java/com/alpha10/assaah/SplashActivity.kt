package com.alpha10.assaah

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.alpha10.assaah.data.DhikrCatalogRepository

class SplashActivity : AppCompatActivity() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var navigated = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val startedAt = System.currentTimeMillis()
        Thread {
            try {
                DhikrCatalogRepository.ensureLoaded(applicationContext)
            } catch (_: Exception) {
            }
            val elapsed = System.currentTimeMillis() - startedAt
            val remainingDelay = (550L - elapsed).coerceAtLeast(0L)
            mainHandler.postDelayed({ navigateToMain() }, remainingDelay)
        }.start()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun navigateToMain() {
        if (navigated || isFinishing || isDestroyed) return
        navigated = true
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
