package com.example.codedrill

import android.app.NotificationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

/** true = ask Android to "pin" the screen so Home/Recents are disabled until you finish. */
const val LOCK_SCREEN = true

class QuizActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        getSystemService(NotificationManager::class.java).cancel(Scheduler.NOTIF_ID)

        val next = TopicStore.next(this)
        if (next == null) { finish(); return }
        if (LOCK_SCREEN) runCatching { startLockTask() }

        setContent {
            MaterialTheme {
                QuizScreen(next.first, next.second) {
                    runCatching { stopLockTask() }
                    finish()
                }
            }
        }
    }
}

@Composable
fun QuizScreen(topic: Topic, q: Question, onDone: () -> Unit) {
    BackHandler(true) { }                       // back button does nothing
    val ctx = LocalContext.current
    var answer by rememberSaveable { mutableStateOf("") }
    var revealed by rememberSaveable { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.systemBarsPadding().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("${topic.topic}  •  ${topic.language}", style = MaterialTheme.typography.labelLarge)
            Text(q.question, style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = answer,
                onValueChange = { if (!revealed) answer = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 8,
                label = { Text("Your code") },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None, autoCorrect = false
                )
            )

            if (!revealed) {
                Button(
                    onClick = { revealed = true },
                    enabled = answer.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Submit & check") }
            } else {
                Text("Model answer", style = MaterialTheme.typography.titleSmall)
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        q.answer, modifier = Modifier.padding(12.dp),
                        style = TextStyle(fontFamily = FontFamily.Monospace)
                    )
                }
                Text("How did you do?")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        TopicStore.record(ctx, topic.topic, q.id, answer, true); onDone()
                    }, modifier = Modifier.weight(1f)) { Text("I got it") }
                    OutlinedButton(onClick = {
                        TopicStore.record(ctx, topic.topic, q.id, answer, false); onDone()
                    }, modifier = Modifier.weight(1f)) { Text("Missed it") }
                }
            }
        }
    }
}
