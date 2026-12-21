package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.model.WeaponId
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalSlateBorder
import com.example.ui.theme.TacticalSteel
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TacticalWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArmorySheet(
    selectedWeapon: WeaponId,
    onSelectWeapon: (WeaponId) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TacticalCarbon,
        contentColor = TacticalWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("ARMORY LOADOUT", style = MaterialTheme.typography.headlineMedium, color = TacticalWhite)
                    Text("Pick your primary weapon & magazine loadout", style = MaterialTheme.typography.bodyMedium, color = TacticalMuted)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_armory_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close Armory", tint = TacticalMuted)
                }
            }

            // Selected weapon hero showcase
            Surface(
                color = TacticalObsidian,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TacticalCrimson.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(selectedWeapon.category, style = MaterialTheme.typography.labelSmall, color = TacticalCrimson)
                            Text(selectedWeapon.displayName, style = MaterialTheme.typography.headlineMedium, color = TacticalWhite)
                        }
                        Surface(
                            color = TacticalSteel,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${selectedWeapon.magSize} / ${selectedWeapon.startReserve}",
                                style = MaterialTheme.typography.labelLarge,
                                color = TacticalAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Image(
                        painter = painterResource(id = selectedWeapon.drawableRes),
                        contentDescription = selectedWeapon.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(selectedWeapon.description, style = MaterialTheme.typography.bodyMedium, color = TacticalMuted)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Telemetry pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpecChip(label = "CAL", value = selectedWeapon.caliber, modifier = Modifier.weight(1f))
                        SpecChip(label = "MODE", value = if (selectedWeapon.isAutomatic) "AUTO" else "SEMI", modifier = Modifier.weight(1f))
                        SpecChip(label = "ZOOM", value = "${selectedWeapon.adsZoom}×", modifier = Modifier.weight(1f))
                        SpecChip(label = "RLD", value = "${selectedWeapon.reloadMs / 1000f}s", modifier = Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    StatBar("FIRE RATE", selectedWeapon.fireRateRating / 100f, TacticalCrimson)
                    Spacer(modifier = Modifier.height(6.dp))
                    StatBar("CONTROL", selectedWeapon.controlRating / 100f, TacticalTeal)
                    Spacer(modifier = Modifier.height(6.dp))
                    StatBar("HANDLING", selectedWeapon.mobilityRating / 100f, TacticalAmber)
                }
            }

            // Weapon selector cards
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(WeaponId.entries) { weapon ->
                    val isSelected = weapon == selectedWeapon
                    Surface(
                        color = if (isSelected) TacticalCrimson.copy(alpha = 0.16f) else TacticalSteel,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .width(142.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) TacticalCrimson else TacticalSlateBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectWeapon(weapon) }
                            .testTag("armory_weapon_${weapon.code.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(weapon.code, style = MaterialTheme.typography.labelLarge, color = TacticalWhite)
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = "Equipped",
                                        tint = TacticalCrimson,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Image(
                                painter = painterResource(id = weapon.drawableRes),
                                contentDescription = weapon.displayName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            )
                            Text(
                                text = "MAG ${weapon.magSize}  •  ${if (weapon.isAutomatic) "AUTO" else "SEMI"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalMuted
                            )
                        }
                    }
                }
            }

            // Damage zone legend
            Surface(
                color = TacticalSteel,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ZoneLegend("HEAD", "-60", TacticalCrimson)
                    ZoneLegend("UPPER", "-20", TacticalAmber)
                    ZoneLegend("CHEST", "-15", TacticalWhite)
                    ZoneLegend("UNDER", "-10", TacticalTeal)
                }
            }
        }
    }
}

@Composable
private fun SpecChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(TacticalSteel, RoundedCornerShape(6.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
        Text(value, style = MaterialTheme.typography.labelMedium, color = TacticalWhite)
    }
}

@Composable
private fun StatBar(label: String, fraction: Float, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TacticalMuted,
            modifier = Modifier.width(74.dp)
        )
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = color,
            trackColor = TacticalSteel,
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun ZoneLegend(label: String, dmg: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(dmg, style = MaterialTheme.typography.labelLarge, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
    }
}
