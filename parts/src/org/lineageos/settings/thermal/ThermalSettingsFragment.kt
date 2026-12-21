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

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.SectionIndexer
import android.widget.TextView
import androidx.preference.PreferenceFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.settingslib.applications.ApplicationsState
import org.lineageos.settings.R
import java.util.Arrays
import java.util.Locale

@Suppress("DEPRECATION")
class ThermalSettingsFragment : PreferenceFragment(), ApplicationsState.Callbacks {

    private lateinit var mAllPackagesAdapter: AllPackagesAdapter
    private lateinit var mApplicationsState: ApplicationsState
    private lateinit var mSession: ApplicationsState.Session
    private lateinit var mActivityFilter: ActivityFilter
    private val mEntryMap = HashMap<String, ApplicationsState.AppEntry>()
    private lateinit var mThermalUtils: ThermalUtils
    private lateinit var mAppsRecyclerView: RecyclerView

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mApplicationsState = ApplicationsState.getInstance(activity.application)
        mSession = mApplicationsState.newSession(this)
        mSession.onResume()
        mActivityFilter = ActivityFilter(activity.packageManager)

        mAllPackagesAdapter = AllPackagesAdapter()
        mThermalUtils = ThermalUtils(activity)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.thermal_layout, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        mAppsRecyclerView = view.findViewById(R.id.thermal_rv_view)
        mAppsRecyclerView.layoutManager = LinearLayoutManager(activity)
        mAppsRecyclerView.adapter = mAllPackagesAdapter
    }

    override fun onResume() {
        super.onResume()
        activity.title = resources.getString(R.string.thermal_title)
        rebuild()
    }

    override fun onDestroy() {
        super.onDestroy()
        mSession.onPause()
        mSession.onDestroy()
    }

    override fun onPackageListChanged() {
        mActivityFilter.updateLauncherInfoList()
        rebuild()
    }

    override fun onRebuildComplete(entries: ArrayList<ApplicationsState.AppEntry>?) {
        if (entries != null) {
            handleAppEntries(entries)
        }
    }

    override fun onLoadEntriesCompleted() {
        rebuild()
    }

    override fun onAllSizesComputed() {}
    override fun onLauncherInfoChanged() {}
    override fun onPackageIconChanged() {}
    override fun onPackageSizeChanged(packageName: String?) {}
    override fun onRunningStateChanged(running: Boolean) {}

    /** Called by the activity's SearchView to filter the app list. */
    fun setSearchQuery(query: String?) {
        mAllPackagesAdapter.setQuery(query)
    }

    private fun handleAppEntries(entries: List<ApplicationsState.AppEntry>) {
        mEntryMap.clear()
        for (e in entries) {
            mEntryMap[e.info.packageName] = e
        }
        mAllPackagesAdapter.setEntries(entries)
    }

    private fun rebuild() {
        mSession.rebuild(mActivityFilter, ApplicationsState.ALPHA_COMPARATOR)
    }

    private inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.app_name)
        val profile: TextView = view.findViewById(R.id.app_profile)
        val icon: ImageView = view.findViewById(R.id.app_icon)
        val rootView: View = view

        init {
            view.tag = this
        }
    }

    private inner class AllPackagesAdapter :
        RecyclerView.Adapter<ViewHolder>(), SectionIndexer {

        private var mAllEntries: List<ApplicationsState.AppEntry> = ArrayList()
        var mEntries: List<ApplicationsState.AppEntry> = ArrayList()
        private var mSections: Array<String> = emptyArray()
        private var mPositions: IntArray? = null
        private var mQuery = ""

        override fun getItemCount(): Int = mEntries.size

        override fun getItemId(position: Int): Long = mEntries[position].id

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
            ViewHolder(
                LayoutInflater.from(parent.context)
                    .inflate(R.layout.thermal_list_item, parent, false)
            )

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val entry = mEntries[position]

            holder.title.text = entry.label
            mApplicationsState.ensureIcon(entry)
            holder.icon.setImageDrawable(entry.icon)
            val packageState = mThermalUtils.getStateForPackage(entry.info.packageName)
            holder.profile.setText(ThermalUtils.getProfileNameRes(packageState))

            val count = itemCount
            val bgRes = when {
                count == 1 -> R.drawable.settingslib_round_background
                position == 0 -> R.drawable.settingslib_round_background_top
                position == count - 1 -> R.drawable.settingslib_round_background_bottom
                else -> R.drawable.settingslib_round_background_center
            }
            holder.rootView.setBackgroundResource(bgRes)

            holder.rootView.setOnClickListener {
                val intent = Intent(activity, ThermalProfileActivity::class.java).apply {
                    putExtra(ThermalProfileFragment.EXTRA_PACKAGE_NAME, entry.info.packageName)
                    putExtra(ThermalProfileFragment.EXTRA_APP_LABEL, entry.label)
                }
                startActivity(intent)
            }
        }

        fun setEntries(entries: List<ApplicationsState.AppEntry>) {
            mAllEntries = entries
            applyFilter()
        }

        fun setQuery(query: String?) {
            mQuery = query?.trim()?.lowercase(Locale.ROOT) ?: ""
            applyFilter()
        }

        private fun applyFilter() {
            val filtered = ArrayList<ApplicationsState.AppEntry>()
            for (entry in mAllEntries) {
                if (TextUtils.isEmpty(mQuery) ||
                    (entry.label != null && entry.label.lowercase(Locale.ROOT).contains(mQuery))
                ) {
                    filtered.add(entry)
                }
            }
            mEntries = filtered
            computeSections(filtered)
            notifyDataSetChanged()
        }

        private fun computeSections(entries: List<ApplicationsState.AppEntry>) {
            val sections = ArrayList<String>()
            val positions = ArrayList<Int>()
            val pm = activity.packageManager
            var lastSectionIndex: String? = null

            for (i in entries.indices) {
                val info = entries[i].info
                val label = info.loadLabel(pm).toString()
                val sectionIndex = when {
                    !info.enabled -> "--"
                    TextUtils.isEmpty(label) -> ""
                    else -> label.substring(0, 1).uppercase(Locale.getDefault())
                }

                if (lastSectionIndex == null || !TextUtils.equals(sectionIndex, lastSectionIndex)) {
                    sections.add(sectionIndex)
                    positions.add(i)
                    lastSectionIndex = sectionIndex
                }
            }

            mSections = sections.toTypedArray()
            mPositions = IntArray(positions.size) { positions[it] }
        }

        override fun getPositionForSection(section: Int): Int {
            val positions = mPositions
            if (positions == null || section < 0 || section >= mSections.size) {
                return -1
            }
            return positions[section]
        }

        override fun getSectionForPosition(position: Int): Int {
            val positions = mPositions
            if (positions == null || position < 0 || position >= itemCount) {
                return -1
            }
            val index = Arrays.binarySearch(positions, position)
            return if (index >= 0) index else -index - 2
        }

        override fun getSections(): Array<Any> = mSections.map { it as Any }.toTypedArray()
    }

    private inner class ActivityFilter(
        private val mPackageManager: PackageManager
    ) : ApplicationsState.AppFilter {

        private val mLauncherResolveInfoList = ArrayList<String>()

        init {
            updateLauncherInfoList()
        }

        fun updateLauncherInfoList() {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfoList = mPackageManager.queryIntentActivities(intent, 0)

            synchronized(mLauncherResolveInfoList) {
                mLauncherResolveInfoList.clear()
                for (ri in resolveInfoList) {
                    mLauncherResolveInfoList.add(ri.activityInfo.packageName)
                }
            }
        }

        override fun init() {}

        override fun filterApp(entry: ApplicationsState.AppEntry): Boolean {
            synchronized(mLauncherResolveInfoList) {
                return mLauncherResolveInfoList.contains(entry.info.packageName)
            }
        }
    }
}
