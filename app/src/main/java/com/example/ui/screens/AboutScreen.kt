package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassCard
import com.example.ui.theme.EmeraldGlow

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Acerca de",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(18.dp))
            // Layered radial halo behind MY HOME brand emblem
            Box(
                modifier = Modifier.size(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(EmeraldGlow.copy(alpha = 0.28f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(EmeraldGlow.copy(alpha = 0.25f), EmeraldGlow.copy(alpha = 0.08f))
                            )
                        )
                        .border(1.5.dp, EmeraldGlow.copy(alpha = 0.75f), RoundedCornerShape(28.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = "MY HOME",
                        tint = EmeraldGlow,
                        modifier = Modifier.size(54.dp)
                    )
                }
            }

            Text(
                text = "MY HOME",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 32.sp,
                    letterSpacing = 1.sp
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Control inteligente",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = CircleShape,
                color = EmeraldGlow.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.55f))
            ) {
                Text(
                    text = "v1.0.0 • DTU WBS1-V001",
                    color = EmeraldGlow,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Monitorea y controla tu sistema híbrido de energía solar con flujo animado, escáner LAN/QR, reportes PDF/CSV, widget y alertas push.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        item {
            Spacer(modifier = Modifier.height(22.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                borderColor = EmeraldGlow.copy(alpha = 0.35f)
            ) {
                AboutFeatureRow("Energía solar y flujo animado en vivo")
                Spacer(modifier = Modifier.height(12.dp))
                AboutFeatureRow("Batería inteligente con alertas push")
                Spacer(modifier = Modifier.height(12.dp))
                AboutFeatureRow("Escáner LAN, QR y Modbus FC 0x06")
                Spacer(modifier = Modifier.height(12.dp))
                AboutFeatureRow("Reportes PDF/CSV y cálculo de CO₂")
                Spacer(modifier = Modifier.height(12.dp))
                AboutFeatureRow("Widget para la pantalla de inicio")
            }
        }

        item {
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Estoy monitoreando mi sistema solar híbrido con la app MY HOME."
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Compartir MY HOME"))
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Compartir app", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AboutFeatureRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldGlow, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
