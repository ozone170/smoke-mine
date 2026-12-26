package com.ozone170.smokemine.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ozone170.smokemine.data.DriveDirection
import com.ozone170.smokemine.ui.theme.MineColors

@Composable
fun DriveDPad(
    isFrontBlocked: Boolean,
    isRearBlocked: Boolean,
    collisionGuardEnabled: Boolean,
    swapLeftRight: Boolean,
    invertForwardBack: Boolean,
    onDriveDown: (DriveDirection) -> Unit,
    onDriveRelease: () -> Unit,
    onStopClick: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentRelease by rememberUpdatedState(onDriveRelease)

    // Ensure focus/lifecycle loss always stops motors immediately
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                currentRelease()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val forwardDimBlocked = collisionGuardEnabled && isFrontBlocked
        val rearDimBlocked = collisionGuardEnabled && isRearBlocked

        HoldDirectionTile(
            label = if (forwardDimBlocked) "BLOCKED" else "▲ FWD",
            icon = Icons.Rounded.KeyboardArrowUp,
            direction = DriveDirection.FORWARD,
            isGuardBlocked = forwardDimBlocked,
            onDriveDown = onDriveDown,
            onDriveRelease = onDriveRelease,
            modifier = Modifier
                .width(120.dp)
                .height(78.dp)
        )

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HoldDirectionTile(
                label = "◀ LEFT",
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                direction = DriveDirection.LEFT,
                isGuardBlocked = false,
                onDriveDown = onDriveDown,
                onDriveRelease = onDriveRelease,
                modifier = Modifier
                    .width(96.dp)
                    .height(78.dp)
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MineColors.HazardRed.copy(alpha = 0.22f),
                border = BorderStroke(1.5.dp, MineColors.HazardRed),
                modifier = Modifier
                    .width(92.dp)
                    .height(78.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onStopClick)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Stop",
                        tint = MineColors.HazardRed,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "STOP",
                        color = MineColors.HazardRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            HoldDirectionTile(
                label = "RIGHT ▶",
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                direction = DriveDirection.RIGHT,
                isGuardBlocked = false,
                onDriveDown = onDriveDown,
                onDriveRelease = onDriveRelease,
                modifier = Modifier
                    .width(96.dp)
                    .height(78.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        HoldDirectionTile(
            label = if (rearDimBlocked) "BLOCKED" else "▼ BACK",
            icon = Icons.Rounded.KeyboardArrowDown,
            direction = DriveDirection.BACKWARD,
            isGuardBlocked = rearDimBlocked,
            onDriveDown = onDriveDown,
            onDriveRelease = onDriveRelease,
            modifier = Modifier
                .width(120.dp)
                .height(78.dp)
        )

        if (swapLeftRight || invertForwardBack) {
            Spacer(Modifier.height(6.dp))
            val tags = buildList {
                if (swapLeftRight) add("Swap L/R Active")
                if (invertForwardBack) add("Invert F/B Active")
            }.joinToString(" • ")
            Text(
                text = tags,
                color = MineColors.WarnAmber,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun HoldDirectionTile(
    label: String,
    icon: ImageVector,
    direction: DriveDirection,
    isGuardBlocked: Boolean,
    onDriveDown: (DriveDirection) -> Unit,
    onDriveRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val currentDown by rememberUpdatedState(onDriveDown)
    val currentRelease by rememberUpdatedState(onDriveRelease)

    val bgColor = when {
        pressed -> MineColors.AccentCyan.copy(alpha = 0.24f)
        isGuardBlocked -> MineColors.WarnAmber.copy(alpha = 0.12f)
        else -> MineColors.SurfaceElevated
    }
    val borderColor = when {
        pressed -> MineColors.AccentCyan
        isGuardBlocked -> MineColors.WarnAmber
        else -> MineColors.BorderSubtle
    }
    val contentColor = when {
        pressed -> MineColors.AccentCyan
        isGuardBlocked -> MineColors.WarnAmber
        else -> MineColors.TextPrimary
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .alpha(if (isGuardBlocked && !pressed) 0.72f else 1f)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                width = if (pressed || isGuardBlocked) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .pointerInput(direction) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    currentDown(direction)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        pressed = false
                        currentRelease()
                    }
                }
            }
            .padding(6.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = label,
                color = contentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
