package com.emmy.dayplanner

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        window.statusBarColor = Color.parseColor("#121318")
        window.navigationBarColor = Color.parseColor("#121318")

        web = findViewById(R.id.web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true      // lets the page keep its tasks (localStorage)
        web.settings.allowFileAccess = true
        web.setBackgroundColor(Color.parseColor("#121318"))
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(Bridge(), "AndroidAlarms")
        web.loadUrl("file:///android_asset/index.html")

        askForPermissions()

        // Back button goes back inside the page first, then leaves the app
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript(
                    "(window.plannerBack ? window.plannerBack() : false)"
                ) { handled ->
                    if (handled != "true") {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    private fun askForPermissions() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1
            )
        }
        // Exact alarms need a switch in Settings on Android 12 and newer
        if (Build.VERSION.SDK_INT >= 31) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                try {
                    startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:$packageName")
                        )
                    )
                } catch (e: Exception) { }
            }
        }
    }

    // Tapping an alarm notification brings the app forward
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    // The page calls AndroidAlarms.setAlarms(json) whenever its tasks change
    inner class Bridge {
        @JavascriptInterface
        fun setAlarms(json: String) {
            AlarmScheduler.replaceAll(applicationContext, json)
        }

        // The page sends the open tasks that have deadlines for the home-screen widget
        @JavascriptInterface
        fun setWidgetTasks(json: String) {
            WidgetStore.saveTasks(applicationContext, json)
        }

        @JavascriptInterface
        fun setWidgetEnabled(on: Boolean) {
            WidgetStore.setEnabled(applicationContext, on)
        }

        // Asks Android to place the widget on the home screen (Android 8 and newer)
        @JavascriptInterface
        fun requestPinWidget(): Boolean {
            val mgr = android.appwidget.AppWidgetManager.getInstance(applicationContext)
            return if (mgr.isRequestPinAppWidgetSupported) {
                mgr.requestPinAppWidget(
                    android.content.ComponentName(applicationContext, DeadlineWidget::class.java),
                    null, null
                )
            } else false
        }
    }
}
