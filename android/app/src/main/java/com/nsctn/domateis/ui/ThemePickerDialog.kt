package com.nsctn.domateis.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.nsctn.domateis.R
import com.nsctn.domateis.model.AppTheme
import com.nsctn.domateis.model.ClockFaceSpec
import com.nsctn.domateis.model.ClockShape
import com.nsctn.domateis.model.DurationPreset
import com.nsctn.domateis.util.StoreActionHelper

/**
 * Canlı tema ve saat kadranı önizlemeli, süre profilli, ses özeti ve hareket ayarlı sade Bottom Sheet.
 * Seçenek listelerini dışarıdan alarak (DIP) konfigürasyon depolarından bağımsız çalışır.
 */
object ThemePickerDialog {

    fun show(
        context: Context,
        themes: List<AppTheme>,
        clockFaces: List<ClockFaceSpec>,
        currentTheme: AppTheme,
        currentClockFace: ClockFaceSpec,
        currentPreset: DurationPreset,
        soundSummaryText: String,
        rotationGesturesEnabled: Boolean,
        onThemeSelected: (AppTheme) -> Unit,
        onClockFaceSelected: (ClockFaceSpec) -> Unit,
        onPresetSelected: (DurationPreset) -> Unit,
        onOpenSoundSettings: () -> Unit,
        onRotationGesturesToggled: (Boolean) -> Unit
    ) {
        val (dialog: Dialog, root: LinearLayout) = UiEffects.createSheetDialog(
            context = context,
            theme = currentTheme,
            canceledOnTouchOutside = true
        )

        var activeTheme = currentTheme
        var activeClockFace = currentClockFace
        var activePreset = currentPreset
        var gesturesOn = rotationGesturesEnabled

        val d = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        fun buildContents() {
            // Tutamaç dışındaki tüm alt öğeleri temizleyip canlı tema değişimiyle yeniden boyar
            while (root.childCount > 1) {
                root.removeViewAt(1)
            }

            val ripple = UiEffects.rippleColor(activeTheme)
            val sheetRadius = 28f * d
            root.background = GradientDrawable().apply {
                setColor(activeTheme.surface)
                cornerRadii = floatArrayOf(
                    sheetRadius, sheetRadius,
                    sheetRadius, sheetRadius,
                    0f, 0f,
                    0f, 0f
                )
                setStroke(dp(1), activeTheme.surfaceElevated)
            }
            (root.getChildAt(0).background as? GradientDrawable)?.setColor(activeTheme.surfaceElevated)

            // Başlık + Kapat ikonu
            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            headerRow.addView(TextView(context).apply {
                text = context.getString(R.string.theme_title)
                textSize = 19.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(activeTheme.textPrimary)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            val closeBtn = TextView(context).apply {
                text = "×"
                textSize = 22f
                gravity = Gravity.CENTER
                contentDescription = context.getString(R.string.action_close)
                setTextColor(activeTheme.textSecondary)
                background = UiEffects.circleRipple(Color.TRANSPARENT, ripple)
                UiEffects.attachPressScale(this, 0.90f)
                setOnClickListener { dialog.dismiss() }
            }
            headerRow.addView(closeBtn, LinearLayout.LayoutParams(dp(48), dp(48)))
            root.addView(headerRow)

            // 1. Tema seçimi
            root.addView(sectionLabel(context, context.getString(R.string.section_themes), activeTheme, dp(6)))

            val themeGrid = GridLayout(context).apply {
                columnCount = 2
                useDefaultMargins = false
            }

            themes.forEach { themeOption ->
                val selected = themeOption.id == activeTheme.id
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = dp(48)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = UiEffects.roundedRipple(
                        fillColor = if (selected) activeTheme.surfaceElevated else activeTheme.background,
                        cornerRadiusPx = 16f * d,
                        rippleColor = ripple,
                        strokeWidthPx = dp(if (selected) 2 else 1),
                        strokeColor = if (selected) activeTheme.focusAccent else activeTheme.surfaceElevated
                    )
                    UiEffects.attachPressScale(this, 0.97f)
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        activeTheme = themeOption
                        onThemeSelected(themeOption)
                        buildContents()
                    }
                }

                val swatch = View(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(themeOption.background)
                        setStroke(dp(3), themeOption.focusAccent)
                    }
                }
                card.addView(swatch, LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                    marginEnd = dp(10)
                })

                card.addView(TextView(context).apply {
                    text = themeOption.labelFor()
                    textSize = 13f
                    maxLines = 1
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(activeTheme.textPrimary)
                })

                val params = GridLayout.LayoutParams().apply {
                    width = 0
                    height = GridLayout.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                themeGrid.addView(card, params)
            }
            root.addView(themeGrid, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))

            root.addView(UiEffects.hairlineDivider(context, activeTheme, verticalMarginDp = 14))

            // 2. Saat kadranı stili (config/clock_faces.json)
            root.addView(sectionLabel(context, context.getString(R.string.section_clock_style), activeTheme, 0))

            val clockGrid = GridLayout(context).apply {
                columnCount = 2
                useDefaultMargins = false
            }

            clockFaces.forEach { faceOption ->
                val selected = faceOption.id == activeClockFace.id
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = dp(48)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = UiEffects.roundedRipple(
                        fillColor = if (selected) activeTheme.surfaceElevated else activeTheme.background,
                        cornerRadiusPx = 16f * d,
                        rippleColor = ripple,
                        strokeWidthPx = dp(if (selected) 2 else 1),
                        strokeColor = if (selected) activeTheme.focusAccent else activeTheme.surfaceElevated
                    )
                    UiEffects.attachPressScale(this, 0.97f)
                    setOnClickListener {
                        if (faceOption.id == activeClockFace.id) return@setOnClickListener
                        it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        activeClockFace = faceOption
                        onClockFaceSelected(faceOption)
                        buildContents()
                    }
                }

                // Saat şeklini yansıtan minimal geometri önizleme rozeti
                val shapeGlyph = View(context).apply {
                    val strokeColor = if (selected) activeTheme.focusAccent else activeTheme.textSecondary
                    val strokePx = dp(if (faceOption.progressStrokeDp >= 7.5f) 3 else 2)
                    background = GradientDrawable().apply {
                        setColor(Color.TRANSPARENT)
                        setStroke(strokePx, strokeColor)
                        if (faceOption.shape == ClockShape.CIRCLE) {
                            shape = GradientDrawable.OVAL
                        } else {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = 5f * d
                        }
                    }
                }
                card.addView(shapeGlyph, LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                    marginEnd = dp(10)
                })

                card.addView(TextView(context).apply {
                    text = faceOption.labelFor()
                    textSize = 13f
                    maxLines = 1
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(activeTheme.textPrimary)
                })

                val params = GridLayout.LayoutParams().apply {
                    width = 0
                    height = GridLayout.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                clockGrid.addView(card, params)
            }
            root.addView(clockGrid, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))

            root.addView(UiEffects.hairlineDivider(context, activeTheme, verticalMarginDp = 14))

            // 3. Süre profili bölümü
            root.addView(sectionLabel(context, context.getString(R.string.section_presets), activeTheme, 0))

            val presetRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            DurationPreset.entries.forEachIndexed { index, preset ->
                val selected = preset.id == activePreset.id
                val item = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    minimumHeight = dp(52)
                    setPadding(dp(8), dp(10), dp(8), dp(10))
                    background = UiEffects.roundedRipple(
                        fillColor = if (selected) activeTheme.focusAccent else activeTheme.background,
                        cornerRadiusPx = 16f * d,
                        rippleColor = ripple,
                        strokeWidthPx = if (selected) 0 else dp(1),
                        strokeColor = activeTheme.surfaceElevated
                    )
                    UiEffects.attachPressScale(this, 0.96f)
                    setOnClickListener {
                        if (preset.id == activePreset.id) return@setOnClickListener
                        it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        activePreset = preset
                        onPresetSelected(preset)
                        buildContents()
                    }
                }

                item.addView(TextView(context).apply {
                    text = context.getString(preset.titleResId)
                    textSize = 12.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(if (selected) activeTheme.onAccent else activeTheme.textPrimary)
                })
                item.addView(TextView(context).apply {
                    text = context.getString(preset.subtitleResId)
                    textSize = 11f
                    setPadding(0, dp(2), 0, 0)
                    setTextColor(if (selected) activeTheme.onAccent else activeTheme.textSecondary)
                })

                presetRow.addView(item, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (index > 0) marginStart = dp(8)
                })
            }
            root.addView(presetRow, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
            })

            root.addView(UiEffects.hairlineDivider(context, activeTheme, verticalMarginDp = 14))

            // 4. Bitiş Sesi ve Seviyesi Bölümü
            root.addView(sectionLabel(context, context.getString(R.string.section_sound), activeTheme, 0))

            val soundRowCard = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(52)
                setPadding(dp(4), dp(8), dp(4), dp(8))
                background = UiEffects.roundedRipple(Color.TRANSPARENT, 14f * d, ripple)
                UiEffects.attachPressScale(this, 0.98f)
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    dialog.dismiss()
                    onOpenSoundSettings()
                }
            }

            val soundInfoCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }
            soundInfoCol.addView(TextView(context).apply {
                text = context.getString(R.string.sound_modal_edit_title)
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(activeTheme.textPrimary)
            })
            soundInfoCol.addView(TextView(context).apply {
                text = soundSummaryText
                textSize = 12f
                setPadding(0, dp(3), 0, 0)
                setTextColor(activeTheme.focusAccent)
            })
            soundRowCard.addView(soundInfoCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            soundRowCard.addView(TextView(context).apply {
                text = "›"
                textSize = 22f
                setTextColor(activeTheme.textSecondary)
                setPadding(dp(8), 0, dp(4), 0)
            })
            root.addView(soundRowCard, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))

            root.addView(UiEffects.hairlineDivider(context, activeTheme, verticalMarginDp = 12))

            // 5. Döndürme geçişleri bölümü
            root.addView(sectionLabel(context, context.getString(R.string.section_gestures), activeTheme, 0))

            val gestureCard = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(52)
                setPadding(dp(4), dp(8), dp(4), dp(8))
                background = UiEffects.roundedRipple(Color.TRANSPARENT, 14f * d, ripple)
                UiEffects.attachPressScale(this, 0.98f)
            }

            val gestureTextCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }
            gestureTextCol.addView(TextView(context).apply {
                text = context.getString(R.string.gestures_title)
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(activeTheme.textPrimary)
            })
            gestureTextCol.addView(TextView(context).apply {
                text = context.getString(R.string.gestures_desc)
                textSize = 11.5f
                setPadding(0, dp(3), 0, 0)
                setTextColor(activeTheme.textSecondary)
            })
            gestureCard.addView(gestureTextCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10)
            })

            val statusBadge = TextView(context).apply {
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(dp(14), dp(7), dp(14), dp(7))
            }

            fun renderBadge() {
                statusBadge.text = context.getString(if (gesturesOn) R.string.state_on else R.string.state_off)
                statusBadge.setTextColor(if (gesturesOn) activeTheme.onAccent else activeTheme.textSecondary)
                statusBadge.background = GradientDrawable().apply {
                    setColor(if (gesturesOn) activeTheme.focusAccent else activeTheme.surfaceElevated)
                    cornerRadius = 999f * d
                }
            }
            renderBadge()
            gestureCard.addView(statusBadge)

            gestureCard.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                gesturesOn = !gesturesOn
                renderBadge()
                onRotationGesturesToggled(gesturesOn)
            }

            root.addView(gestureCard, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))

            root.addView(UiEffects.hairlineDivider(context, activeTheme, verticalMarginDp = 12))

            // 6. Paylaş ve Destekle bölümü
            root.addView(sectionLabel(context, context.getString(R.string.section_support), activeTheme, 0))

            val supportRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            val sharePill = UiEffects.createActionPill(
                context = context,
                theme = activeTheme,
                iconResId = R.drawable.ic_share,
                label = context.getString(R.string.action_share_app),
                accessibilityLabel = context.getString(R.string.action_share_app_desc)
            ) {
                StoreActionHelper.shareApp(context)
            }
            val ratePill = UiEffects.createActionPill(
                context = context,
                theme = activeTheme,
                iconResId = R.drawable.ic_star,
                label = context.getString(R.string.action_rate_app),
                accessibilityLabel = context.getString(R.string.action_rate_app_desc)
            ) {
                StoreActionHelper.openStoreRating(context)
            }
            supportRow.addView(sharePill, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(5)
            })
            supportRow.addView(ratePill, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(5)
            })
            root.addView(supportRow, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))

            // Tutarlı Kapat butonu
            val doneBtn = TextView(context).apply {
                text = context.getString(R.string.close)
                textSize = 14.5f
                gravity = Gravity.CENTER
                minHeight = dp(48)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(activeTheme.textPrimary)
                setPadding(dp(16), dp(12), dp(16), dp(12))
                background = UiEffects.roundedRipple(
                    fillColor = activeTheme.surfaceElevated,
                    cornerRadiusPx = 999f * d,
                    rippleColor = ripple
                )
                UiEffects.attachPressScale(this, 0.97f)
                setOnClickListener { dialog.dismiss() }
            }
            root.addView(doneBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(16)
            })
        }

        buildContents()
        dialog.show()
    }

    private fun sectionLabel(context: Context, title: String, theme: AppTheme, topPadding: Int): TextView =
        TextView(context).apply {
            text = title.uppercase()
            textSize = 11f
            letterSpacing = 0.12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textSecondary)
            setPadding(0, topPadding, 0, (6 * context.resources.displayMetrics.density).toInt())
        }
}
