package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.OrbState
import com.example.ui.theme.GlassBorderPink
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassBorderViolet
import com.example.ui.theme.GlassFillDark
import com.example.ui.theme.GlassFillStrong
import com.example.ui.theme.SonicElectricViolet
import com.example.ui.theme.SonicHotPink
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicObsidian
import com.example.ui.theme.SonicSuccess
import com.example.ui.theme.SonicTextMuted
import com.example.ui.theme.SonicTextPrimary
import com.example.ui.theme.SonicTextSecondary
import com.example.ui.theme.SonicVibrantPurple

enum class SonicTab(
    val label: String,
    val labelHi: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CHAT("Sonic", "सोनिक", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_chat"),
    MEMORY("Memory", "मेमोरी", Icons.Filled.Psychology, Icons.Outlined.Psychology, "nav_memory"),
    SECURITY("Security", "सुरक्षा", Icons.Filled.Shield, Icons.Outlined.Shield, "nav_security"),
    SETTINGS("Profile", "प्रोफ़ाइल", Icons.Filled.Person, Icons.Outlined.Person, "nav_settings"),
}

@Composable
fun CosmicBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SonicObsidian),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_cosmic_bg_1797661976325),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.62f,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x6606040A),
                            Color(0x4416072B),
                            Color(0xB806040A),
                        )
                    )
                )
        )
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    borderBrush: Brush = Brush.linearGradient(
        colors = listOf(GlassBorderPink, GlassBorderViolet, GlassBorderSubtle)
    ),
    fillColor: Color = GlassFillDark,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        fillColor,
                        Color(0x8810071E),
                    )
                )
            )
            .border(width = borderWidth, brush = borderBrush, shape = shape),
        content = content,
    )
}

@Composable
fun NeonPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingContent: (@Composable () -> Unit)? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = SonicTextPrimary,
            disabledContainerColor = Color(0x442A1845),
            disabledContentColor = SonicTextMuted,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                if (enabled) {
                    Brush.horizontalGradient(
                        colors = listOf(SonicNeonPink, SonicElectricViolet)
                    )
                } else {
                    Brush.horizontalGradient(
                        colors = listOf(Color(0x553B1E4F), Color(0x5529153D))
                    )
                }
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        SonicHotPink.copy(alpha = if (enabled) 0.9f else 0.25f),
                        SonicLavenderGlow.copy(alpha = if (enabled) 0.7f else 0.2f),
                    )
                ),
                shape = RoundedCornerShape(28.dp),
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
fun LanguageCyclePill(
    language: AppLanguage,
    onCycle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onCycle,
        shape = RoundedCornerShape(20.dp),
        color = GlassFillStrong,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                colors = listOf(GlassBorderPink, GlassBorderViolet)
            ),
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("language_toggle_pill"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(SonicNeonPink)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = language.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                color = SonicLavenderGlow,
            )
        }
    }
}

@Composable
fun OrbStatusPill(
    state: OrbState,
    language: AppLanguage,
    modifier: Modifier = Modifier,
) {
    val isHindi = language == AppLanguage.HI
    val (label, dotColor) = when (state) {
        OrbState.IDLE -> (if (isHindi) "तैयार" else "ONLINE") to SonicSuccess
        OrbState.LISTENING -> (if (isHindi) "सुन रहा हूँ..." else "LISTENING") to SonicNeonPink
        OrbState.THINKING -> (if (isHindi) "सोच रहा हूँ..." else "THINKING") to SonicVibrantPurple
        OrbState.SPEAKING -> (if (isHindi) "बोल रहा हूँ..." else "SPEAKING") to SonicLavenderGlow
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x66170C2B))
            .border(1.dp, GlassBorderSubtle, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SonicTextSecondary,
        )
    }
}

@Composable
fun GlassBottomNavBar(
    selectedTab: SonicTab,
    language: AppLanguage,
    onSelectTab: (SonicTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassCard(
            shape = RoundedCornerShape(30.dp),
            fillColor = Color(0xCC120822),
            borderBrush = Brush.horizontalGradient(
                colors = listOf(GlassBorderPink, GlassBorderViolet, GlassBorderPink.copy(alpha = 0.35f))
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SonicTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val label = if (language == AppLanguage.HI) tab.labelHi else tab.label
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(22.dp))
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    SonicNeonPink.copy(alpha = 0.28f),
                                                    SonicElectricViolet.copy(alpha = 0.28f),
                                                )
                                            )
                                        )
                                        .border(
                                            1.dp,
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    SonicNeonPink.copy(alpha = 0.65f),
                                                    SonicLavenderGlow.copy(alpha = 0.45f),
                                                )
                                            ),
                                            RoundedCornerShape(22.dp),
                                        )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 8.dp)
                            .testTag(tab.testTag),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = label,
                                tint = if (isSelected) SonicLavenderGlow else SonicTextMuted,
                                modifier = Modifier.size(21.dp),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (isSelected) SonicTextPrimary else SonicTextMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlassNavRail(
    selectedTab: SonicTab,
    language: AppLanguage,
    onSelectTab: (SonicTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        shape = RoundedCornerShape(28.dp),
        fillColor = Color(0xCC120822),
        modifier = modifier
            .padding(start = 12.dp, top = 16.dp, bottom = 16.dp)
            .width(84.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 20.dp, horizontal = 8.dp),
        ) {
            SonicTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                val label = if (language == AppLanguage.HI) tab.labelHi else tab.label
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .then(
                            if (isSelected) {
                                Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                SonicNeonPink.copy(alpha = 0.28f),
                                                SonicElectricViolet.copy(alpha = 0.28f),
                                            )
                                        )
                                    )
                                    .border(1.dp, GlassBorderPink, RoundedCornerShape(18.dp))
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 10.dp)
                        .testTag(tab.testTag),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = label,
                            tint = if (isSelected) SonicLavenderGlow else SonicTextMuted,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) SonicTextPrimary else SonicTextMuted,
                        )
                    }
                }
            }
        }
    }
}
