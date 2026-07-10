package org.torproject.vpn.ui.composable

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import org.torproject.vpn.R
import org.torproject.vpn.ui.preview.ThemePreviewProvider
import org.torproject.vpn.ui.theme.appIconSizeMDPI
import org.torproject.vpn.utils.getIconForPackage

/**
 * Composable to display details about an app which is not powered by Tor
 * @see TorListItem
 */
@Composable
fun AppListItem(
    modifier: Modifier = Modifier,
    appName: String,
    packageName: String,
    onClick: () -> Unit = {},
    isRoutingEnabled: Boolean = true,
    onRoutingToggled: (enabled: Boolean) -> Unit = {}
) {
    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        onClick = onClick,
        content = {
            Text(
                text = appName,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingContent = {
            Image(
                modifier = Modifier
                    .requiredSize(appIconSizeMDPI)
                    .clip(CircleShape),
                bitmap = getIconForPackage(packageName = packageName),
                contentDescription = null
            )
        },
        trailingContent =  {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(
                    space = dimensionResource(R.dimen.default_padding)
                )
            ) {
                if (isRoutingEnabled) {
                    Icon(
                        painter = painterResource(R.drawable.circuit),
                        contentDescription = null
                    )
                }
                VerticalDivider()
                Switch(
                    checked = isRoutingEnabled,
                    onCheckedChange = { onRoutingToggled(!isRoutingEnabled) }
                )
            }
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AppListItemPreview() {
    AppListItem(
        appName = "Tor VPN",
        packageName = "org.torproject.vpn",
    )
}
