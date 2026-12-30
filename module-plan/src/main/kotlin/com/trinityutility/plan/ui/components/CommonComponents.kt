package com.trinityutility.plan.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trinityutility.core.ui.loadImageBitmapResource
import com.trinityutility.plan.pdf.PdfFitReport
import com.trinityutility.plan.ui.theme.ErrorCrimson
import com.trinityutility.plan.ui.theme.ErrorCrimsonContainer
import com.trinityutility.plan.ui.theme.SuccessGreen
import com.trinityutility.plan.ui.theme.SuccessGreenContainer
import com.trinityutility.plan.ui.theme.WarningAmber
import com.trinityutility.plan.ui.theme.WarningAmberContainer

@Composable
fun ParishCrossEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val logo = androidx.compose.runtime.remember { loadImageBitmapResource("images/ic_parish_logo_fg.png") }
    if (logo != null) {
        Image(
            bitmap = logo,
            contentDescription = "Znak parafii",
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    } else {
        androidx.compose.foundation.layout.Spacer(modifier = modifier.size(size))
    }
}

@Composable
fun A4FitBadge(
    fitReport: PdfFitReport,
    modifier: Modifier = Modifier
) {
    val (bgColor, fgColor, icon, label) = when {
        !fitReport.fitsWithinMaxPages -> Quadruple(
            ErrorCrimsonContainer,
            ErrorCrimson,
            Icons.Default.Warning,
            "A4: ${fitReport.pageCount}/4 (przekroczono)"
        )
        fitReport.usedCompactScale -> Quadruple(
            WarningAmberContainer,
            WarningAmber,
            Icons.Default.Description,
            "A4: ${fitReport.pageCount}/4 (kompakt)"
        )
        else -> Quadruple(
            SuccessGreenContainer,
            SuccessGreen,
            Icons.Default.CheckCircle,
            "A4: ${fitReport.pageCount}/4 str."
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fgColor
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
