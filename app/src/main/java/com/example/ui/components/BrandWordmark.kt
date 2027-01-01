package com.example.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import com.example.R
import com.example.ui.theme.BrandWordmarkStyle
import com.example.ui.theme.RoutaTheme

/**
 * Pure text-only Routa brand wordmark logo (no graphic emblem, icon, or raster image).
 */
@Composable
fun RoutaWordmark(
    modifier: Modifier = Modifier,
    style: TextStyle = BrandWordmarkStyle
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = stringResource(R.string.brand_wordmark),
                style = style,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = ".",
                style = style,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RoutaWordmarkPreview() {
    RoutaTheme {
        RoutaWordmark()
    }
}
