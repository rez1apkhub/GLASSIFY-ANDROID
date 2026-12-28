package com.example.wallpaperapp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import android.view.WindowManager
import android.util.DisplayMetrics
import android.os.Build
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneStep(
    repo: PhoneRepository,
    selected: Phone?,
    onSelect: (Phone) -> Unit,
    onNext: () -> Unit
) {
    val context=LocalContext.current
    var phones by remember { mutableStateOf(repo.all()) }
    val brands = remember(phones) { phones.map { it.brand }.distinct() }
    var brand by remember { mutableStateOf(selected?.brand ?: brands.first()) }
    var query by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }

    val models = phones.filter { it.brand == brand && it.model.contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Select the exact display resolution")
        Button(onClick={
            val wm=context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val m=DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(m)
            val w=minOf(m.widthPixels,m.heightPixels);val h=maxOf(m.widthPixels,m.heightPixels)
            if(w>0&&h>0) onSelect(Phone(Build.MANUFACTURER,Build.MODEL,w,h,true))
        },modifier=Modifier.fillMaxWidth()){ Text("Use this device") }
        Text("Brand")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            items(brands) { b ->
                FilterChip(
                    selected = b == brand,
                    onClick = { brand = b },
                    label = { Text(b) }
                )
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Model khujun") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(Modifier.weight(1f)) {
            items(models) { p ->
                ListItem(
                    headlineContent = { Text(p.model) },
                    supportingContent = { Text("${p.width} × ${p.height} px") },
                    trailingContent = {
                        if (p == selected) Icon(Icons.Filled.Check, contentDescription = "Selected")
                    },
                    modifier = Modifier.clickable { onSelect(p) }
                )
            }
            item {
                TextButton(onClick = { showAdd = true }) {
                    Text("Model list-e nei? Manually add korun")
                }
            }
        }

        if (selected != null) {
            Text(
                "Selected: ${selected.label} (${selected.width} × ${selected.height})",
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        Button(onClick = onNext, enabled = selected != null, modifier = Modifier.fillMaxWidth()) {
            Text("Next")
        }
    }

    if (showAdd) {
        AddPhoneDialog(
            defaultBrand = brand,
            onDismiss = { showAdd = false },
            onAdd = { p ->
                repo.addCustom(p)
                phones = repo.all()
                brand = p.brand
                onSelect(p)
                showAdd = false
            }
        )
    }
}

@Composable
private fun AddPhoneDialog(
    defaultBrand: String,
    onDismiss: () -> Unit,
    onAdd: (Phone) -> Unit
) {
    var brand by remember { mutableStateOf(defaultBrand) }
    var model by remember { mutableStateOf("") }
    var width by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }

    val w = width.toIntOrNull()
    val h = height.toIntOrNull()
    val valid = brand.isNotBlank() && model.isNotBlank() &&
        w != null && h != null && w in 240..4320 && h in 240..4320 && w.toLong() * h.toLong() <= 9000000L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Phone manually add korun") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(brand, { brand = it }, label = { Text("Brand") }, singleLine = true)
                OutlinedTextField(model, { model = it }, label = { Text("Model") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        width, { width = it.filter(Char::isDigit) },
                        label = { Text("Width px") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        height, { height = it.filter(Char::isDigit) },
                        label = { Text("Height px") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val a = w!!
                    val b = h!!
                    // Shobsomoy portrait rakhi
                    onAdd(Phone(brand.trim(), model.trim(), minOf(a, b), maxOf(a, b), custom = true))
                }
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
