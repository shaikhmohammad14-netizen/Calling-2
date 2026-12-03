Paste this whole message into AI Studio. Attach icall27-icon-preview.png in the same message.

---

Apply these changes to the iCall 27 project. Do not touch signingConfigs, build types, or google-services.

1. APP ICON: Use the attached image as the launcher icon. Generate all mipmap sizes (legacy square + round) and an adaptive icon (background = full image, foreground = the image scaled to 66% inside a circle for the safe zone). Remove the old ic_icall_logo-based foreground/background.

2. MANIFEST: Remove the invalid attribute android:showOnLockScreen from InCallActivity (keep showWhenLocked and turnScreenOn).

3. FONTS (Type.kt): All weights use the same font file, so Medium/SemiBold/Bold look identical. Build each Font with variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)) for Plus Jakarta Sans (Normal, Medium, SemiBold, Bold, ExtraBold) and Space Grotesk (Normal, Medium, SemiBold, Bold). Make displayMedium PlusJakarta Bold 34sp, letterSpacing -0.8sp (iOS Large Title).

4. COLORS (Color.kt): LightCanvasBase = 0xFFF2F2F7, LightSurfaceElevated = 0xFFFFFFFF. In LiquidBackdrop use Color(0xFFF2F2F7) for the light base. Add a faint violet radial orb (0xFFBF5AF2 at alpha 0.16 dark / 0.12 light) at the top right (78% x, 16% y, radius 62% of width).

5. GLASS CARD (LiquidGlassCard): default corner radius 30dp. Dark fill: Color(0xFF2C2C2E) alpha topAlpha*0.82 to Color(0xFF1C1C1E) alpha botAlpha*0.86. Light fill: white to 0xFFFAFAFF. Add a second background on top: vertical gradient white alpha (0.14 dark / 0.55 light) to 0.02 to transparent (top sheen). Border: dark white 0.46 -> 0.05 -> 0.22; light white -> 0x14000000 -> white 0.9. Shadow: 16dp, black ambient (0.45 dark / 0.10 light), black spot (0.55 dark / 0.16 light), no accent glow.

6. FLOATING NAV BAR: horizontal padding 18dp, height 70dp, corner radius 35dp, shadow 24dp neutral black. Dark pill 0xFF2C2C2E@0.78 to 0xFF1C1C1E@0.90; light white@0.94 to 0xFFF7F7FC@0.90. Selected indicator = neutral glass capsule (dark: white 0.22 to 0.08; light: black 0.07 to 0.04), corner 31dp. Selected icon/text tint = white in dark mode, accent in light mode.

7. Then do a premium iOS 27 redesign pass on the Keypad, In-Call and Contacts screens: large titles, 30dp+ rounded glass surfaces, specular edges, spring/jelly press feedback, generous spacing.
