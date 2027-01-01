package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ChargeParameters
import com.example.ui.MainUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.SegmentedEmeraldTabs

@Composable
fun ChargeParamsScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onSave: (ChargeParameters) -> Unit,
    modifier: Modifier = Modifier
) {
    val init = uiState.chargeParameters
    var maxCurrent by remember(init) { mutableStateOf(init.maxChargeCurrentA.toString()) }
    var bulkV by remember(init) { mutableStateOf(init.bulkVoltageV.toString()) }
    var floatV by remember(init) { mutableStateOf(init.floatVoltageV.toString()) }
    var cutoffV by remember(init) { mutableStateOf(init.lowCutoffVoltageV.toString()) }
    var freq by remember(init) { mutableStateOf(init.gridFrequencyHz) }
    var tariff by remember(init) { mutableStateOf(init.energyTariffPerKwh.toString()) }
    var currency by remember(init) { mutableStateOf(init.currencySymbol) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Parámetros de carga",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Banco de baterías", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = maxCurrent,
                    onValueChange = { maxCurrent = it.filter(Char::isDigit) },
                    label = { Text("Corriente máxima de carga (A)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = bulkV,
                        onValueChange = { bulkV = it },
                        label = { Text("Bulk (V)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = floatV,
                        onValueChange = { floatV = it },
                        label = { Text("Flotación (V)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = cutoffV,
                    onValueChange = { cutoffV = it },
                    label = { Text("Voltaje de corte bajo (V)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text("Frecuencia de red", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                SegmentedEmeraldTabs(
                    items = listOf(50, 60),
                    selected = freq,
                    labelProvider = { "$it Hz" },
                    onSelect = { freq = it }
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Tarifa para ahorro estimado", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tariff,
                        onValueChange = { tariff = it },
                        label = { Text("Costo por kWh") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.take(3) },
                        label = { Text("Moneda") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    onSave(
                        ChargeParameters(
                            maxChargeCurrentA = maxCurrent.toIntOrNull() ?: init.maxChargeCurrentA,
                            bulkVoltageV = bulkV.toFloatOrNull() ?: init.bulkVoltageV,
                            floatVoltageV = floatV.toFloatOrNull() ?: init.floatVoltageV,
                            lowCutoffVoltageV = cutoffV.toFloatOrNull() ?: init.lowCutoffVoltageV,
                            gridFrequencyHz = freq,
                            energyTariffPerKwh = tariff.toFloatOrNull() ?: init.energyTariffPerKwh,
                            currencySymbol = currency.trim().ifEmpty { "$" }
                        )
                    )
                    onBack()
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Guardar parámetros", fontWeight = FontWeight.Bold)
            }
        }
    }
}
