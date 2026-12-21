/*
 * Copyright (C) 2024 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings

import android.content.Context
import android.content.res.Resources
import android.graphics.PorterDuff
import android.util.AttributeSet
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.TypedArrayUtils
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.google.android.material.slider.Slider
import kotlin.math.roundToInt

open class CustomSeekBarPreference(
    context: Context,
    attrs: AttributeSet?,
    defStyleAttr: Int,
    defStyleRes: Int
) : Preference(context, attrs, defStyleAttr, defStyleRes),
    Slider.OnChangeListener,
    Slider.OnSliderTouchListener {

    protected val tag: String = javaClass.name

    protected var mInterval = 1
    protected var mShowSign = false
    protected var mUnits = ""
    protected var mContinuousUpdates = false

    protected var mMinValue = 0
    protected var mMaxValue = 100
    protected var mDefaultValueExists = false
    protected var mDefaultValue = 0
    protected var mDefaultValueTextExists = false
    protected var mDefaultValueText: String? = null

    protected var mValue = 0

    protected var mValueTextView: TextView? = null
    protected var mResetImageView: ImageView? = null
    protected var mMinusImageView: ImageView? = null
    protected var mPlusImageView: ImageView? = null
    protected var mSeekBar: Slider

    protected var mTrackingTouch = false
    protected var mTrackingValue = 0

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : this(
        context, attrs, defStyleAttr, 0
    )

    constructor(context: Context, attrs: AttributeSet?) : this(
        context,
        attrs,
        TypedArrayUtils.getAttr(
            context,
            androidx.preference.R.attr.preferenceStyle,
            android.R.attr.preferenceStyle
        )
    )

    constructor(context: Context) : this(context, null)

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.CustomSeekBarPreference)
        try {
            mShowSign = a.getBoolean(R.styleable.CustomSeekBarPreference_showSign, mShowSign)
            val units = a.getString(R.styleable.CustomSeekBarPreference_units)
            if (units != null) {
                mUnits = " $units"
            }
            mContinuousUpdates = a.getBoolean(
                R.styleable.CustomSeekBarPreference_continuousUpdates,
                mContinuousUpdates
            )
            val defaultValueText = a.getString(R.styleable.CustomSeekBarPreference_defaultValueText)
            mDefaultValueTextExists = !defaultValueText.isNullOrEmpty()
            if (mDefaultValueTextExists) {
                mDefaultValueText = defaultValueText
            }
        } finally {
            a.recycle()
        }

        if (attrs != null) {
            try {
                val newInterval = attrs.getAttributeValue(SETTINGS_NS, "interval")
                if (newInterval != null) {
                    mInterval = newInterval.toInt()
                }
            } catch (e: Exception) {
                Log.e(tag, "Invalid interval value", e)
            }
            mMinValue = attrs.getAttributeIntValue(SETTINGS_NS, "min", mMinValue)
            mMaxValue = attrs.getAttributeIntValue(ANDROIDNS, "max", mMaxValue)
            if (mMaxValue < mMinValue) {
                mMaxValue = mMinValue
            }
            val defaultValue = attrs.getAttributeValue(ANDROIDNS, "defaultValue")
            mDefaultValueExists = !defaultValue.isNullOrEmpty()
            if (mDefaultValueExists) {
                mDefaultValue = getLimitedValue(defaultValue!!.toInt())
                mValue = mDefaultValue
            } else {
                mValue = mMinValue
            }
        } else {
            mValue = mMinValue
        }

        // Use the system's expressive slider: the Material Slider with the
        // SettingsLib expressive style and geometry, the same widget and setup
        // that SettingsLib's own SliderPreference uses.
        val res = context.resources
        val pkg = context.packageName
        val sliderStyle = res.getIdentifier("SettingslibSliderStyle.Expressive", "style", pkg)
        val sliderContext = if (sliderStyle != 0) {
            ContextThemeWrapper(context, sliderStyle)
        } else {
            context
        }
        mSeekBar = Slider(sliderContext, attrs).apply {
            isTickVisible = false
        }
        applyExpressiveGeometry(res, pkg)
        layoutResource = R.layout.preference_custom_seekbar
    }

    // Applies the same slider geometry SettingsLib's SliderPreference reads
    // from its expressive dimensions.
    private fun applyExpressiveGeometry(res: Resources, pkg: String) {
        var id = res.getIdentifier("settingslib_expressive_slider_track_height", "dimen", pkg)
        if (id != 0) mSeekBar.trackHeight = res.getDimensionPixelSize(id)
        id = res.getIdentifier("settingslib_expressive_slider_track_inside_corner_size", "dimen", pkg)
        if (id != 0) mSeekBar.trackInsideCornerSize = res.getDimensionPixelSize(id)
        id = res.getIdentifier("settingslib_expressive_slider_track_stop_indicator_size", "dimen", pkg)
        if (id != 0) mSeekBar.trackStopIndicatorSize = res.getDimensionPixelSize(id)
        id = res.getIdentifier("settingslib_expressive_slider_thumb_width", "dimen", pkg)
        if (id != 0) mSeekBar.thumbWidth = res.getDimensionPixelSize(id)
        id = res.getIdentifier("settingslib_expressive_slider_thumb_height", "dimen", pkg)
        if (id != 0) mSeekBar.thumbHeight = res.getDimensionPixelSize(id)
        id = res.getIdentifier("settingslib_expressive_slider_thumb_elevation", "dimen", pkg)
        if (id != 0) mSeekBar.thumbElevation = res.getDimensionPixelSize(id).toFloat()
        id = res.getIdentifier("settingslib_expressive_slider_thumb_stroke_width", "dimen", pkg)
        if (id != 0) mSeekBar.thumbStrokeWidth = res.getDimensionPixelSize(id).toFloat()
        id = res.getIdentifier("settingslib_expressive_slider_thumb_track_gap_size", "dimen", pkg)
        if (id != 0) mSeekBar.thumbTrackGapSize = res.getDimensionPixelSize(id)
        id = res.getIdentifier("settingslib_expressive_slider_tick_radius", "dimen", pkg)
        if (id != 0) {
            val radius = res.getDimensionPixelSize(id)
            mSeekBar.tickActiveRadius = radius
            mSeekBar.tickInactiveRadius = radius
        }
    }

    override fun onDependencyChanged(dependency: Preference, disableDependent: Boolean) {
        super.onDependencyChanged(dependency, disableDependent)
        shouldDisableView = true
        mSeekBar.isEnabled = !disableDependent
        mResetImageView?.isEnabled = !disableDependent
        mPlusImageView?.isEnabled = !disableDependent
        mMinusImageView?.isEnabled = !disableDependent
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        try {
            // move our seekbar to the new view we've been given
            val oldContainer = mSeekBar.parent
            val newContainer = holder.findViewById(R.id.seekbar) as ViewGroup
            if (oldContainer !== newContainer) {
                // remove the seekbar from the old view
                if (oldContainer != null) {
                    (oldContainer as ViewGroup).removeView(mSeekBar)
                }
                // remove the existing seekbar (there may not be one) and add ours
                newContainer.removeAllViews()
                newContainer.addView(
                    mSeekBar,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
        } catch (ex: Exception) {
            Log.e(tag, "Error binding view: $ex")
        }

        if (mMinValue >= 0) {
            mSeekBar.valueTo = mMaxValue.toFloat()
            mSeekBar.valueFrom = mMinValue.toFloat()
        } else {
            mSeekBar.valueFrom = mMinValue.toFloat()
            mSeekBar.valueTo = mMaxValue.toFloat()
        }
        mSeekBar.stepSize = mInterval.toFloat()
        mSeekBar.value = mValue.toFloat()
        mSeekBar.isEnabled = isEnabled

        mValueTextView = holder.findViewById(R.id.value) as? TextView
        mResetImageView = holder.findViewById(R.id.reset) as? ImageView
        mMinusImageView = holder.findViewById(R.id.minus) as? ImageView
        mPlusImageView = holder.findViewById(R.id.plus) as? ImageView

        updateValueViews()

        mSeekBar.clearOnChangeListeners()
        mSeekBar.addOnChangeListener(this)
        mSeekBar.clearOnSliderTouchListeners()
        mSeekBar.addOnSliderTouchListener(this)

        mResetImageView?.setOnClickListener {
            Toast.makeText(
                context,
                context.getString(R.string.custom_seekbar_default_value_to_set, getTextValue(mDefaultValue)),
                Toast.LENGTH_LONG
            ).show()
        }
        mResetImageView?.setOnLongClickListener {
            setValue(mDefaultValue, true)
            true
        }
        mMinusImageView?.setOnClickListener {
            setValue(mValue - mInterval, true)
        }
        mMinusImageView?.setOnLongClickListener {
            val target = if (mMaxValue - mMinValue > mInterval * 2 && mMaxValue + mMinValue < mValue * 2) {
                Math.floorDiv(mMaxValue + mMinValue, 2)
            } else {
                mMinValue
            }
            setValue(target, true)
            true
        }
        mPlusImageView?.setOnClickListener {
            setValue(mValue + mInterval, true)
        }
        mPlusImageView?.setOnLongClickListener {
            val target = if (mMaxValue - mMinValue > mInterval * 2 && mMaxValue + mMinValue > mValue * 2) {
                -1 * Math.floorDiv(-1 * (mMaxValue + mMinValue), 2)
            } else {
                mMaxValue
            }
            setValue(target, true)
            true
        }
    }

    protected fun getLimitedValue(v: Int): Int =
        when {
            v < mMinValue -> mMinValue
            v > mMaxValue -> mMaxValue
            else -> v
        }

    protected fun getTextValue(v: Int): String {
        if (mDefaultValueTextExists && mDefaultValueExists && v == mDefaultValue) {
            return mDefaultValueText ?: ""
        }
        val sign = if (mShowSign && v > 0) "+" else ""
        return "$sign$v$mUnits"
    }

    protected fun updateValueViews() {
        mValueTextView?.let { tv ->
            if (!mTrackingTouch || mContinuousUpdates) {
                if (mDefaultValueTextExists && mDefaultValueExists && mValue == mDefaultValue) {
                    tv.text = "$mDefaultValueText (${context.getString(R.string.custom_seekbar_default_value)})"
                } else {
                    val suffix = if (mDefaultValueExists && mValue == mDefaultValue) {
                        " (${context.getString(R.string.custom_seekbar_default_value)})"
                    } else {
                        ""
                    }
                    tv.text = context.getString(R.string.custom_seekbar_value, getTextValue(mValue)) + suffix
                }
            } else {
                if (mDefaultValueTextExists && mDefaultValueExists && mTrackingValue == mDefaultValue) {
                    tv.text = "[$mDefaultValueText]"
                } else {
                    tv.text = context.getString(R.string.custom_seekbar_value, "[${getTextValue(mTrackingValue)}]")
                }
            }
        }

        mResetImageView?.visibility =
            if (!mDefaultValueExists || mValue == mDefaultValue || mTrackingTouch) {
                View.INVISIBLE
            } else {
                View.VISIBLE
            }

        mMinusImageView?.let { minus ->
            if (mValue == mMinValue || mTrackingTouch) {
                minus.isClickable = false
                minus.setColorFilter(
                    context.getColor(R.color.disabled_text_color),
                    PorterDuff.Mode.MULTIPLY
                )
            } else {
                minus.isClickable = true
                minus.clearColorFilter()
            }
        }

        mPlusImageView?.let { plus ->
            if (mValue == mMaxValue || mTrackingTouch) {
                plus.isClickable = false
                plus.setColorFilter(
                    context.getColor(R.color.disabled_text_color),
                    PorterDuff.Mode.MULTIPLY
                )
            } else {
                plus.isClickable = true
                plus.clearColorFilter()
            }
        }
    }

    protected open fun changeValue(newValue: Int) {
        // for subclasses
    }

    override fun onValueChange(slider: Slider, value: Float, fromUser: Boolean) {
        val newValue = getLimitedValue(value.roundToInt())
        if (mTrackingTouch && !mContinuousUpdates) {
            mTrackingValue = newValue
            updateValueViews()
        } else if (mValue != newValue) {
            // change rejected, revert to the previous value
            if (!callChangeListener(newValue)) {
                mSeekBar.value = mValue.toFloat()
                return
            }
            // change accepted, store it
            changeValue(newValue)
            persistInt(newValue)

            mValue = newValue
            updateValueViews()
        }
    }

    override fun onStartTrackingTouch(slider: Slider) {
        mTrackingValue = mValue
        mTrackingTouch = true
    }

    override fun onStopTrackingTouch(slider: Slider) {
        mTrackingTouch = false
        if (!mContinuousUpdates) {
            onValueChange(mSeekBar, mTrackingValue.toFloat(), false)
        }
        notifyChanged()
    }

    @Suppress("DEPRECATION")
    override fun onSetInitialValue(restoreValue: Boolean, defaultValue: Any?) {
        if (restoreValue) {
            mValue = getPersistedInt(mValue)
        }
    }

    override fun setDefaultValue(defaultValue: Any?) {
        if (defaultValue is Int) {
            setDefaultValue(defaultValue, true)
        } else {
            setDefaultValue(defaultValue?.toString(), true)
        }
    }

    fun setDefaultValue(newValue: Int, update: Boolean) {
        val limited = getLimitedValue(newValue)
        if (!mDefaultValueExists || mDefaultValue != limited) {
            mDefaultValueExists = true
            mDefaultValue = limited
            if (update) {
                updateValueViews()
            }
        }
    }

    fun setDefaultValue(newValue: String?, update: Boolean) {
        if (mDefaultValueExists && newValue.isNullOrEmpty()) {
            mDefaultValueExists = false
            if (update) {
                updateValueViews()
            }
        } else if (!newValue.isNullOrEmpty()) {
            setDefaultValue(newValue.toInt(), update)
        }
    }

    fun setValue(newValue: Int) {
        mValue = getLimitedValue(newValue)
        // The Material Slider throws if the value is outside its configured
        // range, which only exists after the first bind; before that, just
        // storing the value is enough (the bind applies it).
        if (mValue >= mSeekBar.valueFrom && mValue <= mSeekBar.valueTo) {
            mSeekBar.value = mValue.toFloat()
        }
    }

    fun setValue(newValue: Int, update: Boolean) {
        val limited = getLimitedValue(newValue)
        if (mValue != limited) {
            if (update && limited >= mSeekBar.valueFrom && limited <= mSeekBar.valueTo) {
                mSeekBar.value = limited.toFloat()
            } else {
                mValue = limited
            }
        }
    }

    fun getValue(): Int = mValue

    fun refresh(newValue: Int) {
        setValue(newValue, true)
    }

    companion object {
        private const val SETTINGS_NS = "http://schemas.android.com/apk/res/com.android.settings"
        protected const val ANDROIDNS = "http://schemas.android.com/apk/res/android"
    }
}
