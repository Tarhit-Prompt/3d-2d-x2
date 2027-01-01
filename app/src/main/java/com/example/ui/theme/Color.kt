package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Exact TZ Photo Editor Dark Theme Tokens (from ThemeManager.kt)
val BgMain = Color(0xFF121212)            // workspaceBg
val BgViewport = Color(0xFF121212)        // workspaceBg
val BgHeader = Color(0xFF1E1E1E)          // headerBg / panelBg / sheetBg / cardBg
val DividerColor = Color(0xFF37363B)      // dividerColor / borderColor / seekTrackColor

// 3D Space
val SpaceBg = Color(0xFF121212)
val SpaceBgTop = Color(0xFF141416)        // statusBarBg
val SpaceBgBottom = Color(0xFF18181B)     // tabsBarBg
val SpaceVignetteStart = Color(0x00000000)
val SpaceVignetteEnd = Color(0x33000000)

// Text
val TextTitle = Color(0xFFF2F2F4)         // textPrimary
val TextMuted = Color(0xFF9A9AA2)         // textSecondary

// Grid & Axis
val GridLine = Color(0xFF2B2E34)          // selectedStripBubble
val AxisRed = Color(0xFFFF4D4F)           // dangerColor
val AxisGreen = Color(0xFF4ADE80)
val AxisBlue = Color(0xFF4E8CFF)          // accentBlue / tabActiveColor

// Icons
val IconDefault = Color(0xFFB0B0B8)       // iconInactive
val IconActive = Color(0xFFFFFFFF)        // iconActive

// Buttons & Cards (TZ dark elevated tokens)
val BtnFillStart = Color(0xFF262628)      // panelSecondaryBg / cardElevatedBg
val BtnFillEnd = Color(0xFF262628)        // panelSecondaryBg / cardElevatedBg
val BtnBorder = Color(0xFF37363B)         // borderColor
val BtnPressed = Color(0xFF3A3A40)        // accentSoftBg

// Floating Buttons
val FabFill = Color(0xEB1E1E22)           // floatingBarBg
val FabRing = Color(0xFF37363B)           // borderColor

// Bottom Toolbar
val ToolbarBg = Color(0xFF18181B)         // tabsBarBg
val ToolbarBorder = Color(0xFF37363B)     // headerDividerColor
val ToolActiveBg = Color(0xFF3A3A40)      // accentSoftBg

// TZ Accent Tokens
val TzAccentPrimary = Color(0xFF2F6BFF)   // slider thumb / active track / primary accent
val TzAccentBlue = Color(0xFF4E8CFF)      // slider value text / active tab accent
val TzActivePillStroke = Color(0xFF8A8A94)
val TzLayerRailBlue = Color(0xFF3B82F6)   // group tree connector rail
val TzThumbBackdrop = Color(0xFF2B2E34)   // selectedStripBubble

// Shadow & Highlight
val ShadowDark = Color(0x66000000)
val GlowWhite = Color(0x0AFFFFFF)
val RippleOverlay = Color(0x14FFFFFF)

// Semantic aliases aligned to TZ Photo Editor palette
val StudioBackground = BgMain
val StudioSurface = BgHeader
val StudioSurfaceElevated = BtnFillEnd
val StudioSurfaceCard = BtnFillStart
val StudioSurfaceHighlight = BtnPressed
val StudioBorder = DividerColor
val StudioBorderBright = TzActivePillStroke

val StudioAccent = TzAccentPrimary
val StudioAccentBlue = TzAccentBlue
val StudioAccentSoft = ToolActiveBg
val StudioAccentBorder = TzActivePillStroke

val StudioTextPrimary = TextTitle
val StudioTextSecondary = IconDefault
val StudioTextMuted = TextMuted

val StudioDanger = AxisRed
val StudioSuccess = AxisGreen
