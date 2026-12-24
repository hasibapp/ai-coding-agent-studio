package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Obsidian IDE — Dark palette
val ObsidianCanvas = Color(0xFF0B0E14)
val ObsidianSurface = Color(0xFF121721)
val ObsidianSurfaceHigh = Color(0xFF181F2C)
val ObsidianSurfaceHighest = Color(0xFF20293A)
val ObsidianOutline = Color(0xFF2A3548)
val ObsidianOutlineVariant = Color(0xFF1E2736)

val CyanPrimary = Color(0xFF2DD4BF)
val CyanOnPrimary = Color(0xFF042622)
val CyanContainer = Color(0xFF0F3D38)
val CyanOnContainer = Color(0xFF99F6E4)

val IndigoSecondary = Color(0xFF818CF8)
val IndigoOnSecondary = Color(0xFF161844)
val IndigoContainer = Color(0xFF23275E)
val IndigoOnContainer = Color(0xFFC7D2FE)

val AmberTertiary = Color(0xFFFBBF24)
val AmberOnTertiary = Color(0xFF2D1E00)
val AmberContainer = Color(0xFF3E2C08)
val AmberOnContainer = Color(0xFFFDE68A)

val DarkOnBackground = Color(0xFFE6EDF5)
val DarkOnSurface = Color(0xFFE6EDF5)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)

// Paper Light palette
val PaperCanvas = Color(0xFFF6F8FB)
val PaperSurface = Color(0xFFFFFFFF)
val PaperSurfaceHigh = Color(0xFFEDF2F7)
val PaperSurfaceHighest = Color(0xFFE2E8F0)
val PaperOutline = Color(0xFFCBD5E1)
val PaperOutlineVariant = Color(0xFFE2E8F0)

val DeepTealPrimary = Color(0xFF0F766E)
val DeepTealContainer = Color(0xFFCCFBF1)
val DeepTealOnContainer = Color(0xFF0B3B36)

val RoyalIndigoSecondary = Color(0xFF4F46E5)
val RoyalIndigoContainer = Color(0xFFE0E7FF)
val RoyalIndigoOnContainer = Color(0xFF1E1B4B)

val RichAmberTertiary = Color(0xFFB45309)
val RichAmberContainer = Color(0xFFFEF3C7)
val RichAmberOnContainer = Color(0xFF451A03)

val LightOnBackground = Color(0xFF0F172A)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF475569)

// Semantic status / diff / syntax colors
val StatusSuccessDark = Color(0xFF34D399)
val StatusSuccessLight = Color(0xFF059669)
val StatusErrorDark = Color(0xFFF87171)
val StatusErrorLight = Color(0xFFDC2626)
val StatusWarningDark = Color(0xFFFBBF24)
val StatusWarningLight = Color(0xFFD97706)

val DiffAddedBgDark = Color(0x2834D399)
val DiffRemovedBgDark = Color(0x28F87171)
val DiffAddedBgLight = Color(0x22059669)
val DiffRemovedBgLight = Color(0x22DC2626)

// Syntax Highlighting — Obsidian Dark
data class SyntaxColors(
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val type: Color,
    val annotation: Color,
    val function: Color,
    val plain: Color,
    val lineNumber: Color,
    val editorBg: Color,
    val gutterBg: Color,
    val diffAddedBg: Color,
    val diffRemovedBg: Color,
    val diffAddedText: Color,
    val diffRemovedText: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
)

val ObsidianSyntaxColors = SyntaxColors(
    keyword = Color(0xFFC084FC),
    string = Color(0xFF6EE7B7),
    comment = Color(0xFF64748B),
    number = Color(0xFFFBBF24),
    type = Color(0xFF38BDF8),
    annotation = Color(0xFFFB923C),
    function = Color(0xFF2DD4BF),
    plain = Color(0xFFE2E8F0),
    lineNumber = Color(0xFF475569),
    editorBg = Color(0xFF0D1117),
    gutterBg = Color(0xFF10151F),
    diffAddedBg = DiffAddedBgDark,
    diffRemovedBg = DiffRemovedBgDark,
    diffAddedText = Color(0xFF6EE7B7),
    diffRemovedText = Color(0xFFFCA5A5),
    success = StatusSuccessDark,
    warning = StatusWarningDark,
    error = StatusErrorDark,
)

val DraculaSyntaxColors = ObsidianSyntaxColors.copy(
    keyword = Color(0xFFFF79C6),
    string = Color(0xFFF1FA8C),
    comment = Color(0xFF6272A4),
    number = Color(0xFFBD93F9),
    type = Color(0xFF8BE9FD),
    annotation = Color(0xFFFFB86C),
    function = Color(0xFF50FA7B),
    plain = Color(0xFFF8F8F2),
    editorBg = Color(0xFF14151E),
    gutterBg = Color(0xFF191B26),
)

val PaperSyntaxColors = SyntaxColors(
    keyword = Color(0xFF7C3AED),
    string = Color(0xFF047857),
    comment = Color(0xFF94A3B8),
    number = Color(0xFFB45309),
    type = Color(0xFF0369A1),
    annotation = Color(0xFFC2410C),
    function = Color(0xFF0F766E),
    plain = Color(0xFF1E293B),
    lineNumber = Color(0xFF94A3B8),
    editorBg = Color(0xFFF8FAFC),
    gutterBg = Color(0xFFF1F5F9),
    diffAddedBg = DiffAddedBgLight,
    diffRemovedBg = DiffRemovedBgLight,
    diffAddedText = Color(0xFF047857),
    diffRemovedText = Color(0xFFB91C1C),
    success = StatusSuccessLight,
    warning = StatusWarningLight,
    error = StatusErrorLight,
)
