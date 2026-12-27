package com.nsctn.domateis.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.nsctn.domateis.R
import com.nsctn.domateis.model.AppTheme
import com.nsctn.domateis.model.ChimeSound
import com.nsctn.domateis.util.ChimePlayer
import com.nsctn.domateis.util.PreferencesManager
import java.util.Locale

/**
 * İlk açılışta (varsayılan: Sessiz · Titreşim) ve ayarlardan bildirim modunu,
 * dahili zil seslerini veya cihazdan seçilen özel ses dosyasını yapılandıran alt panel.
 */
object SoundPreferenceDialog {

    fun show(
        context: Context,
        theme: AppTheme,
        prefs: PreferencesManager,
        isFirstLaunch: Boolean,
        onPickCustomSound: (onPicked: (uri: String, displayName: String) -> Unit) -> Unit,
        onSaved: () -> Unit
    ) {
        val (dialog: Dialog, root: LinearLayout) = UiEffects.createSheetDialog(
            context = context,
            theme = theme,
            canceledOnTouchOutside = !isFirstLaunch
        )

        val d = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val ripple = UiEffects.rippleColor(theme)

        var isSoundSelected = !(isFirstLaunch && !prefs.onboardingCompleted) && prefs.soundEnabled
        var selectedChime = prefs.selectedChime
        var selectedVolume = prefs.soundVolume
        var useCustomSound = prefs.useCustomSound
        var selectedCustomUri = prefs.customSoundUri
        var selectedCustomName = prefs.customSoundName

        // Başlık satırı
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(TextView(context).apply {
            text = context.getString(
                if (isFirstLaunch) R.string.onboarding_title else R.string.sound_modal_edit_title
            )
            textSize = 19.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        if (!isFirstLaunch) {
            val closeBtn = TextView(context).apply {
                text = "×"
                textSize = 22f
                gravity = Gravity.CENTER
                contentDescription = context.getString(R.string.action_close)
                setTextColor(theme.textSecondary)
                background = UiEffects.circleRipple(Color.TRANSPARENT, ripple)
                UiEffects.attachPressScale(this, 0.90f)
                setOnClickListener { dialog.dismiss() }
            }
            headerRow.addView(closeBtn, LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        root.addView(headerRow)

        // Alt açıklama
        root.addView(TextView(context).apply {
            text = context.getString(R.string.onboarding_subtitle)
            textSize = 13f
            setLineSpacing(dp(2).toFloat(), 1.15f)
            setTextColor(theme.textSecondary)
            setPadding(0, dp(4), 0, dp(14))
        })

        // Sessiz · Titreşim Kartı
        val silentCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(56)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            UiEffects.attachPressScale(this, 0.98f)
        }
        val silentIconWrap = CircleIcon(context, R.drawable.ic_vibrate, dp(36), dp(8))
        silentCard.addView(silentIconWrap.container, LinearLayout.LayoutParams(dp(36), dp(36)).apply {
            marginEnd = dp(12)
        })

        val silentTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val silentTitleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        silentTitleRow.addView(TextView(context).apply {
            text = context.getString(R.string.alert_option_silent_title)
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
        })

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
            minimumHeight = dp(56)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            UiEffects.attachPressScale(this, 0.98f)
        }
        val soundIconWrap = CircleIcon(context, R.drawable.ic_sound_on, dp(36), dp(8))
        soundCard.addView(soundIconWrap.container, LinearLayout.LayoutParams(dp(36), dp(36)).apply {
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

        // Opsiyonel Zil Sesi, Cihazdan Ses ve Ses Seviyesi Bölümü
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

        val customSoundRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            setPadding(dp(14), dp(8), dp(8), dp(8))
            UiEffects.attachPressScale(this, 0.98f)
        }
        val customSoundLabel = TextView(context).apply {
            textSize = 13f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        customSoundRow.addView(customSoundLabel, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val customClearBtn = TextView(context).apply {
            text = "×"
            textSize = 18f
            gravity = Gravity.CENTER
            contentDescription = context.getString(R.string.sound_custom_clear)
            background = UiEffects.circleRipple(Color.TRANSPARENT, ripple)
            UiEffects.attachPressScale(this, 0.90f)
        }
        customSoundRow.addView(customClearBtn, LinearLayout.LayoutParams(dp(48), dp(48)))

        fun playCurrentSelectionPreview() {
            val uri = selectedCustomUri
            if (useCustomSound && !uri.isNullOrBlank()) {
                ChimePlayer.playCustomPreview(context, uri, selectedVolume) {
                    Toast.makeText(context, R.string.sound_custom_error, Toast.LENGTH_SHORT).show()
                    useCustomSound = false
                    ChimePlayer.playPreview(selectedChime, selectedVolume)
                }
            } else {
                ChimePlayer.playPreview(selectedChime, selectedVolume)
            }
        }

        fun renderSoundChoices() {
            chimeCards.forEach { (chime, pair) ->
                val (card, label) = pair
                val active = !useCustomSound && chime == selectedChime
                card.background = UiEffects.roundedRipple(
                    fillColor = if (active) theme.focusAccent else theme.background,
                    cornerRadiusPx = 14f * d,
                    rippleColor = ripple,
                    strokeWidthPx = if (active) 0 else dp(1),
                    strokeColor = theme.surfaceElevated
                )
                label.setTextColor(if (active) theme.onAccent else theme.textPrimary)
            }

            val customActive = useCustomSound && !selectedCustomUri.isNullOrBlank()
            customSoundRow.background = UiEffects.roundedRipple(
                fillColor = if (customActive) theme.focusAccent else theme.background,
                cornerRadiusPx = 14f * d,
                rippleColor = ripple,
                strokeWidthPx = if (customActive) 0 else dp(1),
                strokeColor = theme.surfaceElevated
            )
            customSoundLabel.text = if (customActive) {
                val name = selectedCustomName?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.sound_custom_fallback_name)
                context.getString(R.string.sound_custom_selected, name)
            } else {
                context.getString(R.string.sound_custom_pick)
            }
            customSoundLabel.setTextColor(if (customActive) theme.onAccent else theme.textPrimary)
            customClearBtn.visibility = if (customActive) View.VISIBLE else View.GONE
            customClearBtn.setTextColor(if (customActive) theme.onAccent else theme.textSecondary)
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
                minimumHeight = dp(48)
                setPadding(dp(10), dp(10), dp(10), dp(10))
                addView(label)
                UiEffects.attachPressScale(this, 0.96f)
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    useCustomSound = false
                    selectedChime = chime
                    renderSoundChoices()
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

        customSoundRow.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            ChimePlayer.stopPreview()
            onPickCustomSound { uri, displayName ->
                selectedCustomUri = uri
                selectedCustomName = displayName
                useCustomSound = true
                renderSoundChoices()
                playCurrentSelectionPreview()
            }
        }

        customClearBtn.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            useCustomSound = false
            selectedCustomUri = null
            selectedCustomName = null
            renderSoundChoices()
            ChimePlayer.playPreview(selectedChime, selectedVolume)
        }

        renderSoundChoices()

        optionalContainer.addView(chimeGrid, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        optionalContainer.addView(customSoundRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(dp(4), dp(6), dp(4), dp(4))
        })

        // Ses Seviyesi Satırı (Sadeleştirilmiş, ağır kart çerçevesi olmadan)
        val volumeCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(12), dp(4), dp(4))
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
            textSize = 12f
            gravity = Gravity.CENTER
            minWidth = dp(48)
            minHeight = dp(48)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = UiEffects.roundedRipple(
                fillColor = theme.surfaceElevated,
                cornerRadiusPx = 999f * d,
                rippleColor = ripple
            )
            UiEffects.attachPressScale(this, 0.94f)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                playCurrentSelectionPreview()
            }
        }
        volumeTopRow.addView(previewButton)
        volumeCard.addView(volumeTopRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val seekMax = PreferencesManager.MAX_VOLUME - PreferencesManager.MIN_VOLUME
        val trackHeight = dp(5)
        val trackBgColor = Color.argb(
            if (theme.isLight) 128 else 140,
            Color.red(theme.textSecondary),
            Color.green(theme.textSecondary),
            Color.blue(theme.textSecondary)
        )
        val bgTrack = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = trackHeight / 2f
            setColor(trackBgColor)
        }
        val fillTrack = ClipDrawable(
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = trackHeight / 2f
                setColor(theme.focusAccent)
            },
            Gravity.START,
            ClipDrawable.HORIZONTAL
        )
        val sliderTrackDrawable = LayerDrawable(arrayOf(bgTrack, fillTrack)).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
            setLayerHeight(0, trackHeight)
            setLayerGravity(0, Gravity.CENTER_VERTICAL)
            setLayerHeight(1, trackHeight)
            setLayerGravity(1, Gravity.CENTER_VERTICAL)
        }
        val sliderThumb = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setSize(dp(18), dp(18))
            setColor(theme.focusAccent)
            setStroke(dp(2), theme.surface)
        }

        val volumeSeekBar = SeekBar(context).apply {
            max = seekMax
            minimumHeight = dp(48)
            contentDescription = context.getString(R.string.sound_volume_label)
            splitTrack = false
            progressDrawable = sliderTrackDrawable
            thumb = sliderThumb
            thumbOffset = dp(9)
            progress = (selectedVolume - PreferencesManager.MIN_VOLUME).coerceIn(0, seekMax)
            setPadding(dp(12), dp(14), dp(12), dp(14))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    selectedVolume = (PreferencesManager.MIN_VOLUME + progress)
                        .coerceIn(PreferencesManager.MIN_VOLUME, PreferencesManager.MAX_VOLUME)
                    volumeValueText.text = formatPercent(selectedVolume)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    playCurrentSelectionPreview()
                }
            })
        }
        volumeCard.addView(volumeSeekBar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(48)
        ).apply {
            topMargin = dp(4)
        })

        optionalContainer.addView(volumeCard, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        root.addView(optionalContainer, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        fun renderOptionSelection() {
            val silentActive = !isSoundSelected
            silentCard.background = UiEffects.roundedRipple(
                fillColor = if (silentActive) theme.surfaceElevated else theme.background,
                cornerRadiusPx = 18f * d,
                rippleColor = ripple,
                strokeWidthPx = dp(if (silentActive) 2 else 1),
                strokeColor = if (silentActive) theme.focusAccent else theme.surfaceElevated
            )
            silentIconWrap.applyStyle(
                bgColor = if (silentActive) theme.focusAccent else theme.surfaceElevated,
                tintColor = if (silentActive) theme.onAccent else theme.textSecondary
            )

            val soundActive = isSoundSelected
            soundCard.background = UiEffects.roundedRipple(
                fillColor = if (soundActive) theme.surfaceElevated else theme.background,
                cornerRadiusPx = 18f * d,
                rippleColor = ripple,
                strokeWidthPx = dp(if (soundActive) 2 else 1),
                strokeColor = if (soundActive) theme.focusAccent else theme.surfaceElevated
            )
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
                playCurrentSelectionPreview()
            }
        }

        if (isFirstLaunch) {
            root.addView(TextView(context).apply {
                text = context.getString(R.string.onboarding_perm_hint)
                textSize = 11.5f
                setLineSpacing(dp(2).toFloat(), 1.1f)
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
            prefs.useCustomSound = useCustomSound && !selectedCustomUri.isNullOrBlank()
            prefs.customSoundUri = selectedCustomUri
            prefs.customSoundName = selectedCustomName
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
            minHeight = dp(52)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.onAccent)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            background = UiEffects.roundedRipple(
                fillColor = theme.focusAccent,
                cornerRadiusPx = 999f * d,
                rippleColor = ripple
            )
            UiEffects.attachPressScale(this, 0.97f)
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
            topMargin = dp(18)
        })

        dialog.setOnCancelListener {
            if (isFirstLaunch) {
                persistAndCallback()
            }
        }
        dialog.setOnDismissListener {
            ChimePlayer.stopPreview()
        }

        dialog.show()
    }

    private class CircleIcon(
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
