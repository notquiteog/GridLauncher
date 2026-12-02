package tgo1014.gridlauncher.ui.composables

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tgo1014.gridlauncher.live.WeatherPlace
import tgo1014.gridlauncher.live.WeatherTiles

/**
 * The wide weather tile: now on the left, the next three days down the right. Falls back to the
 * ordinary two-line tile content until there is a forecast to lay out.
 */
@Composable
fun WeatherTile(weather: tgo1014.gridlauncher.live.Weather, ink: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${weather.temperature}°", color = ink, fontSize = 40.sp, lineHeight = 42.sp, fontWeight = FontWeight.Light, maxLines = 1)
            Text(weather.condition, color = ink, fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(weather.place.name, color = ink.copy(alpha = .8f), fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            weather.days.drop(1).take(3).forEach { day ->
                Row {
                    Text(WeatherTiles.weekday(day.date), color = ink.copy(alpha = .8f), fontSize = 12.sp, modifier = Modifier.width(34.dp), maxLines = 1)
                    Text("${day.high}°", color = ink, fontSize = 12.sp, modifier = Modifier.width(30.dp), maxLines = 1)
                    Text("${day.low}°", color = ink.copy(alpha = .7f), fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

/**
 * What a tap on the weather tile opens: the forecast for the chosen place, or the place picker when
 * none has been chosen yet. The picker searches as you type, a moment after you stop.
 */
@Composable
fun WeatherSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val weather by WeatherTiles.weather.collectAsState()
    var place by remember { mutableStateOf(WeatherTiles.place(context)) }
    var choosing by remember { mutableStateOf(place == null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<WeatherPlace>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { WeatherTiles.refresh(context) }
    LaunchedEffect(query) {
        searched = false
        if (query.trim().length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(350)
        results = WeatherTiles.search(query)
        searched = true
    }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(if (choosing) "Choose a place" else place?.label.orEmpty()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (choosing) {
                    OutlinedTextField(query, { query = it.take(80) }, label = { Text("Town or city") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = {}),
                        modifier = Modifier.fillMaxWidth())
                    results.forEach { found ->
                        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                            place = found; choosing = false
                            scope.launch { WeatherTiles.choose(context, found) }
                        }.padding(vertical = 6.dp)) {
                            Text(found.name, fontSize = 18.sp)
                            if (found.region.isNotBlank()) Text(found.region, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (searched && results.isEmpty()) Text("No place found. Check the spelling, or your connection.", style = MaterialTheme.typography.bodySmall)
                    Text("The forecast comes from Open-Meteo. Only the coordinates of the place you pick are sent; the launcher does not use your location.",
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    val now = weather?.takeIf { it.place == place }
                    if (now == null) Text("Updating…") else {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${now.temperature}°", fontSize = 64.sp, fontWeight = FontWeight.Light, lineHeight = 64.sp)
                            Text(now.condition, fontSize = 18.sp, modifier = Modifier.padding(start = 12.dp, bottom = 12.dp))
                        }
                        now.days.forEachIndexed { index, day ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Text(if (index == 0) "Today" else WeatherTiles.weekday(day.date), modifier = Modifier.width(72.dp))
                                Text(WeatherTiles.describe(day.code), modifier = Modifier.weight(1f))
                                Text("${day.high}° / ${day.low}°")
                            }
                        }
                        Text("Open-Meteo · updated ${android.text.format.DateUtils.getRelativeTimeSpanString(now.fetched)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = { if (!choosing) TextButton(onClick = { choosing = true; query = "" }) { Text("Change place") } },
    )
}
