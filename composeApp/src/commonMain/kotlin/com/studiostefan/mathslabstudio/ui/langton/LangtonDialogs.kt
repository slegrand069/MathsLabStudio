package com.studiostefan.mathslabstudio.ui.langton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.studiostefan.mathslabstudio.langton.Direction
import com.studiostefan.mathslabstudio.langton.DisplayMode
import com.studiostefan.mathslabstudio.langton.LangtonConfigCodec
import com.studiostefan.mathslabstudio.langton.LangtonController
import com.studiostefan.mathslabstudio.langton.LangtonControls
import com.studiostefan.mathslabstudio.langton.LangtonPresets
import com.studiostefan.mathslabstudio.langton.LangtonStatistics
import com.studiostefan.mathslabstudio.langton.LibraryItem
import com.studiostefan.mathslabstudio.langton.MAX_MICE
import com.studiostefan.mathslabstudio.langton.MouseStatistics
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.x
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.y

@Composable
internal fun LangtonDialog(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.fillMaxWidth(.94f).heightIn(max = maxHeight * .89f),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = onClose) { Text("Fermer") }
                    }
                    content()
                }
            }
        }
    }
}

@Composable
internal fun MiceDialog(
    stats: LangtonStatistics,
    display: DisplayMode,
    controller: LangtonController,
    onClose: () -> Unit,
    onPlace: (Long?) -> Unit,
) {
    val active = stats.mice.filter { it.active }
    LangtonDialog("Souris actives (${active.size}/$MAX_MICE)", onClose) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { onPlace(null) }, enabled = active.size < MAX_MICE) { Text("Ajouter sur la grille") }
            TextButton(onClick = { controller.placeRandom() }, enabled = active.size < MAX_MICE) { Text("Ajouter au hasard") }
        }
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(active, key = { it.id }) { mouse ->
                MouseEditor(mouse, display, active.size > 1, controller, onPlace)
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun MouseEditor(
    mouse: MouseStatistics,
    display: DisplayMode,
    canDelete: Boolean,
    controller: LangtonController,
    onPlace: (Long?) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.padding(vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val color = if (display == DisplayMode.COLOR) mouse.color.asColor() else MaterialTheme.colorScheme.onSurface
            Text(mouse.direction.label, Modifier.padding(end = 8.dp), color = if (color == Color.Black) MaterialTheme.colorScheme.onSurface else color)
            Text("Souris ${mouse.id} · (${x(mouse.cell)}, ${y(mouse.cell)})", Modifier.weight(1f))
            TextButton(onClick = { menu = true }) { Text("Options") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Placer sur la grille") }, onClick = {
                    menu = false
                    onPlace(mouse.id)
                })
                DropdownMenuItem(text = { Text("Replacer au hasard") }, onClick = {
                    menu = false
                    controller.placeRandom(mouse.id)
                })
                DropdownMenuItem(text = { Text("Supprimer la souris") }, enabled = canDelete, onClick = {
                    menu = false
                    controller.remove(mouse.id)
                })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (direction in Direction.entries) {
                FilterChip(mouse.direction == direction, onClick = { controller.orient(mouse.id, direction) },
                    label = { Text(direction.name) })
            }
        }
    }
}

@Composable
internal fun ConfigurationsDialog(
    controls: LangtonControls,
    controller: LangtonController,
    onClose: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
) {
    var personal by remember { mutableStateOf(false) }
    var random by remember { mutableStateOf(false) }
    var save by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<LibraryItem?>(null) }
    var deleting by remember { mutableStateOf<LibraryItem?>(null) }
    LangtonDialog("Configurations", onClose) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!personal, { personal = false }, label = { Text("Prédéfinies") })
            FilterChip(personal, { personal = true }, label = { Text("Personnelles") })
        }
        LazyColumn(Modifier.weight(1f, fill = false)) {
            if (personal) {
                item {
                    TextButton(onClick = { save = true }) { Text("Enregistrer la configuration initiale") }
                }
                item {
                    TextButton(onClick = onImport) { Text("Importer des configurations") }
                }
                item {
                    TextButton(onClick = onExport, enabled = controls.library.isNotEmpty()) { Text("Exporter mes configurations") }
                    HorizontalDivider()
                }
                if (controls.library.isEmpty()) item {
                    Text("Aucune configuration personnelle", Modifier.padding(vertical = 12.dp))
                }
                items(controls.library, key = { it.name }) { item ->
                    PersonalConfigRow(item, controller, onClose, { renaming = item }, { deleting = item })
                    HorizontalDivider()
                }
            } else {
                item {
                    TextButton(onClick = { random = true }) { Text("Remplissage aléatoire…") }
                    HorizontalDivider()
                }
                items(LangtonPresets.all, key = { it.name }) { config ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                            Text(config.name)
                            val summary = if (config == LangtonPresets.classic) "Grille blanche · 1 souris"
                                else "${config.mice.size} souris · ${config.cells.size} cases actives"
                            Text(summary, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { controller.load(config); onClose() }) { Text("Charger") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    if (random) RandomDialog(onClose = { random = false }) { width, height, density, seed, mice ->
        controller.loadRandom(width, height, density, seed, mice)
        onClose()
    }
    if (save) ConfigurationNameDialog("Enregistrer la configuration initiale", controls.initialName, true, { save = false }) { name, description ->
        controller.saveInitial(name, description)
        save = false
    }
    renaming?.let { item ->
        ConfigurationNameDialog("Renommer la configuration", item.name, false, { renaming = null }) { name, _ ->
            controller.rename(item.name, name)
            renaming = null
        }
    }
    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Supprimer « ${item.name} » ?") },
            confirmButton = { TextButton(onClick = { controller.delete(item.name); deleting = null }) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun PersonalConfigRow(
    item: LibraryItem,
    controller: LangtonController,
    onLoad: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleSmall)
            if (item.favorite) Text("Favorite", style = MaterialTheme.typography.labelSmall)
            if (item.description.isNotBlank()) Text(item.description, style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = { controller.loadPersonal(item.name); onLoad() }) { Text("Charger") }
        Column {
            TextButton(onClick = { menu = true }) { Text("Options") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Renommer") }, onClick = { menu = false; onRename() })
                DropdownMenuItem(text = { Text("Dupliquer") }, onClick = { menu = false; controller.duplicate(item.name) })
                DropdownMenuItem(text = { Text(if (item.favorite) "Retirer des favorites" else "Marquer comme favorite") },
                    onClick = { menu = false; controller.toggleFavorite(item.name) })
                DropdownMenuItem(text = { Text("Supprimer") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun ConfigurationNameDialog(
    title: String,
    initialName: String,
    showDescription: Boolean,
    onClose: () -> Unit,
    save: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(LangtonConfigCodec.MAX_NAME) }, label = { Text("Nom") }, singleLine = true)
                if (showDescription) OutlinedTextField(description, { description = it.take(LangtonConfigCodec.MAX_DESCRIPTION) },
                    label = { Text("Description facultative") }, maxLines = 4)
            }
        },
        confirmButton = {
            Button(onClick = { save(name, description) }, enabled = name.isNotBlank()) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Annuler") } },
    )
}

@Composable
private fun RandomDialog(onClose: () -> Unit, generate: (Int, Int, Int, Long?, Int) -> Unit) {
    var width by remember { mutableStateOf("40") }
    var height by remember { mutableStateOf("40") }
    var density by remember { mutableStateOf("30") }
    var mice by remember { mutableStateOf("1") }
    var seed by remember { mutableStateOf("") }
    val w = width.toIntOrNull()?.takeIf { it in 1..256 }
    val h = height.toIntOrNull()?.takeIf { it in 1..256 }
    val d = density.toIntOrNull()?.takeIf { it in 0..100 }
    val n = mice.toIntOrNull()?.takeIf { it in 1..MAX_MICE }
    val s = seed.trim().toLongOrNull()
    LangtonDialog("Remplissage aléatoire", onClose) {
        LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("La zone rectangulaire est centrée sur l’origine.")
            }
            item { NumberInput("Largeur (1–256)", width, { width = it }, w == null) }
            item { NumberInput("Hauteur (1–256)", height, { height = it }, h == null) }
            item { NumberInput("Densité (0–100 %)", density, { density = it }, d == null) }
            item { NumberInput("Souris (1–10)", mice, { mice = it }, n == null) }
            item { NumberInput("Graine facultative", seed, { seed = it }, seed.isNotBlank() && s == null, KeyboardType.Text) }
        }
        Button(onClick = {
            if (w != null && h != null && d != null && n != null) generate(w, h, d, s, n)
        }, enabled = w != null && h != null && d != null && n != null && (seed.isBlank() || s != null),
            modifier = Modifier.align(Alignment.End).padding(top = 8.dp)) { Text("Générer") }
    }
}

@Composable
private fun NumberInput(
    label: String,
    value: String,
    change: (String) -> Unit,
    invalid: Boolean,
    keyboardType: KeyboardType = KeyboardType.Number,
) {
    OutlinedTextField(value, change, modifier = Modifier.fillMaxWidth(), singleLine = true, isError = invalid,
        label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = keyboardType))
}
