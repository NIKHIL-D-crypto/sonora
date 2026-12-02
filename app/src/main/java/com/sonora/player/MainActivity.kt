package com.sonora.player

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : AppCompatActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private lateinit var titleView: TextView
    private lateinit var list: LinearLayout
    private lateinit var statusView: TextView
    private val selected = mutableListOf<Pair<Uri, String>>()

    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        uris.forEach { uri ->
            runCatching { contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = displayName(uri)
            if (selected.none { it.first == uri }) selected += uri to name
        }
        renderTracks()
        val items = selected.map { (uri, name) ->
            MediaItem.Builder().setUri(uri).setMediaMetadata(MediaMetadata.Builder().setTitle(name).setArtist("Local audio").build()).build()
        }
        controller?.apply {
            setMediaItems(items)
            prepare()
            play()
        }
        setStatus("${selected.size} track(s) added · playback can continue in the background")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7, 7, 13)
        window.navigationBarColor = android.graphics.Color.rgb(7, 7, 13)
        buildScreen()
        askNotificationPermission()
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync().also { future ->
            future.addListener({
                runCatching { controller = future.get(); updateNowPlaying() }
                    .onFailure { setStatus("Could not connect to playback service: ${it.message}") }
            }, ContextCompat.getMainExecutor(this))
        }
    }

    override fun onStop() {
        controller = null
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        super.onStop()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(20))
            setBackgroundColor(android.graphics.Color.rgb(7, 7, 13))
        }
        val brand = text("SONORA", 25f, true).apply { letterSpacing = .25f }
        root.addView(brand)
        root.addView(text("Your music. Offline.", 14f, false, "#9FA1B4"))
        root.addView(button("Add music", true) { picker.launch(arrayOf("audio/*")) }, marginTop = 22)
        titleView = text("Nothing playing", 18f, true).apply { setPadding(0, dp(22), 0, dp(4)) }
        root.addView(titleView)
        statusView = text("Choose audio files stored on your device.", 13f, false, "#9FA1B4")
        root.addView(statusView)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        controls.addView(button("Previous", false) { controller?.seekToPreviousMediaItem() })
        controls.addView(button("Play / Pause", true) { controller?.let { if (it.isPlaying) it.pause() else it.play() } })
        controls.addView(button("Next", false) { controller?.seekToNextMediaItem() })
        root.addView(controls, LinearLayout.LayoutParams(-1, dp(64)))
        root.addView(text("Library", 19f, true).apply { setPadding(0, dp(16), 0, dp(8)) })
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(text("Playback runs in Android’s media service. Use the notification or lock-screen controls when the app is in the background.", 12f, false, "#9FA1B4").apply { setPadding(0, dp(12), 0, 0) })
        setContentView(root)
    }

    private fun renderTracks() {
        list.removeAllViews()
        selected.forEachIndexed { index, entry ->
            val row = Button(this).apply {
                text = "${index + 1}.  ${entry.second}"
                isAllCaps = false
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setTextColor(android.graphics.Color.WHITE)
                setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.rgb(31, 31, 45)))
                setOnClickListener { controller?.seekTo(index, 0); controller?.play() }
            }
            list.addView(row, LinearLayout.LayoutParams(-1, dp(54)).apply { bottomMargin = dp(6) })
        }
    }

    private fun updateNowPlaying() {
        val name = controller?.currentMediaItem?.mediaMetadata?.title
        if (name != null) titleView.text = name
        controller?.addListener(object : androidx.media3.common.Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                titleView.text = mediaItem?.mediaMetadata?.title ?: "Nothing playing"
                setStatus(if (controller?.isPlaying == true) "Playing" else "Ready")
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { setStatus(if (isPlaying) "Playing · background playback enabled" else "Paused") }
        })
    }

    private fun displayName(uri: Uri): String {
        var name = uri.lastPathSegment ?: "Audio track"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) name = c.getString(0) ?: name
        }
        return name.substringAfterLast('/')
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 55)
        }
    }

    private fun setStatus(message: String) { if (::statusView.isInitialized) statusView.text = message }
    private fun text(value: String, size: Float, bold: Boolean, color: String = "#F4F4F9") = TextView(this).apply {
        text = value; textSize = size; setTextColor(android.graphics.Color.parseColor(color))
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }
    private fun button(label: String, primary: Boolean, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setOnClickListener { action() }
        setTextColor(android.graphics.Color.WHITE)
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(if (primary) android.graphics.Color.rgb(105, 91, 183) else android.graphics.Color.rgb(40, 40, 54)))
    }
    private fun LinearLayout.addView(view: android.view.View, marginTop: Int = 0) {
        addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = marginTop })
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
