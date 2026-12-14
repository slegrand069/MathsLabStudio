package com.studiostefan.mathslabstudio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.studiostefan.mathslabstudio.core.favorites.FavoriteRepository
import com.studiostefan.mathslabstudio.core.preferences.PreferencesRepository
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import com.studiostefan.mathslabstudio.langton.LangtonController
import com.studiostefan.mathslabstudio.ui.langton.LangtonScreen

@Composable
fun MathsLabApp(
    viewModel: AppNavigationViewModel = remember { AppNavigationViewModel() },
    favorites: FavoriteRepository,
    preferences: PreferencesRepository<LifePreferences>,
    langton: LangtonController,
    importLangton: () -> Unit,
    exportLangton: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    when (state.currentDestination) {
        AppDestination.Home -> HomeScreen(
            onLife = { viewModel.onAction(AppNavigationAction.OpenLife) },
            onLangton = { viewModel.onAction(AppNavigationAction.OpenLangton) },
            onSettings = { viewModel.onAction(AppNavigationAction.OpenSettings) },
        )
        AppDestination.Life -> LifeScreen(favorites, preferences) {
            viewModel.onAction(AppNavigationAction.Back)
        }
        AppDestination.Langton -> LangtonScreen(
            langton, onBack = { viewModel.onAction(AppNavigationAction.Back) },
            onImport = importLangton, onExport = exportLangton,
        )
        AppDestination.Settings -> PlaceholderScreen("Paramètres") {
            viewModel.onAction(AppNavigationAction.Back)
        }
    }
}

@Composable
private fun HomeScreen(onLife: () -> Unit, onLangton: () -> Unit, onSettings: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(42.dp))
                LineIcon(kind = 2, modifier = Modifier.size(72.dp))
                Spacer(Modifier.height(16.dp))
                Text("MathsLabStudio", color = MaterialTheme.colorScheme.onBackground, fontSize = 27.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Text("Laboratoire de mathématiques", color = MaterialTheme.colorScheme.secondary, fontSize = 14.sp)
            }
            Column(Modifier.padding(vertical = 12.dp)) {
                MenuEntry(title = "Jeu de la vie", iconKind = 0, onClick = onLife)
                Spacer(Modifier.height(12.dp))
                MenuEntry(title = "Souris de Langton", iconKind = 3, onClick = onLangton)
                Spacer(Modifier.height(12.dp))
                MenuEntry(title = "Paramètres", iconKind = 1, onClick = onSettings)
            }
            Text("V1.0.0", color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MenuEntry(title: String, iconKind: Int, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(72.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
            LineIcon(kind = iconKind, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text("›", color = MaterialTheme.colorScheme.primary, fontSize = 28.sp, fontWeight = FontWeight.Light)
        }
    }
}

@Composable
private fun LineIcon(kind: Int, modifier: Modifier = Modifier) {
    val mint = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
        if (kind == 0) {
            val cell = size.minDimension / 4.5f
            val points = listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1, 2 to 1, 3 to 1, 1 to 2, 2 to 2, 3 to 3)
            points.forEach { (x, y) ->
                drawRoundRect(mint, Offset(x * cell + cell * .35f, y * cell + cell * .35f), androidx.compose.ui.geometry.Size(cell * .62f, cell * .62f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(cell * .16f))
            }
        } else if (kind == 1) {
            val center = Offset(size.width * .5f, size.height * .5f)
            val outerRadius = size.minDimension * .31f
            val innerRadius = size.minDimension * .13f
            drawCircle(mint, radius = outerRadius, center = center, style = stroke)
            drawCircle(mint, radius = innerRadius, center = center, style = stroke)
            repeat(8) { index ->
                val angle = index * (Math.PI / 4.0)
                val start = Offset(center.x + cos(angle).toFloat() * innerRadius * 1.45f, center.y + sin(angle).toFloat() * innerRadius * 1.45f)
                val end = Offset(center.x + cos(angle).toFloat() * size.minDimension * .44f, center.y + sin(angle).toFloat() * size.minDimension * .44f)
                drawLine(mint, start, end, strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
        } else if (kind == 3) {
            val start = Offset(size.width * .20f, size.height * .77f)
            val elbow = Offset(size.width * .48f, start.y)
            val tip = Offset(elbow.x, size.height * .15f)
            drawLine(mint, start, elbow, stroke.width, StrokeCap.Round)
            drawLine(mint, elbow, tip, stroke.width, StrokeCap.Round)
            drawLine(mint, tip, Offset(size.width * .27f, size.height * .38f), stroke.width, StrokeCap.Round)
            drawLine(mint, tip, Offset(size.width * .69f, size.height * .38f), stroke.width, StrokeCap.Round)
        } else {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * .29f
            repeat(3) { index ->
                rotate(degrees = index * 60f, pivot = center) {
                    drawOval(
                        color = mint,
                        topLeft = Offset(center.x - radius, center.y - radius * .43f),
                        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * .86f),
                        style = stroke,
                    )
                }
            }
            drawCircle(mint, radius = size.minDimension * .055f, center = center)
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
    ) {
        Box(modifier = Modifier.size(48.dp).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            Text("‹", color = MaterialTheme.colorScheme.primary, fontSize = 32.sp)
        }
        Spacer(Modifier.height(28.dp))
        Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 28.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(12.dp))
        Text("Écran provisoire", color = MaterialTheme.colorScheme.secondary, fontSize = 15.sp)
    }
}
