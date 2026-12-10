package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

/** Tasdiqlangan belgi (ustoz va markaz nomi yonida). */
@Composable
fun VerifiedBadge(size: Dp = 16.dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.verified_badge),
        contentDescription = "Tasdiqlangan",
        modifier = modifier.size(size)
    )
}
