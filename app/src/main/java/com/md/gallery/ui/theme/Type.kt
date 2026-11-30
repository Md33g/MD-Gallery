package com.md.gallery.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// TODO: drop Inter/Space Grotesk .ttf files into res/font and swap this family.
private val Family = FontFamily.Default

val MDTypography = Typography(
    headlineMedium = TextStyle(Family, FontWeight.SemiBold, 28.sp, 34.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(Family, FontWeight.SemiBold, 22.sp, 28.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(Family, FontWeight.Medium, 16.sp, 22.sp),
    bodyLarge = TextStyle(Family, FontWeight.Normal, 16.sp, 24.sp),
    bodyMedium = TextStyle(Family, FontWeight.Normal, 14.sp, 20.sp),
    labelLarge = TextStyle(Family, FontWeight.Medium, 14.sp, 20.sp),
    labelMedium = TextStyle(Family, FontWeight.Medium, 14.sp, 16.sp),
)
