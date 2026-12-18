package me.kavishdevar.librepods.presentation.components.apple

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.R as Assets
import me.kavishdevar.librepods.core.devices.*

internal fun Set<Battery>.reading(component: BatteryComponent) =
    filter { it.component == component && it.level in 0..100 }.maxByOrNull { it.timestamp }

internal fun Set<Battery>.pairedReading(): Battery? {
    val buds = listOfNotNull(reading(BatteryComponent.LEFT), reading(BatteryComponent.RIGHT))
    return buds.filterNot { it.status == BatteryStatus.DISCONNECTED }.ifEmpty { buds }.minByOrNull { it.level }
}

@Composable
internal fun ChargeGauge(battery: Battery?, text: Color = MaterialTheme.colorScheme.onSurface) {
    val level = battery?.level
    val fill by animateFloatAsState((level ?: 0) / 100f, MaterialTheme.motionScheme.defaultSpatialSpec())
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp, 15.dp).border(1.dp, text, RoundedCornerShape(4.dp)).padding(2.dp)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(
                    if ((level ?: 0) <= 15) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)
                ))
            }
            Spacer(Modifier.padding(start = 1.dp).size(2.dp, 7.dp).background(text, RoundedCornerShape(1.dp)))
        }
        Text(level?.let { "$it%" } ?: "—", color = text, style = MaterialTheme.typography.titleMedium)
    }
}

private fun budImages(image: Int): Pair<Int, Int>? = when (image) {
    Assets.drawable.img_airpods_1_buds -> Assets.drawable.img_airpods_1_left to Assets.drawable.img_airpods_1_right
    Assets.drawable.img_airpods_2_buds -> Assets.drawable.img_airpods_2_left to Assets.drawable.img_airpods_2_right
    Assets.drawable.img_airpods_3_buds -> Assets.drawable.img_airpods_3_left to Assets.drawable.img_airpods_3_right
    Assets.drawable.img_airpods_4_anc_buds -> Assets.drawable.img_airpods_4_anc_left to Assets.drawable.img_airpods_4_anc_right
    Assets.drawable.img_airpods_4_buds -> Assets.drawable.img_airpods_4_left to Assets.drawable.img_airpods_4_right
    Assets.drawable.img_airpods_5_buds -> Assets.drawable.img_airpods_5_left to Assets.drawable.img_airpods_5_right
    Assets.drawable.img_airpods_5_wireless_buds -> Assets.drawable.img_airpods_5_wireless_left to Assets.drawable.img_airpods_5_wireless_right
    Assets.drawable.img_airpods_pro_1_buds -> Assets.drawable.img_airpods_pro_1_left to Assets.drawable.img_airpods_pro_1_right
    Assets.drawable.img_airpods_pro_2_buds -> Assets.drawable.img_airpods_pro_2_left to Assets.drawable.img_airpods_pro_2_right
    Assets.drawable.img_airpods_pro_3_buds -> Assets.drawable.img_airpods_pro_3_left to Assets.drawable.img_airpods_pro_3_right
    else -> null
}

@Composable
fun DeviceBattery(primaryImageRes: Int, caseImageRes: Int?, readings: Set<Battery>, paired: Boolean = false, text: Color = MaterialTheme.colorScheme.onSurface, previewCase: (() -> Unit)? = null) {
    val images = budImages(primaryImageRes)
    val animation = remember { Animatable(0.86f) }
    val entrance = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(Unit) { animation.animateTo(1f, entrance) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        @Composable
        fun RowScope.part(image: Int, label: String, reading: Battery?) {
            val modifier = if (image == caseImageRes && previewCase != null) {
                Modifier.clickable(onClickLabel = stringResource(R.string.lp_case_preview), onClick = previewCase)
            } else Modifier
            Column(Modifier.weight(1f).then(modifier), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(image), label, Modifier.fillMaxWidth().height(100.dp)
                    .scale(animation.value))
                Spacer(Modifier.height(14.dp))
                ChargeGauge(reading, text)
            }
        }
        if (images != null && !paired) {
            part(images.first, stringResource(R.string.left), readings.reading(BatteryComponent.LEFT))
            part(images.second, stringResource(R.string.right), readings.reading(BatteryComponent.RIGHT))
        } else {
            part(primaryImageRes, stringResource(R.string.buds), readings.reading(BatteryComponent.HEADSET) ?: readings.pairedReading())
        }
        caseImageRes?.let { part(it, stringResource(R.string.case_alt), readings.reading(BatteryComponent.CASE)) }
    }
}
