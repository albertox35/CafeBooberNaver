package com.cafeboober.naver.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SearchPanel(
    results: List<SearchResult>,
    showCategories: Boolean,
    busy: Boolean,
    onSearch: (String) -> Unit,
    onCategory: (QuickCategory) -> Unit,
    onPick: (SearchResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember { mutableStateOf("") }
    Column(modifier.background(Color(0xF0101418)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                textStyle = TextStyle(fontSize = 24.sp, color = Color.White),
                placeholder = { Text("Lugar o lat,lon", fontSize = 22.sp) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(text) }),
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { onSearch(text) }, modifier = Modifier.heightIn(min = 64.dp)) { Text(if (busy) "…" else "Buscar", fontSize = 22.sp) }
        }
        if (showCategories) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(QuickCategory.entries) { c ->
                    Button(onClick = { onCategory(c) }, modifier = Modifier.heightIn(min = 56.dp)) { Text(c.label, fontSize = 20.sp) }
                }
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(results) { r ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(r) }.background(Color(0xFF1E262C)).padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(r.name, fontSize = 24.sp, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(distance(r.distanceM), fontSize = 22.sp, color = Color(0xFF80DEEA))
                }
            }
        }
    }
}

private fun distance(m: Double) = if (m >= 1000) "%.1f km".format(m / 1000) else "${m.toInt()} m"
