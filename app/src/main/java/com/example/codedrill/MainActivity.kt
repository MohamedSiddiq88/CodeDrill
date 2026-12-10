package com.example.codedrill

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Scheduler.scheduleAll(this)

        // first run: load the bundled sample topics from assets/
        if (TopicStore.list(this).isEmpty()) {
            assets.list("")?.filter { it.endsWith(".json") }?.forEach {
                runCatching { TopicStore.import(this, assets.open(it).bufferedReader().readText()) }
            }
        }
        setContent { MaterialTheme { Home() } }
    }
}

@Composable
fun Home() {
    val ctx = LocalContext.current
    var topics by remember { mutableStateOf(TopicStore.list(ctx)) }
    var exporting by remember { mutableStateOf<Topic?>(null) }
    fun refresh() { topics = TopicStore.list(ctx) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            runCatching {
                TopicStore.import(ctx, ctx.contentResolver.openInputStream(it)!!.bufferedReader().readText())
            }
            refresh()
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val t = exporting
        if (uri != null && t != null)
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(TopicStore.toJson(t).toByteArray()) }
    }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(Modifier.systemBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("CodeDrill", style = MaterialTheme.typography.headlineMedium)
        Text("Popups at " + Scheduler.TIMES.joinToString { "%02d:%02d".format(it.first, it.second) })

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { importer.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Import topic") }
            OutlinedButton(onClick = { ctx.startActivity(Intent(ctx, QuizActivity::class.java)) }) { Text("Test popup") }
        }
        OutlinedButton(onClick = {
            if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= 34 &&
                !ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + ctx.packageName))
                )
            }
        }) { Text("Grant popup permissions") }

        HorizontalDivider()
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(topics) { t ->
                val tried = t.questions.count { it.history.isNotEmpty() }
                val good = t.questions.count { it.history.lastOrNull()?.correct == true }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(t.topic, style = MaterialTheme.typography.titleMedium)
                        Text("${t.questions.size} questions • $tried tried • $good last-correct")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { exporting = t; exporter.launch(t.topic.replace(" ", "_") + ".json") }) { Text("Export") }
                            TextButton(onClick = { TopicStore.delete(ctx, t); refresh() }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }
}
