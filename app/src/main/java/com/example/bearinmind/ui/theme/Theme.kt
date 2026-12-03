package com.example.bearinmind.ui.theme

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** Wallpaper colours (Material You) arrived in Android 12. */
val supportsDynamicColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** The wallpaper or Bear In Mind scheme. Settings also uses this to preview each option's swatches. */
@SuppressLint("NewApi")
fun bearColorScheme(dynamic: Boolean, dark: Boolean, context: Context): ColorScheme = when {
    dynamic && supportsDynamicColor -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    dark -> BearDarkColors
    else -> BearLightColors
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BearInMindTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Wallpaper colours. False (or Android 11 and older) shows the Bear In Mind palette.
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialExpressiveTheme(
        colorScheme = bearColorScheme(dynamicColor, darkTheme, LocalContext.current),
        motionScheme = MotionScheme.expressive(),
        shapes = Shapes,
        typography = Typography,
        content = content,
    )
}
