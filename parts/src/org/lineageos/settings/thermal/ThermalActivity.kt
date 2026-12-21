/*
 * Copyright (C) 2020 The LineageOS Project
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

package org.lineageos.settings.thermal

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.view.menu.ActionMenuItemView
import androidx.appcompat.widget.ActionMenuView
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarAppCompatActivity
import com.android.settingslib.widget.ExpressiveDesignEnabledProvider
import org.lineageos.settings.R
import kotlin.math.roundToInt

class ThermalActivity : CollapsingToolbarAppCompatActivity(), ExpressiveDesignEnabledProvider {

    override fun isExpressiveDesignEnabled(): Boolean = true

    private var mSearchItem: MenuItem? = null
    private var mSearchView: SearchView? = null
    private var mSearchMode = false
    private var mExpandedHeaderHeight = 0

    private val mSearchBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            closeSearch()
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        fragmentManager.beginTransaction().replace(
            com.android.settingslib.collapsingtoolbar.R.id.content_frame,
            ThermalSettingsFragment(),
            TAG_THERMAL
        ).commit()

        onBackPressedDispatcher.addCallback(this, mSearchBackCallback)

        setActionButtonEnabled(false)

        val toolbar = findToolbar(window.decorView)
        toolbar?.setCollapseIcon(
            com.android.settingslib.collapsingtoolbar.R.drawable.settingslib_expressive_icon_back
        )
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.thermal_search_menu, menu)
        val searchItem = menu.findItem(R.id.action_thermal_search) ?: return true
        mSearchItem = searchItem

        val res = resources
        val pkg = packageName
        val onSurface = res.getIdentifier("settingslib_materialColorOnSurface", "color", pkg)
        val onSurfaceVariant = res.getIdentifier(
            "settingslib_materialColorOnSurfaceVariant", "color", pkg
        )
        val primary = res.getIdentifier("settingslib_materialColorPrimary", "color", pkg)
        if (onSurfaceVariant != 0) {
            searchItem.iconTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this, onSurfaceVariant)
            )
        }

        val searchView = searchItem.actionView as? SearchView
        mSearchView = searchView
        if (searchView != null) {
            searchView.queryHint = getString(R.string.thermal_search_hint_short)
            searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(query: String?): Boolean {
                    hideKeyboard()
                    return true
                }

                override fun onQueryTextChange(newText: String?): Boolean {
                    getThermalFragment()?.setSearchQuery(newText)
                    return true
                }
            })
            styleSearchView(searchView, onSurface, onSurfaceVariant, primary)
        }

        alignOpenButtonWithCloseButton()

        searchItem.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                mSearchMode = true
                mSearchBackCallback.isEnabled = true
                setHeaderCompact(true)
                mSearchView?.post { polishExpandedSearch() }
                return true
            }

            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                mSearchMode = false
                mSearchBackCallback.isEnabled = false
                setHeaderCompact(false)
                getThermalFragment()?.setSearchQuery("")
                return true
            }
        })
        return true
    }

    private fun alignOpenButtonWithCloseButton() {
        val toolbar = findToolbar(window.decorView) ?: return
        toolbar.post {
            val menuView = findActionMenuView(toolbar) ?: return@post
            for (i in 0 until menuView.childCount) {
                val child = menuView.getChildAt(i)
                if (child is ActionMenuItemView) {
                    if (child.itemData != null &&
                        child.itemData.itemId == R.id.action_thermal_search
                    ) {
                        child.translationX = -dp(4f).toFloat()
                    }
                }
            }
        }
    }

    private fun styleSearchView(
        searchView: SearchView,
        onSurface: Int,
        onSurfaceVariant: Int,
        primary: Int
    ) {
        val srcText = searchView.findViewById<EditText>(androidx.appcompat.R.id.search_src_text)
        if (srcText != null) {
            srcText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            srcText.setPadding(0, srcText.paddingTop, srcText.paddingRight, srcText.paddingBottom)
            if (onSurface != 0) {
                srcText.setTextColor(ContextCompat.getColor(this, onSurface))
            }
            if (onSurfaceVariant != 0) {
                srcText.setHintTextColor(ContextCompat.getColor(this, onSurfaceVariant))
            }
            if (primary != 0) {
                val cursor = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setSize(dp(2f), 0)
                    setColor(ContextCompat.getColor(this@ThermalActivity, primary))
                }
                srcText.textCursorDrawable = cursor
            }
        }
        val plate = searchView.findViewById<View>(androidx.appcompat.R.id.search_plate)
        plate?.background = null

        val editFrame = searchView.findViewById<View>(androidx.appcompat.R.id.search_edit_frame)
        if (editFrame != null) {
            editFrame.setPadding(
                0, editFrame.paddingTop, editFrame.paddingRight, editFrame.paddingBottom
            )
            val lp = editFrame.layoutParams
            if (lp is ViewGroup.MarginLayoutParams) {
                lp.marginStart = 0
                editFrame.layoutParams = lp
            }
        }
        val magIcon = searchView.findViewById<ImageView>(androidx.appcompat.R.id.search_mag_icon)
        magIcon?.visibility = View.GONE

        val closeButton = searchView.findViewById<ImageView>(
            androidx.appcompat.R.id.search_close_btn
        )
        if (closeButton != null && onSurfaceVariant != 0) {
            closeButton.setColorFilter(ContextCompat.getColor(this, onSurfaceVariant))
        }
    }

    private fun polishExpandedSearch() {
        val searchView = mSearchView ?: return
        val magIcon = searchView.findViewById<ImageView>(androidx.appcompat.R.id.search_mag_icon)
        magIcon?.visibility = View.GONE
        val srcText = searchView.findViewById<EditText>(androidx.appcompat.R.id.search_src_text)
        srcText?.hint = getString(R.string.thermal_search_hint_short)
    }

    private fun setHeaderCompact(compact: Boolean) {
        val collapsing = findViewById<View>(
            com.android.settingslib.collapsingtoolbar.R.id.collapsing_toolbar
        ) ?: return
        val lp = collapsing.layoutParams
        if (compact) {
            if (mExpandedHeaderHeight <= 0 && lp.height > 0) {
                mExpandedHeaderHeight = lp.height
            }
            val toolbar = findToolbar(window.decorView)
            lp.height = if (toolbar != null && toolbar.height > 0) toolbar.height else dp(56f)
        } else {
            lp.height = if (mExpandedHeaderHeight > 0) {
                mExpandedHeaderHeight
            } else {
                resources.getDimensionPixelSize(
                    com.android.settingslib.collapsingtoolbar.R.dimen.settingslib_toolbar_layout_height
                )
            }
        }
        collapsing.layoutParams = lp
    }

    private fun closeSearch() {
        val searchItem = mSearchItem
        if (searchItem != null && searchItem.isActionViewExpanded) {
            searchItem.collapseActionView()
        }
    }

    private fun hideKeyboard() {
        val searchView = mSearchView ?: return
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(searchView.windowToken, 0)
    }

    @Suppress("DEPRECATION")
    private fun getThermalFragment(): ThermalSettingsFragment? =
        fragmentManager.findFragmentByTag(TAG_THERMAL) as? ThermalSettingsFragment

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).roundToInt()

    @Suppress("DEPRECATION")
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressed()
            return true
        }
        return false
    }

    companion object {
        private const val TAG_THERMAL = "thermal"
        private const val THERMAL_SCONFIG = "/sys/class/thermal/thermal_message/sconfig"

        private fun findActionMenuView(view: View): ActionMenuView? {
            if (view is ActionMenuView) return view
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    val found = findActionMenuView(view.getChildAt(i))
                    if (found != null) return found
                }
            }
            return null
        }

        private fun findToolbar(view: View): Toolbar? {
            if (view is Toolbar) return view
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    val found = findToolbar(view.getChildAt(i))
                    if (found != null) return found
                }
            }
            return null
        }
    }
}
