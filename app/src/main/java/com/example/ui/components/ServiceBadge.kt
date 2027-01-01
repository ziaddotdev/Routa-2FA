package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BadgeTonesDark
import com.example.ui.theme.BadgeTonesLight
import com.example.ui.theme.LocalIsDarkTheme

/**
 * Pure vector/monogram service badge. Zero raster assets or third-party logos.
 */
@Composable
fun ServiceBadge(
    issuer: String,
    accentIndex: Int,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val isDark = LocalIsDarkTheme.current
    val tones = if (isDark) BadgeTonesDark else BadgeTonesLight
    val (bgColor, fgColor) = tones[kotlin.math.abs(accentIndex) % tones.size]
    val vectorIcon = mapIssuerToVectorIcon(issuer)

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        if (vectorIcon != null) {
            Icon(
                imageVector = vectorIcon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(size * 0.52f)
            )
        } else {
            val initials = issuer.trim()
                .split(" ", "-", "_", ".")
                .filter { it.isNotEmpty() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifEmpty { "R" }
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = fgColor
            )
        }
    }
}

private fun mapIssuerToVectorIcon(issuer: String): ImageVector? {
    val key = issuer.lowercase()
    return when {
        key.contains("bank") || key.contains("pay") || key.contains("stripe") ||
            key.contains("wise") || key.contains("coin") || key.contains("finance") ->
            Icons.Outlined.AccountBalance
        key.contains("mail") || key.contains("proton") || key.contains("gmail") ||
            key.contains("outlook") || key.contains("fastmail") || key.contains("yahoo") ->
            Icons.Outlined.Mail
        key.contains("git") || key.contains("npm") || key.contains("docker") ||
            key.contains("dev") || key.contains("bitbucket") || key.contains("code") ->
            Icons.Outlined.Code
        key.contains("aws") || key.contains("cloud") || key.contains("azure") ||
            key.contains("dropbox") || key.contains("drive") || key.contains("vercel") ->
            Icons.Outlined.Cloud
        key.contains("discord") || key.contains("slack") || key.contains("telegram") ||
            key.contains("reddit") || key.contains("signal") || key.contains("whatsapp") ->
            Icons.Outlined.Forum
        key.contains("amazon") || key.contains("shop") || key.contains("ebay") ||
            key.contains("apple") || key.contains("steam") ->
            Icons.Outlined.ShoppingBag
        key.contains("okta") || key.contains("bitwarden") || key.contains("1password") ||
            key.contains("auth") || key.contains("vault") || key.contains("security") ->
            Icons.Outlined.Security
        key.contains("work") || key.contains("microsoft") || key.contains("atlassian") ||
            key.contains("jira") || key.contains("notion") ->
            Icons.Outlined.WorkOutline
        key.contains("ssh") || key.contains("key") || key.contains("vpn") ->
            Icons.Outlined.Key
        else -> null
    }
}
