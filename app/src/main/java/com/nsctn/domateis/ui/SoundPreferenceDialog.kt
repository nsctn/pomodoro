package com.nsctn.domateis.ui

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.Window
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.nsctn.domateis.R
import com.nsctn.domateis.model.AppTheme
import com.nsctn.domateis.model.ChimeSound
import com.nsctn.domateis.util.ChimePlayer
import com.nsctn.domateis.util.PreferencesManager
import java.util.Locale

/**
 * İlk açılışta (varsayılan: Sessiz · Titreşim) ve istendiğinde üst çubuktan/ayarlardan
 * bildirim modunu, zil sesini ve ses seviyesini seçmeyi sağlayan sade ve zarif pencere.
 */
object SoundPreferenceDialog {

    fun show(
        context: Context,
        theme: AppTheme,
        prefs: PreferencesManager,
        isFirstLaunch: Boolean,
        onSaved: () -> Unit
    ) {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        if (isFirstLaunch) {
            dialog.setCanceledOnTouchOutside(false)
        }

        val d = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        var isSoundSelected = !(isFirstLaunch && !prefs.onboardingCompleted) && prefs.soundEnabled
        var selectedChime = prefs.selectedChime
        var selectedVolume = prefs.soundVolume

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(18))
            background = GradientDrawable().apply {
                setColor(theme.surface)
                cornerRadius = 28f * d
                setStroke(dp(1), theme.surfaceElevated)
            }
        }

        // Başlık
        root.addView(TextView(context).apply {
            text = context.getString(
                if (isFirstLaunch) R.string.onboarding_title else R.string.sound_modal_edit_title
            )
            textSize = 19.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
        })

        // Alt açıklama
        root.addView(TextView(context).apply {
            text = context.getString(R.string.onboarding_subtitle)
            textSize = 13f
            setLineSpacing(dp(2).toFloat(), 1.05f)
            setTextColor(theme.textSecondary)
            setPadding(0, dp(6), 0, dp(14))
        })

        val silentCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
        }
        val silentIconWrap = FrameLayoutIcon(context, R.drawable.ic_vibrate, dp(38), dp(9))
        silentCard.addView(silentIconWrap.container, LinearLayout.LayoutParams(dp(38), dp(38)).apply {
            marginEnd = dp(12)
        })

        val silentTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val silentTitleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val silentTitleView = TextView(context).apply {
            text = context.getString(R.string.alert_option_silent_title)
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
        }
        silentTitleRow.addView(silentTitleView)

        val defaultBadge = TextView(context).apply {
            text = context.getString(R.string.alert_option_silent_badge)
            textSize = 10.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(8), dp(2), dp(8), dp(2))
            setTextColor(theme.focusAccent)
            background = GradientDrawable().apply {
                setColor(theme.surfaceElevated)
                cornerRadius = 999f * d
            }
        }
        silentTitleRow.addView(defaultBadge, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            marginStart = dp(8)
        })
        silentTextCol.addView(silentTitleRow)

        silentTextCol.addView(TextView(context).apply {
            text = context.getString(R.string.alert_option_silent_desc)
            textSize = 12f
            setPadding(0, dp(3), 0, 0)
            setTextColor(theme.textSecondary)
        })
        silentCard.addView(silentTextCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(silentCard, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        // Sesli Bildirim Kartı
        val soundCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
        }
        val soundIconWrap = FrameLayoutIcon(context, R.drawable.ic_sound_on, dp(38), dp(9))
        soundCard.addView(soundIconWrap.container, LinearLayout.LayoutParams(dp(38), dp(38)).apply {
            marginEnd = dp(12)
        })

        val soundTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        soundTextCol.addView(TextView(context).apply {
            text = context.getString(R.string.alert_option_sound_title)
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
        })
        soundTextCol.addView(TextView(context).apply {
            text = context.getString(R.string.alert_option_sound_desc)
            textSize = 12f
            setPadding(0, dp(3), 0, 0)
            setTextColor(theme.textSecondary)
        })
        soundCard.addView(soundTextCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(soundCard, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(10)
        })

        // Opsiyonel Zil Sesi ve Seviye Bölümü
        val optionalContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(14), 0, 0)
        }

        optionalContainer.addView(TextView(context).apply {
            text = context.getString(R.string.sound_optional_header)
            textSize = 11f
            letterSpacing = 0.11f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textSecondary)
            setPadding(0, 0, 0, dp(6))
        })

        val chimeGrid = GridLayout(context).apply {
            columnCount = 2
            useDefaultMargins = false
        }
        val chimeCards = linkedMapOf<ChimeSound, Pair<LinearLayout, TextView>>()

        fun renderChimeCards() {
            chimeCards.forEach { (chime, pair) ->
                val (card, label) = pair
                val active = chime == selectedChime
                card.background = GradientDrawable().apply {
                    setColor(if (active) theme.focusAccent else theme.background)
                    cornerRadius = 14f * d
                    if (!active) setStroke(dp(1), theme.surfaceElevated)
                }
                label.setTextColor(if (active) theme.onAccent else theme.textPrimary)
            }
        }

        ChimeSound.entries.forEach { chime ->
            val label = TextView(context).apply {
                text = context.getString(chime.titleResId)
                textSize = 12.5f
                maxLines = 1
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val chip = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(10), dp(10), dp(10))
                addView(label)
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    selectedChime = chime
                    renderChimeCards()
                    ChimePlayer.playPreview(selectedChime, selectedVolume)
                }
            }
            chimeCards[chime] = chip to label
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            chimeGrid.addView(chip, params)
        }
        renderChimeCards()
        optionalContainer.addView(chimeGrid, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        // Ses Seviyesi Kartı
        val volumeCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(10))
            background = GradientDrawable().apply {
                setColor(theme.background)
                cornerRadius = 16f * d
                setStroke(dp(1), theme.surfaceElevated)
            }
        }

        val volumeTopRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        volumeTopRow.addView(TextView(context).apply {
            text = context.getString(R.string.sound_volume_label)
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        fun formatPercent(v: Int): String {
            val isTr = Locale.getDefault().language == "tr"
            return if (isTr) "%$v" else "$v%"
        }

        val volumeValueText = TextView(context).apply {
            text = formatPercent(selectedVolume)
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.focusAccent)
            setPadding(0, 0, dp(10), 0)
        }
        volumeTopRow.addView(volumeValueText)

        val previewButton = TextView(context).apply {
            text = context.getString(R.string.sound_preview_action)
            textSize = 11.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
            setPadding(dp(11), dp(5), dp(11), dp(5))
            background = GradientDrawable().apply {
                setColor(theme.surfaceElevated)
                cornerRadius = 999f * d
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                ChimePlayer.playPreview(selectedChime, selectedVolume)
            }
        }
        volumeTopRow.addView(previewButton)
        volumeCard.addView(volumeTopRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val seekMax = PreferencesManager.MAX_VOLUME - PreferencesManager.MIN_VOLUME
        val volumeSeekBar = SeekBar(context).apply {
            max = seekMax
            progress = (selectedVolume - PreferencesManager.MIN_VOLUME).coerceIn(0, seekMax)
            progressTintList = ColorStateList.valueOf(theme.focusAccent)
            thumbTintList = ColorStateList.valueOf(theme.focusAccent)
            progressBackgroundTintList = ColorStateList.valueOf(theme.surfaceElevated)
            setPadding(dp(4), dp(8), dp(4), dp(2))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    selectedVolume = (PreferencesManager.MIN_VOLUME + progress)
                        .coerceIn(PreferencesManager.MIN_VOLUME, PreferencesManager.MAX_VOLUME)
                    volumeValueText.text = formatPercent(selectedVolume)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    ChimePlayer.playPreview(selectedChime, selectedVolume)
                }
            })
        }
        volumeCard.addView(volumeSeekBar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(4)
        })

        optionalContainer.addView(volumeCard, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(8)
        })

        root.addView(optionalContainer, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        fun renderOptionSelection() {
            val silentActive = !isSoundSelected
            silentCard.background = GradientDrawable().apply {
                setColor(if (silentActive) theme.surfaceElevated else theme.background)
                cornerRadius = 18f * d
                setStroke(
                    dp(if (silentActive) 2 else 1),
                    if (silentActive) theme.focusAccent else theme.surfaceElevated
                )
            }
            silentIconWrap.applyStyle(
                bgColor = if (silentActive) theme.focusAccent else theme.surfaceElevated,
                tintColor = if (silentActive) theme.onAccent else theme.textSecondary
            )

            val soundActive = isSoundSelected
            soundCard.background = GradientDrawable().apply {
                setColor(if (soundActive) theme.surfaceElevated else theme.background)
                cornerRadius = 18f * d
                setStroke(
                    dp(if (soundActive) 2 else 1),
                    if (soundActive) theme.focusAccent else theme.surfaceElevated
                )
            }
            soundIconWrap.applyStyle(
                bgColor = if (soundActive) theme.focusAccent else theme.surfaceElevated,
                tintColor = if (soundActive) theme.onAccent else theme.textSecondary
            )

            optionalContainer.visibility = if (soundActive) View.VISIBLE else View.GONE
        }

        renderOptionSelection()

        silentCard.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            isSoundSelected = false
            renderOptionSelection()
            ChimePlayer.vibratePreview(context)
        }

        soundCard.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            val wasSelected = isSoundSelected
            isSoundSelected = true
            renderOptionSelection()
            if (!wasSelected) {
                ChimePlayer.playPreview(selectedChime, selectedVolume)
            }
        }

        if (isFirstLaunch) {
            root.addView(TextView(context).apply {
                text = context.getString(R.string.onboarding_perm_hint)
                textSize = 11.5f
                setLineSpacing(dp(2).toFloat(), 1.05f)
                setTextColor(theme.textSecondary)
                setPadding(dp(4), dp(14), dp(4), 0)
            })
        }

        var savedExplicitly = false
        fun persistAndCallback() {
            if (savedExplicitly) return
            savedExplicitly = true
            prefs.soundEnabled = isSoundSelected
            prefs.selectedChime = selectedChime
            prefs.soundVolume = selectedVolume
            prefs.onboardingCompleted = true
            onSaved()
        }

        // Kaydet / Başla Butonu
        val confirmBtn = TextView(context).apply {
            text = context.getString(
                if (isFirstLaunch) R.string.onboarding_confirm else R.string.sound_save_action
            )
            textSize = 14.5f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.onAccent)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            background = GradientDrawable().apply {
                setColor(theme.focusAccent)
                cornerRadius = 999f * d
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                persistAndCallback()
                dialog.dismiss()
            }
        }
        root.addView(confirmBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(16)
        })

        dialog.setOnCancelListener {
            if (isFirstLaunch) {
                persistAndCallback()
            }
        }
        dialog.setOnDismissListener {
            ChimePlayer.stopPreview()
        }

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(root)
        }

        dialog.setContentView(scroll)
        val widthPx = (context.resources.displayMetrics.widthPixels * 0.91f)
            .toInt()
            .coerceAtMost(dp(430))
        dialog.window?.setLayout(widthPx, LinearLayout.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }

    private class FrameLayoutIcon(
        context: Context,
        iconRes: Int,
        sizePx: Int,
        paddingPx: Int
    ) {
        val imageView = ImageView(context).apply {
            setImageResource(iconRes)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(paddingPx, paddingPx, paddingPx, paddingPx)
        }
        val container = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            addView(imageView, LinearLayout.LayoutParams(sizePx, sizePx))
        }

        fun applyStyle(bgColor: Int, tintColor: Int) {
            container.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bgColor)
            }
            imageView.setColorFilter(tintColor)
        }
    }
}
