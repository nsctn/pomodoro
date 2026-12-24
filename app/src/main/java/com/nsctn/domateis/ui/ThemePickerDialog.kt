package com.nsctn.domateis.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nsctn.domateis.R
import com.nsctn.domateis.model.AppTheme
import com.nsctn.domateis.model.DurationPreset

/**
 * Tek dokunuşla tema, süre profili, bitiş sesi ve döndürme geçişlerini ayarlamayı sağlayan sade pencere.
 */
object ThemePickerDialog {

    fun show(
        context: Context,
        currentTheme: AppTheme,
        currentPreset: DurationPreset,
        soundSummaryText: String,
        rotationGesturesEnabled: Boolean,
        onThemeSelected: (AppTheme) -> Unit,
        onPresetSelected: (DurationPreset) -> Unit,
        onOpenSoundSettings: () -> Unit,
        onRotationGesturesToggled: (Boolean) -> Unit
    ) {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val d = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(20), dp(22), dp(16))
            background = GradientDrawable().apply {
                setColor(currentTheme.surface)
                cornerRadius = 28f * d
                setStroke(dp(1), currentTheme.surfaceElevated)
            }
        }

        // Başlık
        root.addView(TextView(context).apply {
            text = context.getString(R.string.theme_title)
            textSize = 19f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(currentTheme.textPrimary)
            setPadding(0, 0, 0, dp(12))
        })

        // Tema bölümü
        root.addView(sectionLabel(context, context.getString(R.string.section_themes), currentTheme, dp(6)))

        val grid = GridLayout(context).apply {
            columnCount = 2
            useDefaultMargins = false
        }

        AppTheme.ALL.forEach { theme ->
            val selected = theme.id == currentTheme.id
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    setColor(if (selected) currentTheme.surfaceElevated else currentTheme.background)
                    cornerRadius = 16f * d
                    setStroke(
                        dp(if (selected) 2 else 1),
                        if (selected) currentTheme.focusAccent else currentTheme.surfaceElevated
                    )
                }
                setOnClickListener {
                    onThemeSelected(theme)
                    dialog.dismiss()
                }
            }

            val swatch = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(theme.background)
                    setStroke(dp(3), theme.focusAccent)
                }
            }
            card.addView(swatch, LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                marginEnd = dp(10)
            })

            card.addView(TextView(context).apply {
                text = context.getString(theme.nameResId)
                textSize = 13f
                maxLines = 1
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(currentTheme.textPrimary)
            })

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            grid.addView(card, params)
        }
        root.addView(grid, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        // Süre profili bölümü
        root.addView(sectionLabel(context, context.getString(R.string.section_presets), currentTheme, dp(14)))

        val presetRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        DurationPreset.entries.forEachIndexed { index, preset ->
            val selected = preset.id == currentPreset.id
            val item = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(10), dp(8), dp(10))
                background = GradientDrawable().apply {
                    setColor(if (selected) currentTheme.focusAccent else currentTheme.background)
                    cornerRadius = 16f * d
                    if (!selected) setStroke(dp(1), currentTheme.surfaceElevated)
                }
                setOnClickListener {
                    onPresetSelected(preset)
                    dialog.dismiss()
                }
            }

            item.addView(TextView(context).apply {
                text = context.getString(preset.titleResId)
                textSize = 12.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (selected) currentTheme.onAccent else currentTheme.textPrimary)
            })
            item.addView(TextView(context).apply {
                text = context.getString(preset.subtitleResId)
                textSize = 11f
                setPadding(0, dp(2), 0, 0)
                setTextColor(if (selected) currentTheme.onAccent else currentTheme.textSecondary)
            })

            presetRow.addView(item, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (index > 0) marginStart = dp(8)
            })
        }
        root.addView(presetRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(6)
        })

        // Bitiş Sesi ve Seviyesi Bölümü
        root.addView(sectionLabel(context, context.getString(R.string.section_sound), currentTheme, dp(14)))

        val soundRowCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(currentTheme.background)
                cornerRadius = 16f * d
                setStroke(dp(1), currentTheme.surfaceElevated)
            }
            setOnClickListener {
                dialog.dismiss()
                onOpenSoundSettings()
            }
        }

        val soundInfoCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        soundInfoCol.addView(TextView(context).apply {
            text = context.getString(R.string.sound_modal_edit_title)
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(currentTheme.textPrimary)
        })
        soundInfoCol.addView(TextView(context).apply {
            text = soundSummaryText
            textSize = 12f
            setPadding(0, dp(3), 0, 0)
            setTextColor(currentTheme.focusAccent)
        })
        soundRowCard.addView(soundInfoCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        soundRowCard.addView(TextView(context).apply {
            text = "›"
            textSize = 20f
            setTextColor(currentTheme.textSecondary)
            setPadding(dp(8), 0, dp(2), 0)
        })

        root.addView(soundRowCard, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(4)
        })

        // Döndürme geçişleri bölümü
        root.addView(sectionLabel(context, context.getString(R.string.section_gestures), currentTheme, dp(14)))

        var gesturesOn = rotationGesturesEnabled
        val gestureCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(currentTheme.background)
                cornerRadius = 16f * d
                setStroke(dp(1), currentTheme.surfaceElevated)
            }
        }

        val gestureTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        gestureTextCol.addView(TextView(context).apply {
            text = context.getString(R.string.gestures_title)
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(currentTheme.textPrimary)
        })
        gestureTextCol.addView(TextView(context).apply {
            text = context.getString(R.string.gestures_desc)
            textSize = 11.5f
            setPadding(0, dp(3), 0, 0)
            setTextColor(currentTheme.textSecondary)
        })
        gestureCard.addView(gestureTextCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(10)
        })

        val statusBadge = TextView(context).apply {
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }

        fun renderBadge() {
            statusBadge.text = context.getString(if (gesturesOn) R.string.state_on else R.string.state_off)
            statusBadge.setTextColor(if (gesturesOn) currentTheme.onAccent else currentTheme.textSecondary)
            statusBadge.background = GradientDrawable().apply {
                setColor(if (gesturesOn) currentTheme.focusAccent else currentTheme.surfaceElevated)
                cornerRadius = 999f * d
            }
        }
        renderBadge()
        gestureCard.addView(statusBadge)

        gestureCard.setOnClickListener {
            gesturesOn = !gesturesOn
            renderBadge()
            onRotationGesturesToggled(gesturesOn)
        }

        root.addView(gestureCard, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(4)
        })

        // Kapat butonu
        root.addView(TextView(context).apply {
            text = context.getString(R.string.close)
            textSize = 14f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(currentTheme.textSecondary)
            setPadding(dp(16), dp(14), dp(16), dp(4))
            setOnClickListener { dialog.dismiss() }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(6)
        })

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(root)
        }

        dialog.setContentView(scroll)
        val widthPx = (context.resources.displayMetrics.widthPixels * 0.90f)
            .toInt()
            .coerceAtMost(dp(420))
        dialog.window?.setLayout(widthPx, LinearLayout.LayoutParams.WRAP_CONTENT)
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
